package com.example.core.database

/**
 * Database boundary contract for TaskOS.
 * Room + SQLite schema, entities, DAOs, and migrations.
 */
object DatabaseContract {
    const val DATABASE_NAME = "taskos.db"
    const val INITIAL_SCHEMA_VERSION = 1
    const val CURRENT_SCHEMA_VERSION = 4
}
