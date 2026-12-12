package com.example.data.local.converter

import androidx.room.TypeConverter
import com.example.core.theme.ThemeMode
import com.example.domain.models.AutomaticBackupPreferences
import com.example.domain.models.BackupDestinationType
import com.example.domain.models.BackupPreferences
import com.example.domain.models.BackupStatus
import com.example.domain.models.BackupType
import com.example.domain.models.CarryOverDestinationOverride
import com.example.domain.models.CarryOverDestinationPolicy
import com.example.domain.models.CarryOverOverride
import com.example.domain.models.CompletionEventType
import com.example.domain.models.CompletionPolicy
import com.example.domain.models.CompletionSource
import com.example.domain.models.CompletionStatus
import com.example.domain.models.GamificationScopeType
import com.example.domain.models.MeasurementType
import com.example.domain.models.MonthlyMissingDayPolicy
import com.example.domain.models.OccurrenceStatus
import com.example.domain.models.PointTransactionType
import com.example.domain.models.RecurrenceConfiguration
import com.example.domain.models.RecurrenceType
import com.example.domain.models.ReminderPreferences
import com.example.domain.models.ScoringConfiguration
import com.example.domain.models.TaskPriority
import com.example.domain.models.YearlyLeapDayPolicy
import org.json.JSONArray
import org.json.JSONObject

class TaskOsConverters {

    @TypeConverter
    fun fromTaskPriority(value: TaskPriority): String = value.name

    @TypeConverter
    fun toTaskPriority(value: String): TaskPriority = TaskPriority.valueOf(value)

    @TypeConverter
    fun fromMeasurementType(value: MeasurementType): String = value.name

    @TypeConverter
    fun toMeasurementType(value: String): MeasurementType = MeasurementType.valueOf(value)

    @TypeConverter
    fun fromCompletionPolicy(value: CompletionPolicy): String = value.name

    @TypeConverter
    fun toCompletionPolicy(value: String): CompletionPolicy = CompletionPolicy.valueOf(value)

    @TypeConverter
    fun fromRecurrenceType(value: RecurrenceType): String = value.name

    @TypeConverter
    fun toRecurrenceType(value: String): RecurrenceType = RecurrenceType.valueOf(value)

    @TypeConverter
    fun fromCarryOverOverride(value: CarryOverOverride): String = value.name

    @TypeConverter
    fun toCarryOverOverride(value: String): CarryOverOverride = CarryOverOverride.valueOf(value)

    @TypeConverter
    fun fromCarryOverDestinationPolicy(value: CarryOverDestinationPolicy): String = value.name

    @TypeConverter
    fun toCarryOverDestinationPolicy(value: String): CarryOverDestinationPolicy =
        CarryOverDestinationPolicy.valueOf(value)

    @TypeConverter
    fun fromCarryOverDestinationOverride(value: CarryOverDestinationOverride): String = value.name

    @TypeConverter
    fun toCarryOverDestinationOverride(value: String): CarryOverDestinationOverride =
        CarryOverDestinationOverride.valueOf(value)

    @TypeConverter
    fun fromCompletionEventType(value: CompletionEventType): String = value.name

    @TypeConverter
    fun toCompletionEventType(value: String): CompletionEventType =
        CompletionEventType.valueOf(value)

    @TypeConverter
    fun fromOccurrenceStatus(value: OccurrenceStatus): String = value.name

    @TypeConverter
    fun toOccurrenceStatus(value: String): OccurrenceStatus = OccurrenceStatus.valueOf(value)

    @TypeConverter
    fun fromCompletionStatus(value: CompletionStatus): String = value.name

    @TypeConverter
    fun toCompletionStatus(value: String): CompletionStatus = CompletionStatus.valueOf(value)

    @TypeConverter
    fun fromCompletionSource(value: CompletionSource): String = value.name

    @TypeConverter
    fun toCompletionSource(value: String): CompletionSource = CompletionSource.valueOf(value)

    @TypeConverter
    fun fromPointTransactionType(value: PointTransactionType): String = value.name

    @TypeConverter
    fun toPointTransactionType(value: String): PointTransactionType =
        PointTransactionType.valueOf(value)

