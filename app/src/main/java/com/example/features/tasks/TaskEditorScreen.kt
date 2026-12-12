package com.example.features.tasks

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.common.ScheduleDateHelper
import com.example.core.theme.EmptyStateCard
import com.example.core.theme.TaskOsSectionHeader
import com.example.core.theme.TaskOsSpacing
import com.example.core.theme.TaskOsSurfaceCard
import com.example.core.theme.carryOverDestinationOverrideLabel
import com.example.core.theme.carryOverLabel
import com.example.core.theme.completionPolicyLabel
import com.example.core.theme.priorityLabel
import com.example.core.theme.recurrenceLabel
import com.example.domain.models.CarryOverDestinationOverride
import com.example.domain.models.CarryOverOverride
import com.example.domain.models.CompletionPolicy
import com.example.domain.models.MeasurementType
import com.example.domain.models.MonthlyMissingDayPolicy
import com.example.domain.models.RecurrenceType
import com.example.domain.models.TaskPriority
import com.example.domain.models.YearlyLeapDayPolicy
import com.example.domain.usecases.TaskValidation
import java.time.DayOfWeek
import java.time.Month
import java.time.format.TextStyle
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun TaskEditorScreen(
    viewModel: TaskEditorViewModel,
    onSaved: () -> Unit,
    onCancel: () -> Unit,
    onGoToCategories: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var showCustomUnitDialog by remember { mutableStateOf(false) }
    var pickingTimeForStart by remember { mutableStateOf<Boolean?>(null) }

    LaunchedEffect(uiState.isSaved) {
        if (uiState.isSaved) {
            onSaved()
        }
    }

    if (uiState.isLoading) {
        Box(
            modifier = modifier.fillMaxSize(),
            contentAlignment = Alignment.Center,
        ) {
            CircularProgressIndicator(modifier = Modifier.testTag("task_editor_loading"))
        }
        return
    }

    val draft = uiState.draft
    val errors = uiState.fieldErrors
    val todayIso = uiState.todayDate.toString()
    val tomorrowIso = uiState.todayDate.plusDays(1).toString()

    Box(
        modifier = modifier
            .fillMaxSize()
            .testTag("screen_task_editor"),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = TaskOsSpacing.maxContentWidth)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(TaskOsSpacing.md),
            verticalArrangement = Arrangement.spacedBy(TaskOsSpacing.md),
        ) {
            // Basic Details
            TaskOsSectionHeader(
                title = "Task Details",
                subtitle = if (uiState.isEditMode) {
                    "Editing updates future occurrences safely while preserving completed and past records."
                } else {
                    "Configure title, category, optional section, priority, and schedule."
                },
            )

            TaskOsSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = draft.title,
                    onValueChange = { title -> viewModel.updateDraft { it.copy(title = title) } },
                    label = { Text("Task Title *") },
                    isError = errors[TaskValidation.FIELD_TITLE] != null,
                    supportingText = errors[TaskValidation.FIELD_TITLE]?.let { err ->
                        { Text(text = err, modifier = Modifier.testTag("task_title_error")) }
                    },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("task_title_input"),
                )

                Spacer(modifier = Modifier.height(TaskOsSpacing.sm))

                OutlinedTextField(
                    value = draft.description,
                    onValueChange = { desc -> viewModel.updateDraft { it.copy(description = desc) } },
                    label = { Text("Description (optional)") },
                    maxLines = 3,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("task_description_input"),
                )

                Spacer(modifier = Modifier.height(TaskOsSpacing.sm))

                Text(
                    text = "Category *",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(modifier = Modifier.height(TaskOsSpacing.xxs))

                if (uiState.categories.isEmpty()) {
                    EmptyStateCard(
                        icon = Icons.Filled.Category,
                        title = "No active categories",
                        message = "Create a category first before saving a task.",
                        actionLabel = "Go to Categories",
                        onAction = onGoToCategories,
                        actionTestTag = "task_editor_create_category_cta",
                    )
                } else {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(TaskOsSpacing.xs),
                        verticalArrangement = Arrangement.spacedBy(TaskOsSpacing.xs),
                    ) {
                        uiState.categories.forEach { category ->
                            FilterChip(
                                selected = draft.categoryId == category.id,
                                onClick = { viewModel.selectCategory(category.id) },
                                label = { Text(category.name) },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("task_category_chip_${category.id}"),
                            )
                        }
                    }
                }

                errors[TaskValidation.FIELD_CATEGORY]?.let { err ->
                    Text(
                        text = err,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier
                            .padding(top = 4.dp)
                            .testTag("task_category_error"),
                    )
                }

                // Optional Section Selector
                if (uiState.availableSections.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(TaskOsSpacing.sm))
                    Text(
                        text = "Section (optional)",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(modifier = Modifier.height(TaskOsSpacing.xxs))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(TaskOsSpacing.xs),
                        verticalArrangement = Arrangement.spacedBy(TaskOsSpacing.xs),
                    ) {
                        FilterChip(
                            selected = draft.sectionId == null,
                            onClick = { viewModel.updateDraft { it.copy(sectionId = null) } },
                            label = { Text("No section") },
                            modifier = Modifier.minimumInteractiveComponentSize(),
                        )
                        uiState.availableSections.forEach { section ->
                            FilterChip(
                                selected = draft.sectionId == section.id,
                                onClick = { viewModel.updateDraft { it.copy(sectionId = section.id) } },
                                label = { Text(section.name) },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("task_section_chip_${section.id}"),
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(TaskOsSpacing.sm))
                Text(
                    text = "Priority",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(modifier = Modifier.height(TaskOsSpacing.xxs))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(TaskOsSpacing.xs),
                    verticalArrangement = Arrangement.spacedBy(TaskOsSpacing.xs),
                ) {
                    TaskPriority.entries.forEach { option ->
                        FilterChip(
                            selected = draft.priority == option,
                            onClick = { viewModel.updateDraft { it.copy(priority = option) } },
                            label = { Text(priorityLabel(option)) },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("task_priority_chip_${option.name.lowercase()}"),
                        )
                    }
                }
            }

            // Measurement & Completion Policy
            TaskOsSectionHeader(
                title = "Measurement & Policy",
                subtitle = "Choose simple Yes/No completion or a measurable quantity target",
            )

            TaskOsSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(TaskOsSpacing.xs),
                    verticalArrangement = Arrangement.spacedBy(TaskOsSpacing.xs),
                ) {
                    MeasurementType.entries.forEach { type ->
                        val label = if (type == MeasurementType.YES_NO) "Yes / No" else "Quantity"
                        FilterChip(
                            selected = draft.measurementType == type,
                            onClick = { viewModel.updateDraft { it.copy(measurementType = type) } },
                            label = { Text(label) },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("task_measurement_${type.name.lowercase()}"),
                        )
                    }
                }

                if (draft.measurementType == MeasurementType.QUANTITY) {
                    Spacer(modifier = Modifier.height(TaskOsSpacing.sm))
                    OutlinedTextField(
                        value = draft.measurementTargetInput,
                        onValueChange = { value ->
                            viewModel.updateDraft { it.copy(measurementTargetInput = value) }
                        },
                        label = { Text("Target Amount *") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        isError = errors[TaskValidation.FIELD_TARGET] != null,
                        supportingText = errors[TaskValidation.FIELD_TARGET]?.let { err ->
                            { Text(text = err, modifier = Modifier.testTag("task_target_error")) }
                        },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("task_target_input"),
                    )

                    Spacer(modifier = Modifier.height(TaskOsSpacing.sm))
                    Text(
                        text = "Measurement Unit *",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(modifier = Modifier.height(TaskOsSpacing.xxs))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(TaskOsSpacing.xs),
                        verticalArrangement = Arrangement.spacedBy(TaskOsSpacing.xs),
                    ) {
                        uiState.measurementUnits.forEach { unit ->
                            val selected = draft.measurementUnitId == unit.id ||
                                (draft.measurementUnitId == null && draft.measurementUnit == unit.symbol)
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    viewModel.updateDraft {
                                        it.copy(
                                            measurementUnit = unit.symbol,
                                            measurementUnitId = unit.id,
                                        )
                                    }
                                },
                                label = { Text("${unit.name} (${unit.symbol})") },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("task_unit_${unit.id}"),
                            )
                        }
                        FilterChip(
                            selected = false,
                            onClick = { showCustomUnitDialog = true },
                            label = { Text("+ Custom Unit") },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Filled.Add,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                            },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("task_add_custom_unit_button"),
                        )
                    }

                    errors[TaskValidation.FIELD_UNIT]?.let { err ->
                        Text(
                            text = err,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier
                                .padding(top = 4.dp)
                                .testTag("task_unit_error"),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(TaskOsSpacing.sm))
                Text(
                    text = "Completion Policy",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(modifier = Modifier.height(TaskOsSpacing.xxs))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(TaskOsSpacing.xs),
                    verticalArrangement = Arrangement.spacedBy(TaskOsSpacing.xs),
                ) {
                    CompletionPolicy.entries.forEach { policy ->
                        FilterChip(
                            selected = draft.completionPolicy == policy,
                            onClick = { viewModel.updateDraft { it.copy(completionPolicy = policy) } },
                            label = { Text(completionPolicyLabel(policy)) },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("task_policy_${policy.name.lowercase()}"),
                        )
                    }
                }
            }

            // Schedule & Time Window
            TaskOsSectionHeader(
                title = "Schedule & Recurrence",
                subtitle = "Configure time window, timezone, recurrence rules, and upcoming preview",
            )

            TaskOsSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(TaskOsSpacing.xs),
                ) {
                    OutlinedTextField(
                        value = draft.scheduledStartTime,
                        onValueChange = { time -> viewModel.updateDraft { it.copy(scheduledStartTime = time) } },
                        label = { Text("Start (HH:mm)") },
                        trailingIcon = {
                            IconButton(onClick = { pickingTimeForStart = true }) {
                                Icon(Icons.Filled.AccessTime, contentDescription = "Pick start time")
                            }
                        },
                        isError = errors[TaskValidation.FIELD_START_TIME] != null,
                        supportingText = errors[TaskValidation.FIELD_START_TIME]?.let { err ->
                            { Text(err) }
                        },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("task_start_time_input"),
                    )

                    OutlinedTextField(
                        value = draft.scheduledEndTime,
                        onValueChange = { time -> viewModel.updateDraft { it.copy(scheduledEndTime = time) } },
                        label = { Text("End (HH:mm)") },
                        trailingIcon = {
                            IconButton(onClick = { pickingTimeForStart = false }) {
                                Icon(Icons.Filled.AccessTime, contentDescription = "Pick end time")
                            }
                        },
                        isError = errors[TaskValidation.FIELD_END_TIME] != null,
                        supportingText = errors[TaskValidation.FIELD_END_TIME]?.let { err ->
                            { Text(err) }
                        },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("task_end_time_input"),
                    )
                }

                if (ScheduleDateHelper.isOvernightWindow(draft.scheduledStartTime, draft.scheduledEndTime)) {
                    Spacer(modifier = Modifier.height(TaskOsSpacing.xs))
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = MaterialTheme.colorScheme.tertiaryContainer,
                        contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                        modifier = Modifier.testTag("task_overnight_banner"),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Info,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = "Overnight schedule detected: end time resolves on the following calendar day.",
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(TaskOsSpacing.sm))
                OutlinedTextField(
                    value = draft.timezoneId,
                    onValueChange = { tz -> viewModel.updateDraft { it.copy(timezoneId = tz) } },
                    label = { Text("Timezone ID") },
                    isError = errors[TaskValidation.FIELD_TIMEZONE] != null,
                    supportingText = errors[TaskValidation.FIELD_TIMEZONE]?.let { err ->
                        { Text(text = err, modifier = Modifier.testTag("task_timezone_error")) }
                    },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("task_timezone_input"),
                )

                Spacer(modifier = Modifier.height(TaskOsSpacing.sm))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Repeat,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = "Recurrence Pattern",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
                Spacer(modifier = Modifier.height(TaskOsSpacing.xxs))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(TaskOsSpacing.xs),
                    verticalArrangement = Arrangement.spacedBy(TaskOsSpacing.xs),
                ) {
                    RecurrenceType.entries.forEach { rec ->
                        FilterChip(
                            selected = draft.recurrenceType == rec,
                            onClick = { viewModel.selectRecurrenceType(rec) },
                            label = { Text(recurrenceLabel(rec)) },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("task_recurrence_${rec.name.lowercase()}"),
                        )
                    }
                }

                if (draft.recurrenceType == RecurrenceType.NONE) {
                    Spacer(modifier = Modifier.height(TaskOsSpacing.sm))
                    Text(
                        text = if (uiState.isEditMode) {
                            "Scheduled Date (optional)"
                        } else {
                            "Initial Scheduled Date (optional)"
                        },
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(modifier = Modifier.height(TaskOsSpacing.xxs))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(TaskOsSpacing.xs),
                        verticalArrangement = Arrangement.spacedBy(TaskOsSpacing.xs),
                    ) {
                        FilterChip(
                            selected = draft.scheduledDate.isBlank(),
                            onClick = { viewModel.updateDraft { it.copy(scheduledDate = "") } },
                            label = { Text("Template Only") },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("task_date_none_chip"),
                        )
                        FilterChip(
                            selected = draft.scheduledDate == todayIso,
                            onClick = { viewModel.updateDraft { it.copy(scheduledDate = todayIso) } },
                            label = { Text("Today ($todayIso)") },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("task_date_today_chip"),
                        )
                        FilterChip(
                            selected = draft.scheduledDate == tomorrowIso,
                            onClick = { viewModel.updateDraft { it.copy(scheduledDate = tomorrowIso) } },
                            label = { Text("Tomorrow") },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("task_date_tomorrow_chip"),
                        )
                    }

                    Spacer(modifier = Modifier.height(TaskOsSpacing.xs))
                    OutlinedTextField(
                        value = draft.scheduledDate,
                        onValueChange = { date -> viewModel.updateDraft { it.copy(scheduledDate = date) } },
                        label = { Text("Scheduled Date (YYYY-MM-DD, optional)") },
                        isError = errors[TaskValidation.FIELD_DATE] != null,
                        supportingText = errors[TaskValidation.FIELD_DATE]?.let { err ->
                            { Text(text = err, modifier = Modifier.testTag("task_date_error")) }
                        },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("task_date_input"),
                    )
                } else {
                    Spacer(modifier = Modifier.height(TaskOsSpacing.sm))
                    HorizontalDivider()
                    Spacer(modifier = Modifier.height(TaskOsSpacing.sm))

                    // Interval & Start Date
                    val intervalUnit = when (draft.recurrenceType) {
                        RecurrenceType.DAILY -> "day(s)"
                        RecurrenceType.WEEKLY -> "week(s)"
                        RecurrenceType.MONTHLY -> "month(s)"
                        RecurrenceType.YEARLY -> "year(s)"
                        RecurrenceType.NONE -> ""
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(TaskOsSpacing.xs),
                    ) {
                        OutlinedTextField(
                            value = draft.recurrenceIntervalInput,
                            onValueChange = { value ->
                                viewModel.updateDraft { it.copy(recurrenceIntervalInput = value) }
                            },
                            label = { Text("Every N $intervalUnit") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            isError = errors[TaskValidation.FIELD_RECURRENCE_INTERVAL] != null,
                            supportingText = errors[TaskValidation.FIELD_RECURRENCE_INTERVAL]?.let { err ->
                                { Text(text = err, modifier = Modifier.testTag("task_recurrence_interval_error")) }
                            },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("task_recurrence_interval_input"),
                        )

                        OutlinedTextField(
                            value = draft.recurrenceStartDate,
                            onValueChange = { date ->
                                viewModel.updateDraft { it.copy(recurrenceStartDate = date) }
                            },
                            label = { Text("Start Date") },
                            placeholder = { Text(todayIso) },
                            isError = errors[TaskValidation.FIELD_RECURRENCE_START_DATE] != null,
                            supportingText = errors[TaskValidation.FIELD_RECURRENCE_START_DATE]?.let { err ->
                                { Text(text = err, modifier = Modifier.testTag("task_recurrence_start_date_error")) }
                            },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1.3f)
                                .testTag("task_recurrence_start_date_input"),
                        )
                    }

                    Spacer(modifier = Modifier.height(TaskOsSpacing.xxs))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(TaskOsSpacing.xs),
                        verticalArrangement = Arrangement.spacedBy(TaskOsSpacing.xs),
                    ) {
                        FilterChip(
                            selected = draft.recurrenceStartDate == todayIso,
                            onClick = { viewModel.updateDraft { it.copy(recurrenceStartDate = todayIso) } },
                            label = { Text("Start Today") },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("task_recurrence_start_today_chip"),
                        )
                        FilterChip(
                            selected = draft.recurrenceStartDate == tomorrowIso,
                            onClick = { viewModel.updateDraft { it.copy(recurrenceStartDate = tomorrowIso) } },
                            label = { Text("Start Tomorrow") },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("task_recurrence_start_tomorrow_chip"),
                        )
                    }

                    // WEEKLY: Day of week selector
                    if (draft.recurrenceType == RecurrenceType.WEEKLY) {
                        Spacer(modifier = Modifier.height(TaskOsSpacing.sm))
                        Text(
                            text = "Repeat On Weekdays *",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Spacer(modifier = Modifier.height(TaskOsSpacing.xxs))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(TaskOsSpacing.xs),
                            verticalArrangement = Arrangement.spacedBy(TaskOsSpacing.xs),
                        ) {
                            DayOfWeek.entries.forEach { day ->
                                val iso = day.value
                                FilterChip(
                                    selected = iso in draft.recurrenceDaysOfWeek,
                                    onClick = { viewModel.toggleWeekday(iso) },
                                    label = {
                                        Text(day.getDisplayName(TextStyle.SHORT, Locale.getDefault()))
                                    },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("task_weekday_$iso"),
                                )
                            }
                        }
                        errors[TaskValidation.FIELD_RECURRENCE_DAYS]?.let { err ->
                            Text(
                                text = err,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                                modifier = Modifier
                                    .padding(top = 4.dp)
                                    .testTag("task_recurrence_days_error"),
                            )
                        }
                    }

                    // MONTHLY: Specific day vs Last day of month + missing-day policy
                    if (draft.recurrenceType == RecurrenceType.MONTHLY) {
                        Spacer(modifier = Modifier.height(TaskOsSpacing.sm))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "Last day of every month",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Switch(
                                checked = draft.recurrenceLastDayOfMonth,
                                onCheckedChange = { isLast ->
                                    viewModel.updateDraft { it.copy(recurrenceLastDayOfMonth = isLast) }
                                },
                                modifier = Modifier.testTag("task_monthly_last_day_switch"),
                            )
                        }

                        if (!draft.recurrenceLastDayOfMonth) {
                            Spacer(modifier = Modifier.height(TaskOsSpacing.xs))
                            OutlinedTextField(
                                value = draft.recurrenceDayOfMonthInput,
                                onValueChange = { value ->
                                    viewModel.updateDraft { it.copy(recurrenceDayOfMonthInput = value) }
                                },
                                label = { Text("Day of Month (1–31)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                isError = errors[TaskValidation.FIELD_RECURRENCE_DAY_OF_MONTH] != null,
                                supportingText = errors[TaskValidation.FIELD_RECURRENCE_DAY_OF_MONTH]?.let { err ->
                                    { Text(text = err, modifier = Modifier.testTag("task_monthly_day_error")) }
                                },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("task_monthly_day_input"),
                            )

                            Spacer(modifier = Modifier.height(TaskOsSpacing.xs))
                            Text(
                                text = "If month has fewer days (e.g., Feb / Apr 31):",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(modifier = Modifier.height(TaskOsSpacing.xxs))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(TaskOsSpacing.xs),
                                verticalArrangement = Arrangement.spacedBy(TaskOsSpacing.xs),
                            ) {
                                MonthlyMissingDayPolicy.entries.forEach { policy ->
                                    val label = when (policy) {
                                        MonthlyMissingDayPolicy.CLAMP_TO_LAST_DAY -> "Use month end"
                                        MonthlyMissingDayPolicy.SKIP_MONTH -> "Skip month"
                                    }
                                    FilterChip(
                                        selected = draft.monthlyMissingDayPolicy == policy,
                                        onClick = {
                                            viewModel.updateDraft { it.copy(monthlyMissingDayPolicy = policy) }
                                        },
                                        label = { Text(label) },
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .testTag("task_monthly_policy_${policy.name.lowercase()}"),
                                    )
                                }
                            }
                        }
                    }

                    // YEARLY: Month + Day + Feb 29 policy
                    if (draft.recurrenceType == RecurrenceType.YEARLY) {
                        Spacer(modifier = Modifier.height(TaskOsSpacing.sm))
                        Text(
                            text = "Month of Year",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Spacer(modifier = Modifier.height(TaskOsSpacing.xxs))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(TaskOsSpacing.xs),
                            verticalArrangement = Arrangement.spacedBy(TaskOsSpacing.xs),
                        ) {
                            Month.entries.forEach { month ->
                                FilterChip(
                                    selected = draft.recurrenceMonthOfYear == month.value,
                                    onClick = {
                                        viewModel.updateDraft { it.copy(recurrenceMonthOfYear = month.value) }
                                    },
                                    label = {
                                        Text(month.getDisplayName(TextStyle.SHORT, Locale.getDefault()))
                                    },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("task_yearly_month_${month.value}"),
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(TaskOsSpacing.xs))
                        OutlinedTextField(
                            value = draft.recurrenceDayOfMonthInput,
                            onValueChange = { value ->
                                viewModel.updateDraft { it.copy(recurrenceDayOfMonthInput = value) }
                            },
                            label = { Text("Day of Month") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            isError = errors[TaskValidation.FIELD_RECURRENCE_DAY_OF_MONTH] != null,
                            supportingText = errors[TaskValidation.FIELD_RECURRENCE_DAY_OF_MONTH]?.let { err ->
                                { Text(text = err, modifier = Modifier.testTag("task_yearly_day_error")) }
                            },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("task_yearly_day_input"),
                        )

                        if (draft.recurrenceMonthOfYear == 2 &&
                            draft.recurrenceDayOfMonthInput.trim().toIntOrNull() == 29
                        ) {
                            Spacer(modifier = Modifier.height(TaskOsSpacing.xs))
                            Text(
                                text = "Feb 29 in Non-Leap Years",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(modifier = Modifier.height(TaskOsSpacing.xxs))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(TaskOsSpacing.xs),
                                verticalArrangement = Arrangement.spacedBy(TaskOsSpacing.xs),
                            ) {
                                YearlyLeapDayPolicy.entries.forEach { policy ->
                                    val label = when (policy) {
                                        YearlyLeapDayPolicy.FEBRUARY_28 -> "Feb 28"
                                        YearlyLeapDayPolicy.MARCH_1 -> "Mar 1"
                                        YearlyLeapDayPolicy.SKIP_YEAR -> "Skip non-leap years"
                                    }
                                    FilterChip(
                                        selected = draft.yearlyLeapDayPolicy == policy,
                                        onClick = {
                                            viewModel.updateDraft { it.copy(yearlyLeapDayPolicy = policy) }
                                        },
                                        label = { Text(label) },
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .testTag("task_yearly_leap_${policy.name.lowercase()}"),
                                    )
                                }
                            }
                        }
                    }

                    // Optional End Date & Max Occurrences
                    Spacer(modifier = Modifier.height(TaskOsSpacing.sm))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(TaskOsSpacing.xs),
                    ) {
                        OutlinedTextField(
                            value = draft.recurrenceEndDate,
                            onValueChange = { date ->
                                viewModel.updateDraft { it.copy(recurrenceEndDate = date) }
                            },
                            label = { Text("End Date (optional)") },
                            placeholder = { Text("YYYY-MM-DD") },
                            isError = errors[TaskValidation.FIELD_RECURRENCE_END_DATE] != null,
                            supportingText = errors[TaskValidation.FIELD_RECURRENCE_END_DATE]?.let { err ->
                                { Text(text = err, modifier = Modifier.testTag("task_recurrence_end_date_error")) }
                            },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1.2f)
                                .testTag("task_recurrence_end_date_input"),
                        )
                        OutlinedTextField(
                            value = draft.recurrenceMaxOccurrencesInput,
                            onValueChange = { value ->
                                viewModel.updateDraft { it.copy(recurrenceMaxOccurrencesInput = value) }
                            },
                            label = { Text("Max Count") },
                            placeholder = { Text("Optional") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            isError = errors[TaskValidation.FIELD_RECURRENCE_MAX_OCCURRENCES] != null,
                            supportingText = errors[TaskValidation.FIELD_RECURRENCE_MAX_OCCURRENCES]?.let { err ->
                                { Text(text = err, modifier = Modifier.testTag("task_recurrence_max_error")) }
                            },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("task_recurrence_max_occurrences_input"),
                        )
                    }

                    // Live Upcoming Occurrences Preview (computed by RecurrenceEngine)
                    Spacer(modifier = Modifier.height(TaskOsSpacing.sm))
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("task_recurrence_preview_card"),
                    ) {
                        Column(
                            modifier = Modifier.padding(TaskOsSpacing.sm),
                            verticalArrangement = Arrangement.spacedBy(TaskOsSpacing.xs),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.CalendarMonth,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp),
                                )
                                Text(
                                    text = "Upcoming Occurrences Preview",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }

                            if (uiState.upcomingPreviewDates.isEmpty()) {
                                Text(
                                    text = "No upcoming occurrences match the current recurrence configuration.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.testTag("task_recurrence_preview_empty"),
                                )
                            } else {
                                val timeSuffix = if (
                                    draft.scheduledStartTime.isNotBlank() ||
                                    draft.scheduledEndTime.isNotBlank()
                                ) {
                                    buildString {
                                        append(" · ")
                                        append(draft.scheduledStartTime.ifBlank { "—" })
                                        append("–")
                                        append(draft.scheduledEndTime.ifBlank { "—" })
                                        if (ScheduleDateHelper.isOvernightWindow(
                                                draft.scheduledStartTime,
                                                draft.scheduledEndTime,
                                            )
                                        ) {
                                            append(" (+1d)")
                                        }
                                    }
                                } else {
                                    ""
                                }
                                uiState.upcomingPreviewDates.forEachIndexed { index, date ->
                                    Text(
                                        text = "${index + 1}. ${ScheduleDateHelper.formatPreviewDate(date)} (${date})$timeSuffix",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.testTag("task_recurrence_preview_item_$index"),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Carry-Over, Scoring & Reminders
            TaskOsSectionHeader(
                title = "Advanced Preferences",
                subtitle = "Optional carry-over override, custom scoring, and reminder thresholds",
            )

            TaskOsSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "Carry-Over Behavior",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(modifier = Modifier.height(TaskOsSpacing.xxs))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(TaskOsSpacing.xs),
                    verticalArrangement = Arrangement.spacedBy(TaskOsSpacing.xs),
                ) {
                    CarryOverOverride.entries.forEach { override ->
                        FilterChip(
                            selected = draft.carryOverOverride == override,
                            onClick = { viewModel.updateDraft { it.copy(carryOverOverride = override) } },
                            label = { Text(carryOverLabel(override)) },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("task_carry_over_override_${override.name.lowercase()}"),
                        )
                    }
                }

                if (draft.carryOverOverride == CarryOverOverride.ENABLED) {
                    Spacer(modifier = Modifier.height(TaskOsSpacing.xs))
                    OutlinedTextField(
                        value = draft.carryOverExpirationHoursInput,
                        onValueChange = { hours ->
                            viewModel.updateDraft { it.copy(carryOverExpirationHoursInput = hours) }
                        },
                        label = { Text("Expiration Hours (optional)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        isError = errors[TaskValidation.FIELD_CARRY_OVER_HOURS] != null,
                        supportingText = errors[TaskValidation.FIELD_CARRY_OVER_HOURS]?.let { err ->
                            { Text(err) }
                        },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                Spacer(modifier = Modifier.height(TaskOsSpacing.sm))
                Text(
                    text = "Carry-Over Destination",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "Choose whether unfinished tasks move to the next day or next scheduled recurrence date",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(TaskOsSpacing.xxs))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(TaskOsSpacing.xs),
                    verticalArrangement = Arrangement.spacedBy(TaskOsSpacing.xs),
                ) {
                    CarryOverDestinationOverride.entries.forEach { destOverride ->
                        FilterChip(
                            selected = draft.carryOverDestinationOverride == destOverride,
                            onClick = {
                                viewModel.updateDraft { it.copy(carryOverDestinationOverride = destOverride) }
                            },
                            label = {
                                Text(
                                    carryOverDestinationOverrideLabel(
                                        override = destOverride,
                                        globalPolicy = uiState.globalCarryOverDestinationPolicy,
                                    ),
                                )
                            },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("task_carry_over_destination_${destOverride.name.lowercase()}"),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(TaskOsSpacing.sm))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Custom Point Scoring",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Switch(
                        checked = draft.customScoringEnabled,
                        onCheckedChange = { enabled ->
                            viewModel.updateDraft { it.copy(customScoringEnabled = enabled) }
                        },
                        modifier = Modifier.testTag("task_custom_scoring_switch"),
                    )
                }

                if (draft.customScoringEnabled) {
                    Spacer(modifier = Modifier.height(TaskOsSpacing.xs))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(TaskOsSpacing.xs),
                    ) {
                        OutlinedTextField(
                            value = draft.onTimePointsInput,
                            onValueChange = { v -> viewModel.updateDraft { it.copy(onTimePointsInput = v) } },
                            label = { Text("On-time") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                        OutlinedTextField(
                            value = draft.latePointsInput,
                            onValueChange = { v -> viewModel.updateDraft { it.copy(latePointsInput = v) } },
                            label = { Text("Late") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Spacer(modifier = Modifier.height(TaskOsSpacing.xs))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(TaskOsSpacing.xs),
                    ) {
                        OutlinedTextField(
                            value = draft.sameDayPointsInput,
                            onValueChange = { v -> viewModel.updateDraft { it.copy(sameDayPointsInput = v) } },
                            label = { Text("Same-day") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                        OutlinedTextField(
                            value = draft.missedPenaltyInput,
                            onValueChange = { v -> viewModel.updateDraft { it.copy(missedPenaltyInput = v) } },
                            label = { Text("Missed penalty") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    errors[TaskValidation.FIELD_SCORING]?.let { err ->
                        Text(
                            text = err,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(TaskOsSpacing.sm))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Custom Reminder Settings",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Switch(
                        checked = draft.customReminderEnabled,
                        onCheckedChange = { enabled ->
                            viewModel.updateDraft { it.copy(customReminderEnabled = enabled) }
                        },
                        modifier = Modifier.testTag("task_custom_reminder_switch"),
                    )
                }

                if (draft.customReminderEnabled) {
                    Spacer(modifier = Modifier.height(TaskOsSpacing.xs))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Reminders Enabled",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Switch(
                            checked = draft.remindersEnabled,
                            onCheckedChange = { enabled ->
                                viewModel.updateDraft { it.copy(remindersEnabled = enabled) }
                            },
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(TaskOsSpacing.xs),
                    ) {
                        OutlinedTextField(
                            value = draft.startReminderMinutesInput,
                            onValueChange = { v -> viewModel.updateDraft { it.copy(startReminderMinutesInput = v) } },
                            label = { Text("Before start (min)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                        OutlinedTextField(
                            value = draft.deadlineReminderMinutesInput,
                            onValueChange = { v -> viewModel.updateDraft { it.copy(deadlineReminderMinutesInput = v) } },
                            label = { Text("Before deadline (min)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    errors[TaskValidation.FIELD_REMINDERS]?.let { err ->
                        Text(
                            text = err,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                    }
                }
            }

            // Action Buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(TaskOsSpacing.sm),
            ) {
                OutlinedButton(
                    onClick = onCancel,
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("task_cancel_button"),
                ) {
                    Text("Cancel")
                }
                Button(
                    onClick = viewModel::saveTask,
                    enabled = !uiState.isSaving,
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("task_save_button"),
                ) {
                    Text(
                        when {
                            uiState.isSaving -> "Saving..."
                            uiState.isEditMode -> "Update Task"
                            else -> "Create Task"
                        },
                    )
                }
            }

            Spacer(modifier = Modifier.height(TaskOsSpacing.md))
        }
    }

    if (showCustomUnitDialog) {
        CustomMeasurementUnitDialog(
            onCreate = { name, symbol ->
                viewModel.createCustomUnit(name, symbol)
                showCustomUnitDialog = false
            },
            onDismiss = { showCustomUnitDialog = false },
        )
    }

    pickingTimeForStart?.let { isStart ->
        val initialRaw = if (isStart) draft.scheduledStartTime else draft.scheduledEndTime
        val initialParts = initialRaw.split(":")
        val initHour = initialParts.getOrNull(0)?.toIntOrNull()?.coerceIn(0, 23) ?: 9
        val initMin = initialParts.getOrNull(1)?.toIntOrNull()?.coerceIn(0, 59) ?: 0
        val pickerState = rememberTimePickerState(
            initialHour = initHour,
            initialMinute = initMin,
            is24Hour = true,
        )
        AlertDialog(
            onDismissRequest = { pickingTimeForStart = null },
            title = { Text(if (isStart) "Pick Start Time" else "Pick End Time") },
            text = { TimePicker(state = pickerState) },
            confirmButton = {
                Button(
                    onClick = {
                        val formatted = String.format(
                            Locale.US,
                            "%02d:%02d",
                            pickerState.hour,
                            pickerState.minute,
                        )
                        viewModel.updateDraft {
                            if (isStart) {
                                it.copy(scheduledStartTime = formatted)
                            } else {
                                it.copy(scheduledEndTime = formatted)
                            }
                        }
                        pickingTimeForStart = null
                    },
                    modifier = Modifier.minimumInteractiveComponentSize(),
                ) {
                    Text("Apply")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { pickingTimeForStart = null },
                    modifier = Modifier.minimumInteractiveComponentSize(),
                ) {
                    Text("Cancel")
                }
            },
        )
    }
}

@Composable
private fun CustomMeasurementUnitDialog(
    onCreate: (String, String) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by remember { mutableStateOf("") }
    var symbol by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New Measurement Unit") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(TaskOsSpacing.sm)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Unit Name *") },
                    placeholder = { Text("e.g., Chapters") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("custom_unit_name_input"),
                )
                OutlinedTextField(
                    value = symbol,
                    onValueChange = { symbol = it },
                    label = { Text("Symbol / Short Label") },
                    placeholder = { Text("e.g., ch") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("custom_unit_symbol_input"),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onCreate(name, symbol) },
                enabled = name.trim().isNotEmpty(),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("custom_unit_save_button"),
            ) {
                Text("Add Unit")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.minimumInteractiveComponentSize(),
            ) {
                Text("Cancel")
            }
        },
    )
}
