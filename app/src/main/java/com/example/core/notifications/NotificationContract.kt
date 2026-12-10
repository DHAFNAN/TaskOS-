package com.example.core.notifications

/**
 * Notification and reminder scheduling boundary contract.
 * Android notification channels, AlarmManager exact alarm policies, and reminder receivers
 * will be implemented in Milestone 6.
 */
object NotificationContract {
    const val CHANNEL_TASK_REMINDERS = "taskos_task_reminders"
    const val CHANNEL_BACKUP_ALERTS = "taskos_backup_alerts"
}