    @TypeConverter
    fun fromGamificationScopeType(value: GamificationScopeType): String = value.name

    @TypeConverter
    fun toGamificationScopeType(value: String): GamificationScopeType =
        GamificationScopeType.valueOf(value)

    @TypeConverter
    fun fromBackupType(value: BackupType): String = value.name

    @TypeConverter
    fun toBackupType(value: String): BackupType = BackupType.valueOf(value)

    @TypeConverter
    fun fromBackupDestinationType(value: BackupDestinationType): String = value.name

    @TypeConverter
    fun toBackupDestinationType(value: String): BackupDestinationType =
        BackupDestinationType.valueOf(value)

    @TypeConverter
    fun fromBackupStatus(value: BackupStatus): String = value.name

    @TypeConverter
    fun toBackupStatus(value: String): BackupStatus = BackupStatus.valueOf(value)

    @TypeConverter
    fun fromThemeMode(value: ThemeMode): String = value.name

    @TypeConverter
    fun toThemeMode(value: String): ThemeMode = ThemeMode.valueOf(value)

    @TypeConverter
    fun fromRecurrenceConfiguration(config: RecurrenceConfiguration): String {
        val json = JSONObject().apply {
            put("interval", config.interval)
            put("daysOfWeek", JSONArray(config.daysOfWeek.sorted()))
            if (config.dayOfMonth != null) put("dayOfMonth", config.dayOfMonth)
            put("lastDayOfMonth", config.lastDayOfMonth)
            if (config.monthOfYear != null) put("monthOfYear", config.monthOfYear)
            if (config.startDate != null) put("startDate", config.startDate)
            if (config.endDate != null) put("endDate", config.endDate)
            if (config.maxOccurrences != null) put("maxOccurrences", config.maxOccurrences)
            put("missingDayPolicy", config.missingDayPolicy.name)
            put("yearlyLeapDayPolicy", config.yearlyLeapDayPolicy.name)
        }
        return json.toString()
    }

    @TypeConverter
    fun toRecurrenceConfiguration(raw: String): RecurrenceConfiguration {
        val json = JSONObject(raw)
        val daysArray = json.optJSONArray("daysOfWeek")
        val days = buildSet {
            if (daysArray != null) {
                for (i in 0 until daysArray.length()) {
                    add(daysArray.getInt(i))
                }
            }
        }
        val missingDayPolicy = json.optString("missingDayPolicy", "")
            .takeIf { it.isNotBlank() }
            ?.let { rawPolicy ->
                runCatching { MonthlyMissingDayPolicy.valueOf(rawPolicy) }.getOrNull()
            } ?: MonthlyMissingDayPolicy.CLAMP_TO_LAST_DAY
        val yearlyLeapDayPolicy = json.optString("yearlyLeapDayPolicy", "")
            .takeIf { it.isNotBlank() }
            ?.let { rawPolicy ->
                runCatching { YearlyLeapDayPolicy.valueOf(rawPolicy) }.getOrNull()
            } ?: YearlyLeapDayPolicy.FEBRUARY_28

        return RecurrenceConfiguration(
            interval = json.optInt("interval", 1),
            daysOfWeek = days,
            dayOfMonth = if (json.has("dayOfMonth") && !json.isNull("dayOfMonth")) json.getInt("dayOfMonth") else null,
            lastDayOfMonth = json.optBoolean("lastDayOfMonth", false),
            monthOfYear = if (json.has("monthOfYear") && !json.isNull("monthOfYear")) json.getInt("monthOfYear") else null,
            startDate = if (json.has("startDate") && !json.isNull("startDate")) json.getString("startDate") else null,
            endDate = if (json.has("endDate") && !json.isNull("endDate")) json.getString("endDate") else null,
            maxOccurrences = if (json.has("maxOccurrences") && !json.isNull("maxOccurrences")) json.getInt("maxOccurrences") else null,
            missingDayPolicy = missingDayPolicy,
            yearlyLeapDayPolicy = yearlyLeapDayPolicy,
        )
    }

