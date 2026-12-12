package com.example.data.local.db

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * Central registry for non-destructive SQLite schema migrations.
 * TaskOS never enables fallbackToDestructiveMigration in production.
 * Every schema version increment must provide an explicit Migration(old, new)
 * tested in TaskOsDatabaseMigrationTest before release.
 */
object TaskOsDatabaseMigrations {

    val MIGRATION_1_2: Migration = object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                "ALTER TABLE task_templates ADD COLUMN customReminderPreferences TEXT DEFAULT NULL",
            )
        }
    }

    val MIGRATION_2_3: Migration = object : Migration(2, 3) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `task_progress_logs` (
                    `id` TEXT NOT NULL,
                    `occurrenceId` TEXT NOT NULL,
                    `measurementValue` REAL NOT NULL,
                    `loggedAt` INTEGER NOT NULL,
                    `createdAt` INTEGER NOT NULL,
                    PRIMARY KEY(`id`),
                    FOREIGN KEY(`occurrenceId`) REFERENCES `task_occurrences`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT
                )
                """.trimIndent(),
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_task_progress_logs_occurrenceId` ON `task_progress_logs` (`occurrenceId`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_task_progress_logs_loggedAt` ON `task_progress_logs` (`loggedAt`)")
        }
    }

    val MIGRATION_3_4: Migration = object : Migration(3, 4) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                "ALTER TABLE user_settings ADD COLUMN globalCarryOverDestinationPolicy TEXT NOT NULL DEFAULT 'NEXT_DAY'",
            )
            db.execSQL(
                "ALTER TABLE task_templates ADD COLUMN carryOverDestinationOverride TEXT NOT NULL DEFAULT 'INHERIT_GLOBAL'",
            )
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `task_completion_events` (
                    `id` TEXT NOT NULL,
                    `occurrenceId` TEXT NOT NULL,
                    `completionId` TEXT,
                    `eventType` TEXT NOT NULL,
                    `completionStatus` TEXT NOT NULL,
                    `measurementValue` REAL,
                    `completionSource` TEXT NOT NULL,
                    `recordedAt` INTEGER NOT NULL,
                    `idempotencyKey` TEXT NOT NULL,
                    `createdAt` INTEGER NOT NULL,
                    PRIMARY KEY(`id`),
                    FOREIGN KEY(`occurrenceId`) REFERENCES `task_occurrences`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT
                )
                """.trimIndent(),
            )
            db.execSQL(
                "CREATE UNIQUE INDEX IF NOT EXISTS `index_task_completion_events_idempotencyKey` ON `task_completion_events` (`idempotencyKey`)",
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_task_completion_events_occurrenceId` ON `task_completion_events` (`occurrenceId`)",
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_task_completion_events_recordedAt` ON `task_completion_events` (`recordedAt`)",
            )
            db.execSQL(
                """
                INSERT OR IGNORE INTO `task_completion_events` (
                    `id`, `occurrenceId`, `completionId`, `eventType`, `completionStatus`,
                    `measurementValue`, `completionSource`, `recordedAt`, `idempotencyKey`, `createdAt`
                )
                SELECT
                    'legacy_' || `id`,
                    `occurrenceId`,
                    `id`,
                    'COMPLETED',
                    `completionStatus`,
                    `measurementValue`,
                    `completionSource`,
                    `completedAt`,
                    'completed:' || `id`,
                    `createdAt`
                FROM `task_completions`
                """.trimIndent(),
            )
        }
    }

    val ALL_MIGRATIONS: Array<Migration> = arrayOf(
        MIGRATION_1_2,
        MIGRATION_2_3,
        MIGRATION_3_4,
    )
}
