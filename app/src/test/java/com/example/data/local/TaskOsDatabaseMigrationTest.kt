package com.example.data.local

import android.content.Context
import androidx.room.Room
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.core.database.DatabaseContract
import com.example.data.local.db.TaskOsDatabase
import com.example.data.local.db.TaskOsDatabaseMigrations
import org.junit.Assert.assertEquals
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
    fun `initial database schema version matches contract and creates all expected tables`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, TaskOsDatabase::class.java)
            .allowMainThreadQueries()
            .build()

        val sqliteDb = db.openHelper.writableDatabase
        assertEquals(DatabaseContract.INITIAL_SCHEMA_VERSION, sqliteDb.version)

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
        assertEquals(0, TaskOsDatabaseMigrations.ALL_MIGRATIONS.size)
        db.close()
    }

    @Test
    fun `non-destructive SQLite migration preserves existing user rows across version upgrade`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "migration_verification.db"
        val dbFile = context.getDatabasePath(dbName)
        if (dbFile.exists()) dbFile.delete()

        // Step 1: Initialize v1 schema using TaskOsDatabase and insert user records
        val v1Db = Room.databaseBuilder(context, TaskOsDatabase::class.java, dbName)
            .addMigrations(*TaskOsDatabaseMigrations.ALL_MIGRATIONS)
            .allowMainThreadQueries()
            .build()

        v1Db.openHelper.writableDatabase.execSQL(
            """
            INSERT INTO categories (id, name, description, color, icon, createdAt, updatedAt, archivedAt)
            VALUES ('cat_1', 'Career', 'Work projects', 4281027808, 'work', 1000, 1000, NULL)
            """.trimIndent(),
        )
        v1Db.close()

        // Step 2: Simulate an additive non-destructive v1 -> v2 migration using SupportSQLiteOpenHelper
        val migration1To2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE categories ADD COLUMN sortOrder INTEGER NOT NULL DEFAULT 0")
            }
        }

        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(object : SupportSQLiteOpenHelper.Callback(2) {
                    override fun onCreate(db: SupportSQLiteDatabase) = Unit
                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {
                        if (oldVersion == 1 && newVersion == 2) {
                            migration1To2.migrate(db)
                        }
                    }
                })
                .build(),
        )

        val upgradedDb = helper.writableDatabase
        assertEquals(2, upgradedDb.version)

        upgradedDb.query("SELECT id, name, sortOrder FROM categories WHERE id = 'cat_1'").use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals("cat_1", cursor.getString(0))
            assertEquals("Career", cursor.getString(1))
            assertEquals(0, cursor.getInt(2))
        }

        helper.close()
        File(dbFile.path).delete()
    }
}