    @TypeConverter
    fun fromScoringConfiguration(config: ScoringConfiguration?): String? {
        if (config == null) return null
        return JSONObject().apply {
            put("onTimePoints", config.onTimePoints)
            put("lateCompletionPoints", config.lateCompletionPoints)
            put("sameDayPoints", config.sameDayPoints)
            put("missedPenaltyPoints", config.missedPenaltyPoints)
        }.toString()
    }

    @TypeConverter
    fun toScoringConfiguration(raw: String?): ScoringConfiguration? {
        if (raw == null) return null
        val json = JSONObject(raw)
        return ScoringConfiguration(
            onTimePoints = json.optInt("onTimePoints", 100),
            lateCompletionPoints = json.optInt("lateCompletionPoints", 60),
            sameDayPoints = json.optInt("sameDayPoints", 40),
            missedPenaltyPoints = json.optInt("missedPenaltyPoints", 0),
        )
    }

    @TypeConverter
    fun fromReminderPreferences(prefs: ReminderPreferences): String {
        return JSONObject().apply {
            put("remindersEnabled", prefs.remindersEnabled)
            put("defaultStartReminderMinutesBefore", prefs.defaultStartReminderMinutesBefore)
            put("defaultDeadlineReminderMinutesBefore", prefs.defaultDeadlineReminderMinutesBefore)
            if (prefs.recurringReminderIntervalMinutes != null) {
                put("recurringReminderIntervalMinutes", prefs.recurringReminderIntervalMinutes)
            }
        }.toString()
    }

    @TypeConverter
    fun toReminderPreferences(raw: String): ReminderPreferences {
        val json = JSONObject(raw)
        return ReminderPreferences(
            remindersEnabled = json.optBoolean("remindersEnabled", true),
            defaultStartReminderMinutesBefore = json.optInt("defaultStartReminderMinutesBefore", 15),
            defaultDeadlineReminderMinutesBefore = json.optInt("defaultDeadlineReminderMinutesBefore", 30),
            recurringReminderIntervalMinutes = if (json.has("recurringReminderIntervalMinutes") &&
                !json.isNull("recurringReminderIntervalMinutes")
            ) {
                json.getInt("recurringReminderIntervalMinutes")
            } else {
                null
            },
        )
    }

    @TypeConverter
    fun fromBackupPreferences(prefs: BackupPreferences): String {
        return JSONObject().apply {
            put("passwordEncryptionEnabled", prefs.passwordEncryptionEnabled)
            if (prefs.lastManualBackupUri != null) {
                put("lastManualBackupUri", prefs.lastManualBackupUri)
            }
        }.toString()
    }

    @TypeConverter
    fun toBackupPreferences(raw: String): BackupPreferences {
        val json = JSONObject(raw)
        return BackupPreferences(
            passwordEncryptionEnabled = json.optBoolean("passwordEncryptionEnabled", false),
            lastManualBackupUri = if (json.has("lastManualBackupUri") &&
                !json.isNull("lastManualBackupUri")
            ) {
                json.getString("lastManualBackupUri")
            } else {
                null
            },
        )
    }

    @TypeConverter
    fun fromAutomaticBackupPreferences(prefs: AutomaticBackupPreferences): String {
        return JSONObject().apply {
            put("autoLocalBackupEnabled", prefs.autoLocalBackupEnabled)
            put("localFrequencyDays", prefs.localFrequencyDays)
            put("autoDriveBackupEnabled", prefs.autoDriveBackupEnabled)
            put("driveFrequencyDays", prefs.driveFrequencyDays)
            put("retentionCount", prefs.retentionCount)
            put("notifyOnFailure", prefs.notifyOnFailure)
        }.toString()
    }

    @TypeConverter
    fun toAutomaticBackupPreferences(raw: String): AutomaticBackupPreferences {
        val json = JSONObject(raw)
        return AutomaticBackupPreferences(
            autoLocalBackupEnabled = json.optBoolean("autoLocalBackupEnabled", true),
            localFrequencyDays = json.optInt("localFrequencyDays", 1),
            autoDriveBackupEnabled = json.optBoolean("autoDriveBackupEnabled", false),
            driveFrequencyDays = json.optInt("driveFrequencyDays", 1),
            retentionCount = json.optInt("retentionCount", 7),
            notifyOnFailure = json.optBoolean("notifyOnFailure", true),
        )
    }
}
