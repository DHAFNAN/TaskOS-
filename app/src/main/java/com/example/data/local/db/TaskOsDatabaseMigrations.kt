package com.example.data.local.db

import androidx.room.migration.Migration

/**
 * Central registry for non-destructive SQLite schema migrations.
 * TaskOS never enables fallbackToDestructiveMigration in production.
 * Every schema version increment must provide an explicit Migration(old, new)
 * tested in TaskOsDatabaseMigrationTest before release.
 */
object TaskOsDatabaseMigrations {
    val ALL_MIGRATIONS: Array<Migration> = emptyArray()
}
