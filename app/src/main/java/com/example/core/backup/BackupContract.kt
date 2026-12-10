package com.example.core.backup

/**
 * Backup and restore boundary contract.
 * Versioned backup format, SAF local export/import, WorkManager scheduling,
 * and optional Google Drive integration will be implemented in Milestone 7.
 */
object BackupContract {
    const val BACKUP_FORMAT_VERSION = 1
    const val DEFAULT_RETENTION_COUNT = 7
    const val BACKUP_FILE_EXTENSION = "taskosbak"
}
