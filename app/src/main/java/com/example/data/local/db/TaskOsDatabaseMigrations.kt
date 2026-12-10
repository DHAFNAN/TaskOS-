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

    val ALL_MIGRATIONS: Array<Migration> = arrayOf(
        MIGRATION_1_2,
    )
}
