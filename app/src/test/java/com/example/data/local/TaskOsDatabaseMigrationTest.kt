package com.example.data.local

import android.content.Context
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.core.database.DatabaseContract
import com.example.data.local.db.TaskOsDatabase
import com.example.data.local.db.TaskOsDatabaseMigrations
import com.example.domain.models.ReminderPreferences
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class TaskOsDatabaseMigrationTest {

    @Test
    fun `database schema version matches contract and creates all expected tables`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = TaskOsDatabase.buildInMemory(context, allowMainThreadQueries = true)

        val sqliteDb = db.openHelper.writableDatabase
        assertEquals(DatabaseContract.CURRENT_SCHEMA_VERSION, sqliteDb.version)

        val tables = mutableSetOf<String>()
        sqliteDb.query("SELECT name FROM sqlite_master WHERE type='table'").use { cursor ->
            while (cursor.moveToNext()) {
                tables.add(cursor.getString(0))
            }
        }

        val expectedTables = listOf(
            "categories",
            "sections",
            "category_scoring_configs",
            "measurement_units",
            "task_templates",
            "task_occurrences",
            "task_completions",
            "point_transactions",
            "user_settings",
            "streak_records",
            "rank_progress",
            "achievements",
            "backup_metadata",
        )
        expectedTables.forEach { expected ->
            assertTrue("Expected table $expected to exist", tables.contains(expected))
        }
        assertEquals(2, TaskOsDatabaseMigrations.ALL_MIGRATIONS.size)
        db.close()
    }

    @Test
    fun `real Room MIGRATION_1_2 upgrades v1 database and preserves existing categories and task templates`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "migration_v1_to_v2_verification.db"
        val dbFile = context.getDatabasePath(dbName)
        if (dbFile.exists()) dbFile.delete()

        // Step 1: Create exact v1 SQLite schema matching 1.json (without customReminderPreferences)
        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(object : SupportSQLiteOpenHelper.Callback(1) {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        createV1Schema(db)
                        db.execSQL(
                            """
                            INSERT INTO categories (id, name, description, color, icon, createdAt, updatedAt, archivedAt)
                            VALUES ('cat_1', 'Career', 'Work projects', 4281027808, 'work', 1000, 1000, NULL)
                            """.trimIndent(),
                        )
                        db.execSQL(
                            """
                            INSERT INTO task_templates (
                                id, categoryId, sectionId, title, description, priority,
                                measurementType, measurementTarget, measurementUnit, measurementUnitId,
                                completionPolicy, scheduledStartTime, scheduledEndTime, timezoneId,
                                recurrenceType, recurrenceConfiguration, carryOverOverride,
                                carryOverExpirationHours, customScoringConfiguration, isActive,
                                createdAt, updatedAt, archivedAt
                            ) VALUES (
                                'tpl_v1', 'cat_1', NULL, 'Ship Milestone 2', 'Verify v1 row survival', 'HIGH',
                                'YES_NO', NULL, NULL, NULL,
                                'STRICT', '09:00', '17:00', 'UTC',
                                'NONE', '{"interval":1,"daysOfWeek":[]}', 'INHERIT_GLOBAL',
                                NULL, NULL, 1,
                                1000, 1000, NULL
                            )
                            """.trimIndent(),
                        )
                    }

                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                })
                .build(),
        )
        helper.writableDatabase.version = 1
        helper.close()

        // Step 2: Open with Room using TaskOsDatabaseMigrations.ALL_MIGRATIONS (v1 -> v2)
        val migratedDb = Room.databaseBuilder(context, TaskOsDatabase::class.java, dbName)
            .addMigrations(*TaskOsDatabaseMigrations.ALL_MIGRATIONS)
            .addCallback(TaskOsDatabase.immutabilityCallback())
            .allowMainThreadQueries()
            .build()

        val writableDb = migratedDb.openHelper.writableDatabase
        assertEquals(DatabaseContract.CURRENT_SCHEMA_VERSION, writableDb.version)

        val category = migratedDb.categoryDao().getCategoryById("cat_1")
        assertNotNull(category)
        assertEquals("Career", category?.name)

        val migratedTemplate = migratedDb.taskDao().getTemplateById("tpl_v1")
        assertNotNull(migratedTemplate)
        assertEquals("Ship Milestone 2", migratedTemplate?.title)
        assertNull(migratedTemplate?.customReminderPreferences)

        // Verify v2 column customReminderPreferences is writable after migration
        migratedDb.taskDao().updateTemplate(
            migratedTemplate!!.copy(
                customReminderPreferences = ReminderPreferences(
                    remindersEnabled = true,
                    defaultStartReminderMinutesBefore = 10,
                    defaultDeadlineReminderMinutesBefore = 20,
                ),
                updatedAt = 2000L,
            ),
        )
        val updatedEntity = migratedDb.taskDao().getTemplateById("tpl_v1")
        assertNotNull(updatedEntity?.customReminderPreferences)
        assertEquals(10, updatedEntity?.customReminderPreferences?.defaultStartReminderMinutesBefore)

        migratedDb.close()
        File(dbFile.path).delete()
    }

    @Test
    fun `real Room MIGRATION_2_3 upgrades v2 database and creates task_progress_logs`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "migration_v2_to_v3_verification.db"
        val dbFile = context.getDatabasePath(dbName)
        if (dbFile.exists()) dbFile.delete()

        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(object : SupportSQLiteOpenHelper.Callback(2) {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        createV1Schema(db)
                        db.execSQL("ALTER TABLE task_templates ADD COLUMN customReminderPreferences TEXT DEFAULT NULL")
                    }
                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                })
                .build(),
        )
        helper.writableDatabase.version = 2
        helper.close()

        val migratedDb = Room.databaseBuilder(context, TaskOsDatabase::class.java, dbName)
            .addMigrations(*TaskOsDatabaseMigrations.ALL_MIGRATIONS)
            .allowMainThreadQueries()
            .build()

        val writableDb = migratedDb.openHelper.writableDatabase
        assertEquals(3, writableDb.version)

        val tables = mutableSetOf<String>()
        writableDb.query("SELECT name FROM sqlite_master WHERE type='table' AND name='task_progress_logs'").use { cursor ->
            while (cursor.moveToNext()) {
                tables.add(cursor.getString(0))
            }
        }
        assertTrue(tables.contains("task_progress_logs"))

        migratedDb.close()
        File(dbFile.path).delete()
    }

    private fun createV1Schema(db: SupportSQLiteDatabase) {
        db.execSQL("CREATE TABLE IF NOT EXISTS `categories` (`id` TEXT NOT NULL, `name` TEXT NOT NULL, `description` TEXT NOT NULL, `color` INTEGER NOT NULL, `icon` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, `archivedAt` INTEGER, PRIMARY KEY(`id`))")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_categories_name` ON `categories` (`name`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_categories_archivedAt` ON `categories` (`archivedAt`)")

        db.execSQL("CREATE TABLE IF NOT EXISTS `sections` (`id` TEXT NOT NULL, `categoryId` TEXT NOT NULL, `name` TEXT NOT NULL, `sortOrder` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, `archivedAt` INTEGER, PRIMARY KEY(`id`), FOREIGN KEY(`categoryId`) REFERENCES `categories`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT )")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_sections_categoryId` ON `sections` (`categoryId`)")
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_sections_categoryId_name` ON `sections` (`categoryId`, `name`)")

        db.execSQL("CREATE TABLE IF NOT EXISTS `category_scoring_configs` (`categoryId` TEXT NOT NULL, `scoringConfiguration` TEXT NOT NULL, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`categoryId`), FOREIGN KEY(`categoryId`) REFERENCES `categories`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )")

        db.execSQL("CREATE TABLE IF NOT EXISTS `measurement_units` (`id` TEXT NOT NULL, `name` TEXT NOT NULL, `symbol` TEXT NOT NULL, `measurementType` TEXT NOT NULL, `isBuiltIn` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, PRIMARY KEY(`id`))")
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_measurement_units_name` ON `measurement_units` (`name`)")

        db.execSQL("CREATE TABLE IF NOT EXISTS `task_templates` (`id` TEXT NOT NULL, `categoryId` TEXT NOT NULL, `sectionId` TEXT, `title` TEXT NOT NULL, `description` TEXT NOT NULL, `priority` TEXT NOT NULL, `measurementType` TEXT NOT NULL, `measurementTarget` REAL, `measurementUnit` TEXT, `measurementUnitId` TEXT, `completionPolicy` TEXT NOT NULL, `scheduledStartTime` TEXT, `scheduledEndTime` TEXT, `timezoneId` TEXT NOT NULL, `recurrenceType` TEXT NOT NULL, `recurrenceConfiguration` TEXT NOT NULL, `carryOverOverride` TEXT NOT NULL, `carryOverExpirationHours` INTEGER, `customScoringConfiguration` TEXT, `isActive` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, `archivedAt` INTEGER, PRIMARY KEY(`id`), FOREIGN KEY(`categoryId`) REFERENCES `categories`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT , FOREIGN KEY(`sectionId`) REFERENCES `sections`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL , FOREIGN KEY(`measurementUnitId`) REFERENCES `measurement_units`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL )")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_task_templates_categoryId` ON `task_templates` (`categoryId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_task_templates_sectionId` ON `task_templates` (`sectionId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_task_templates_measurementUnitId` ON `task_templates` (`measurementUnitId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_task_templates_isActive` ON `task_templates` (`isActive`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_task_templates_archivedAt` ON `task_templates` (`archivedAt`)")

        db.execSQL("CREATE TABLE IF NOT EXISTS `task_occurrences` (`id` TEXT NOT NULL, `taskTemplateId` TEXT NOT NULL, `categoryId` TEXT NOT NULL, `templateTitleSnapshot` TEXT NOT NULL, `measurementTypeSnapshot` TEXT NOT NULL, `measurementTargetSnapshot` REAL, `measurementUnitSnapshot` TEXT, `completionPolicySnapshot` TEXT NOT NULL, `scheduledDate` TEXT NOT NULL, `scheduledStartAt` INTEGER, `scheduledEndAt` INTEGER, `timezoneId` TEXT NOT NULL, `status` TEXT NOT NULL, `actualStartedAt` INTEGER, `completedAt` INTEGER, `isCarryOver` INTEGER NOT NULL, `originalOccurrenceId` TEXT, `carryOverExpiresAt` INTEGER, `measurementValue` REAL, `occurrenceSlotKey` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`id`), FOREIGN KEY(`taskTemplateId`) REFERENCES `task_templates`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT , FOREIGN KEY(`categoryId`) REFERENCES `categories`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT , FOREIGN KEY(`originalOccurrenceId`) REFERENCES `task_occurrences`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL )")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_task_occurrences_taskTemplateId` ON `task_occurrences` (`taskTemplateId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_task_occurrences_categoryId` ON `task_occurrences` (`categoryId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_task_occurrences_scheduledDate` ON `task_occurrences` (`scheduledDate`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_task_occurrences_status` ON `task_occurrences` (`status`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_task_occurrences_originalOccurrenceId` ON `task_occurrences` (`originalOccurrenceId`)")
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_task_occurrences_taskTemplateId_scheduledDate_occurrenceSlotKey` ON `task_occurrences` (`taskTemplateId`, `scheduledDate`, `occurrenceSlotKey`)")

        db.execSQL("CREATE TABLE IF NOT EXISTS `task_completions` (`id` TEXT NOT NULL, `occurrenceId` TEXT NOT NULL, `completionStatus` TEXT NOT NULL, `actualStartedAt` INTEGER, `completedAt` INTEGER NOT NULL, `measurementValue` REAL, `completionSource` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, PRIMARY KEY(`id`), FOREIGN KEY(`occurrenceId`) REFERENCES `task_occurrences`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT )")
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_task_completions_occurrenceId` ON `task_completions` (`occurrenceId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_task_completions_completedAt` ON `task_completions` (`completedAt`)")

        db.execSQL("CREATE TABLE IF NOT EXISTS `point_transactions` (`id` TEXT NOT NULL, `localProfileId` TEXT NOT NULL, `occurrenceId` TEXT, `transactionType` TEXT NOT NULL, `points` INTEGER NOT NULL, `reason` TEXT NOT NULL, `idempotencyKey` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, PRIMARY KEY(`id`), FOREIGN KEY(`occurrenceId`) REFERENCES `task_occurrences`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT )")
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_point_transactions_idempotencyKey` ON `point_transactions` (`idempotencyKey`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_point_transactions_occurrenceId` ON `point_transactions` (`occurrenceId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_point_transactions_localProfileId` ON `point_transactions` (`localProfileId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_point_transactions_createdAt` ON `point_transactions` (`createdAt`)")

        db.execSQL("CREATE TABLE IF NOT EXISTS `user_settings` (`id` TEXT NOT NULL, `themePreference` TEXT NOT NULL, `defaultTimezone` TEXT NOT NULL, `globalCarryOverEnabled` INTEGER NOT NULL, `globalCarryOverExpirationHours` INTEGER NOT NULL, `defaultScoringConfiguration` TEXT NOT NULL, `reminderPreferences` TEXT NOT NULL, `backupPreferences` TEXT NOT NULL, `automaticBackupPreferences` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`id`))")

        db.execSQL("CREATE TABLE IF NOT EXISTS `streak_records` (`id` TEXT NOT NULL, `scopeType` TEXT NOT NULL, `scopeId` TEXT NOT NULL, `currentStreak` INTEGER NOT NULL, `longestStreak` INTEGER NOT NULL, `lastEvaluatedOccurrenceId` TEXT, `lastEvaluatedDate` TEXT, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`id`))")
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_streak_records_scopeType_scopeId` ON `streak_records` (`scopeType`, `scopeId`)")

        db.execSQL("CREATE TABLE IF NOT EXISTS `rank_progress` (`id` TEXT NOT NULL, `scopeType` TEXT NOT NULL, `scopeId` TEXT NOT NULL, `totalPoints` INTEGER NOT NULL, `rankLevel` INTEGER NOT NULL, `rankTitle` TEXT NOT NULL, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`id`))")
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_rank_progress_scopeType_scopeId` ON `rank_progress` (`scopeType`, `scopeId`)")

        db.execSQL("CREATE TABLE IF NOT EXISTS `achievements` (`id` TEXT NOT NULL, `code` TEXT NOT NULL, `title` TEXT NOT NULL, `description` TEXT NOT NULL, `scopeType` TEXT NOT NULL, `scopeId` TEXT NOT NULL, `targetValue` INTEGER NOT NULL, `currentProgress` INTEGER NOT NULL, `isUnlocked` INTEGER NOT NULL, `unlockedAt` INTEGER, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`id`))")
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_achievements_code` ON `achievements` (`code`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_achievements_scopeType_scopeId` ON `achievements` (`scopeType`, `scopeId`)")

        db.execSQL("CREATE TABLE IF NOT EXISTS `backup_metadata` (`id` TEXT NOT NULL, `backupType` TEXT NOT NULL, `destinationType` TEXT NOT NULL, `fileName` TEXT NOT NULL, `destinationUri` TEXT, `formatVersion` INTEGER NOT NULL, `sizeBytes` INTEGER NOT NULL, `checksumSha256` TEXT NOT NULL, `isEncrypted` INTEGER NOT NULL, `status` TEXT NOT NULL, `errorMessage` TEXT, `createdAt` INTEGER NOT NULL, PRIMARY KEY(`id`))")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_backup_metadata_createdAt` ON `backup_metadata` (`createdAt`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_backup_metadata_status` ON `backup_metadata` (`status`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_backup_metadata_destinationType` ON `backup_metadata` (`destinationType`)")

        db.execSQL("CREATE TABLE IF NOT EXISTS room_master_table (id INTEGER PRIMARY KEY,identity_hash TEXT)")
        db.execSQL("INSERT OR REPLACE INTO room_master_table (id,identity_hash) VALUES(42, '2e28c91352ba0e844f5972497d175e64')")
    }
}
