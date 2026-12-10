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

    val ALL_MIGRATIONS: Array<Migration> = arrayOf(
        MIGRATION_1_2,
        MIGRATION_2_3,
    )
}
