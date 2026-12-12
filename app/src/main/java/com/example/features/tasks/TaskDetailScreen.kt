package com.example.features.tasks

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.RestoreFromTrash
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.ui.text.input.KeyboardType
import com.example.domain.models.CompletionEventType
import com.example.domain.models.CompletionStatus
import com.example.domain.models.MeasurementType
import com.example.domain.models.OccurrenceStatus
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.common.ScheduleDateHelper
import com.example.core.theme.CategoryChip
import com.example.core.theme.ConfirmActionDialog
import com.example.core.theme.EmptyStateCard
import com.example.core.theme.OccurrenceStatusBadge
import com.example.core.theme.TaskOsSectionHeader
import com.example.core.theme.TaskOsSpacing
import com.example.core.theme.TaskOsSurfaceCard
import com.example.core.theme.TaskPriorityBadge
import com.example.core.theme.carryOverDestinationOverrideLabel
import com.example.core.theme.carryOverLabel
import com.example.core.theme.completionEventLabel
import com.example.core.theme.completionPolicyLabel
import com.example.core.theme.measurementSummary
import com.example.core.theme.priorityLabel
import com.example.core.theme.recurrenceLabel
import com.example.domain.models.MonthlyMissingDayPolicy
import com.example.domain.models.RecurrenceType
import com.example.domain.models.TaskPriority
import com.example.domain.models.TaskTemplate
import com.example.domain.models.YearlyLeapDayPolicy
import java.time.DayOfWeek
import java.time.Month
import java.time.format.TextStyle
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TaskDetailScreen(
    viewModel: TaskDetailViewModel,
    onEditTask: (String) -> Unit,
    onOpenCategory: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var confirmArchive by remember { mutableStateOf(false) }
    var progressDialogOccurrence by remember { mutableStateOf<com.example.domain.models.TaskOccurrence?>(null) }
    var progressInput by remember { mutableStateOf("") }

    Box(
        modifier = modifier
            .fillMaxSize()
            .testTag("screen_task_detail"),
        contentAlignment = Alignment.TopCenter,
    ) {
        if (uiState.isLoading) {
            CircularProgressIndicator(
                modifier = Modifier
                    .align(Alignment.Center)
                    .testTag("task_detail_loading"),
            )
        } else if (uiState.template == null) {
            Box(
                modifier = Modifier
                    .widthIn(max = TaskOsSpacing.maxContentWidth)
                    .padding(TaskOsSpacing.md),
            ) {
                EmptyStateCard(
                    icon = Icons.Filled.Checklist,
                    title = "Task not found",
                    message = "This task template could not be loaded.",
                )
            }
        } else {
            val task = uiState.template!!
            val category = uiState.category
            val section = uiState.section
            val occurrencesById = remember(uiState.occurrences) {
                uiState.occurrences.associateBy { it.id }
            }
            val carriedChildByOriginalId = remember(uiState.occurrences) {
                uiState.occurrences
                    .filter { it.isCarryOver && it.originalOccurrenceId != null }
                    .associateBy { it.originalOccurrenceId!! }
            }

            LazyColumn(
                modifier = Modifier
                    .widthIn(max = TaskOsSpacing.maxContentWidth)
                    .fillMaxSize(),
                contentPadding = PaddingValues(TaskOsSpacing.md),
                verticalArrangement = Arrangement.spacedBy(TaskOsSpacing.md),
            ) {
                // Header Summary Card
                item {
                    TaskOsSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top,
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Text(
                                    text = task.title,
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                if (task.description.isNotBlank()) {
                                    Text(
                                        text = task.description,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            TaskPriorityBadge(priority = task.priority)
                        }

                        Spacer(modifier = Modifier.height(TaskOsSpacing.sm))

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(TaskOsSpacing.xs),
                            verticalArrangement = Arrangement.spacedBy(TaskOsSpacing.xs),
                        ) {
                            if (category != null) {
                                CategoryChip(
                                    name = category.name,
                                    iconKey = category.icon,
                                    colorValue = category.color,
                                    onClick = { onOpenCategory(category.id) },
                                )
                            }
                            if (section != null) {
                                Surface(
                                    shape = MaterialTheme.shapes.small,
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                ) {
                                    Text(
                                        text = "Section: ${section.name}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    )
                                }
                            }
                            if (task.archivedAt != null) {
                                Surface(
                                    shape = MaterialTheme.shapes.small,
                                    color = MaterialTheme.colorScheme.errorContainer,
                                ) {
                                    Text(
                                        text = "Archived",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(TaskOsSpacing.md))

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(TaskOsSpacing.xs),
                            verticalArrangement = Arrangement.spacedBy(TaskOsSpacing.xs),
                        ) {
                            Button(
                                onClick = { onEditTask(task.id) },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("task_detail_edit_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Edit,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.size(6.dp))
                                Text("Edit Task")
                            }
                            if (task.archivedAt == null) {
                                OutlinedButton(
                                    onClick = { confirmArchive = true },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("task_detail_archive_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Archive,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(modifier = Modifier.size(6.dp))
                                    Text("Archive")
                                }
                            } else {
                                OutlinedButton(
                                    onClick = viewModel::restoreTask,
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("task_detail_restore_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.RestoreFromTrash,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(modifier = Modifier.size(6.dp))
                                    Text("Restore")
                                }
                            }
                        }
                    }
                }

                // Quick Priority Update
                item {
                    TaskOsSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "Priority",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Spacer(modifier = Modifier.height(TaskOsSpacing.xs))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(TaskOsSpacing.xs),
                            verticalArrangement = Arrangement.spacedBy(TaskOsSpacing.xs),
                        ) {
                            TaskPriority.entries.forEach { option ->
                                FilterChip(
                                    selected = task.priority == option,
                                    onClick = { viewModel.updatePriority(option) },
                                    label = { Text(priorityLabel(option)) },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("task_detail_priority_${option.name.lowercase()}"),
                                )
                            }
                        }
                    }
                }

                // Schedule, Measurement & Preferences
                item {
                    TaskOsSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(TaskOsSpacing.xs),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Schedule,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                            )
                            Text(
                                text = "Configuration",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                        Spacer(modifier = Modifier.height(TaskOsSpacing.sm))

                        DetailRow(label = "Measurement", value = measurementSummary(task))
                        DetailRow(label = "Completion Policy", value = completionPolicyLabel(task.completionPolicy))
                        val timeWindow = if (task.scheduledStartTime != null || task.scheduledEndTime != null) {
                            buildString {
                                append(task.scheduledStartTime ?: "—")
                                append(" to ")
                                append(task.scheduledEndTime ?: "—")
                                if (ScheduleDateHelper.isOvernightWindow(task.scheduledStartTime, task.scheduledEndTime)) {
                                    append(" (Overnight · ends next day)")
                                }
                            }
                        } else {
                            "No fixed time window"
                        }
                        DetailRow(label = "Time Window", value = timeWindow)
                        DetailRow(label = "Timezone", value = task.timezoneId)
                        DetailRow(label = "Recurrence", value = recurrenceDetailSummary(task))
                        val carryOverText = buildString {
                            append(carryOverLabel(task.carryOverOverride))
                            task.carryOverExpirationHours?.let { append(" (${it}h expiry)") }
                        }
                        DetailRow(label = "Carry-Over", value = carryOverText)
                        DetailRow(
                            label = "Carry-Over Destination",
                            value = carryOverDestinationOverrideLabel(
                                override = task.carryOverDestinationOverride,
                                globalPolicy = uiState.globalCarryOverDestinationPolicy,
                            ),
                        )

                        task.customScoringConfiguration?.let { scoring ->
                            DetailRow(
                                label = "Custom Scoring",
                                value = "On-time ${scoring.onTimePoints} · Late ${scoring.lateCompletionPoints} · Same-day ${scoring.sameDayPoints} · Missed ${scoring.missedPenaltyPoints}",
                            )
                        }

                        task.customReminderPreferences?.let { reminders ->
                            DetailRow(
                                label = "Custom Reminders",
                                value = if (reminders.remindersEnabled) {
                                    "${reminders.defaultStartReminderMinutesBefore}m before start, ${reminders.defaultDeadlineReminderMinutesBefore}m before deadline"
                                } else {
                                    "Disabled for this task"
                                },
                            )
                        }

                        DetailRow(
                            label = "Created",
                            value = ScheduleDateHelper.formatTimestampDate(task.createdAt, task.timezoneId),
                        )
                        DetailRow(
                            label = "Last Updated",
                            value = ScheduleDateHelper.formatTimestampDate(task.updatedAt, task.timezoneId),
                        )
                    }
                }

                // Historical / Scheduled Occurrences (Read-Only)
                item {
                    TaskOsSectionHeader(
                        title = "Scheduled Occurrences (${uiState.occurrences.size})",
                        subtitle = "Occurrence snapshots remain preserved across template edits and archiving",
                    )
                }

                if (uiState.occurrences.isEmpty()) {
                    item {
                        TaskOsSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = "No occurrences recorded for this task template yet.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                } else {
                    items(uiState.occurrences, key = { it.id }) { occurrence ->
                        TaskOsSurfaceCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("task_detail_occurrence_${occurrence.id}"),
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(TaskOsSpacing.xs),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(2.dp),
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            Text(
                                                text = occurrence.templateTitleSnapshot,
                                                style = MaterialTheme.typography.titleSmall,
                                                color = MaterialTheme.colorScheme.onSurface,
                                            )
                                            if (occurrence.isCarryOver) {
                                                Surface(
                                                    shape = MaterialTheme.shapes.extraSmall,
                                                    color = MaterialTheme.colorScheme.secondaryContainer,
                                                    modifier = Modifier.testTag("carry_over_badge_${occurrence.id}"),
                                                ) {
                                                    Text(
                                                        text = "Carried Over",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                                    )
                                                }
                                            }
                                        }
                                        Text(
                                            text = "Date: ${occurrence.scheduledDate} · ${occurrence.timezoneId}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                        if (occurrence.isCarryOver) {
                                            val sourceDate = occurrence.originalOccurrenceId?.let { origId ->
                                                occurrencesById[origId]?.scheduledDate
                                            }
                                            val carrySourceLabel = if (sourceDate != null) {
                                                "Carried over from $sourceDate"
                                            } else {
                                                "Carried over from an earlier scheduled day"
                                            }
                                            Text(
                                                text = carrySourceLabel,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.secondary,
                                                modifier = Modifier.testTag("carry_over_source_${occurrence.id}"),
                                            )
                                        }
                                    }
                                    OccurrenceStatusBadge(status = occurrence.status)
                                }

                                if (occurrence.measurementTypeSnapshot == MeasurementType.QUANTITY) {
                                    val current = occurrence.measurementValue ?: 0.0
                                    val target = occurrence.measurementTargetSnapshot ?: 0.0
                                    val unit = occurrence.measurementUnitSnapshot.orEmpty()
                                    val progressFraction = if (target > 0.0) (current / target).toFloat().coerceIn(0f, 1f) else 0f
                                    val percent = (progressFraction * 100).toInt()

                                    Column(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                        ) {
                                            Text(
                                                text = "Progress: $current / $target $unit ($percent%)",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.onSurface,
                                            )
                                            Text(
                                                text = completionPolicyLabel(occurrence.completionPolicySnapshot),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                        LinearProgressIndicator(
                                            progress = { progressFraction },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(6.dp)
                                                .testTag("progress_bar_${occurrence.id}"),
                                        )
                                    }
                                }

                                // Execution Actions
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(TaskOsSpacing.xs),
                                    verticalArrangement = Arrangement.spacedBy(TaskOsSpacing.xs),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    if (occurrence.status == OccurrenceStatus.PENDING) {
                                        Button(
                                            onClick = { viewModel.startOccurrence(occurrence.id) },
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .testTag("start_occurrence_${occurrence.id}"),
                                        ) {
                                            Text("Start Task")
                                        }
                                        OutlinedButton(
                                            onClick = { viewModel.completeOccurrence(occurrence.id) },
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .testTag("complete_occurrence_${occurrence.id}"),
                                        ) {
                                            Text("Complete")
                                        }
                                    } else if (occurrence.status == OccurrenceStatus.IN_PROGRESS || occurrence.status == OccurrenceStatus.PARTIAL) {
                                        if (occurrence.measurementTypeSnapshot == MeasurementType.QUANTITY) {
                                            OutlinedButton(
                                                onClick = {
                                                    progressDialogOccurrence = occurrence
                                                    progressInput = ""
                                                },
                                                modifier = Modifier
                                                    .minimumInteractiveComponentSize()
                                                    .testTag("add_progress_${occurrence.id}"),
                                            ) {
                                                Text("Log Progress")
                                            }
                                        }
                                        Button(
                                            onClick = { viewModel.completeOccurrence(occurrence.id) },
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .testTag("complete_occurrence_${occurrence.id}"),
                                        ) {
                                            Text("Complete")
                                        }
                                    } else if (occurrence.status == OccurrenceStatus.COMPLETED) {
                                        OutlinedButton(
                                            onClick = { viewModel.undoCompletion(occurrence.id) },
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .testTag("undo_occurrence_${occurrence.id}"),
                                        ) {
                                            Text("Undo Completion")
                                        }
                                    } else if (occurrence.status == OccurrenceStatus.CARRIED_OVER) {
                                        val destinationDate = carriedChildByOriginalId[occurrence.id]?.scheduledDate
                                        val carryDestLabel = if (destinationDate != null) {
                                            "Carried forward to $destinationDate"
                                        } else {
                                            "Carried forward to next scheduled date"
                                        }
                                        Text(
                                            text = carryDestLabel,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier
                                                .padding(vertical = 4.dp)
                                                .testTag("carry_over_destination_${occurrence.id}"),
                                        )
                                    }
                                }

                                val occurrenceEvents = uiState.completionEventsByOccurrenceId[occurrence.id].orEmpty()
                                if (occurrenceEvents.isNotEmpty()) {
                                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("occurrence_completion_history_${occurrence.id}"),
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Text(
                                            text = "Completion History (${occurrenceEvents.size})",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = MaterialTheme.colorScheme.onSurface,
                                        )
                                        occurrenceEvents.forEachIndexed { index, event ->
                                            val outcomeText = buildString {
                                                append(completionEventLabel(event.eventType))
                                                if (event.completionStatus == CompletionStatus.PARTIAL) {
                                                    append(" · Partial")
                                                }
                                                event.measurementValue?.let { measured ->
                                                    val formattedValue = if (measured % 1.0 == 0.0) {
                                                        measured.toLong().toString()
                                                    } else {
                                                        measured.toString()
                                                    }
                                                    val unitLabel = occurrence.measurementUnitSnapshot.orEmpty()
                                                    append(" ($formattedValue")
                                                    if (unitLabel.isNotBlank()) {
                                                        append(" $unitLabel")
                                                    }
                                                    append(")")
                                                }
                                            }
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .testTag("completion_event_${occurrence.id}_$index"),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                Text(
                                                    text = outcomeText,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = if (event.eventType == CompletionEventType.COMPLETED) {
                                                        MaterialTheme.colorScheme.primary
                                                    } else {
                                                        MaterialTheme.colorScheme.onSurfaceVariant
                                                    },
                                                )
                                                Text(
                                                    text = ScheduleDateHelper.formatTimestampDate(
                                                        epochMillis = event.recordedAt,
                                                        timezoneId = occurrence.timezoneId,
                                                    ),
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (confirmArchive && uiState.template != null) {
        ConfirmActionDialog(
            title = "Archive Task?",
            message = "Archiving \"${uiState.template!!.title}\" preserves all historical occurrences and records.",
            confirmLabel = "Archive",
            isDestructive = true,
            onConfirm = {
                viewModel.archiveTask()
                confirmArchive = false
            },
            onDismiss = { confirmArchive = false },
            confirmTestTag = "confirm_archive_task_detail_button",
        )
    }

    if (uiState.errorMessage != null) {
        AlertDialog(
            onDismissRequest = viewModel::clearError,
            title = { Text("Task Action Notice") },
            text = {
                Text(
                    text = uiState.errorMessage!!,
                    modifier = Modifier.testTag("task_detail_error_message"),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = viewModel::clearError,
                    modifier = Modifier.testTag("dismiss_error_button"),
                ) {
                    Text("OK")
                }
            },
        )
    }

    progressDialogOccurrence?.let { targetOcc ->
        AlertDialog(
            onDismissRequest = { progressDialogOccurrence = null },
            title = { Text("Log Progress") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Enter quantity to add to current progress:")
                    OutlinedTextField(
                        value = progressInput,
                        onValueChange = { progressInput = it },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("progress_input_field"),
                        label = { Text("Quantity") },
                        singleLine = true,
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val value = progressInput.toDoubleOrNull() ?: -1.0
                        viewModel.recordProgress(targetOcc.id, value)
                        progressDialogOccurrence = null
                        progressInput = ""
                    },
                    modifier = Modifier.testTag("submit_progress_button"),
                ) {
                    Text("Add Progress")
                }
            },
            dismissButton = {
                TextButton(onClick = { progressDialogOccurrence = null }) {
                    Text("Cancel")
                }
            },
        )
    }
}

@Composable
private fun DetailRow(
    label: String,
    value: String,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(0.42f),
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(0.58f),
        )
    }
}

private fun recurrenceDetailSummary(task: TaskTemplate): String {
    val cfg = task.recurrenceConfiguration
    if (task.recurrenceType == RecurrenceType.NONE) {
        return cfg.startDate?.let { "One-time · $it" } ?: recurrenceLabel(RecurrenceType.NONE)
    }
    val interval = cfg.interval.coerceAtLeast(1)
    val base = when (task.recurrenceType) {
        RecurrenceType.NONE -> recurrenceLabel(RecurrenceType.NONE)
        RecurrenceType.DAILY -> if (interval == 1) "Daily" else "Every $interval days"
        RecurrenceType.WEEKLY -> {
            val days = cfg.daysOfWeek
                .filter { it in 1..7 }
                .sorted()
                .joinToString(", ") { iso ->
                    DayOfWeek.of(iso).getDisplayName(TextStyle.SHORT, Locale.getDefault())
                }
            val freq = if (interval == 1) "Weekly" else "Every $interval weeks"
            if (days.isNotEmpty()) "$freq ($days)" else freq
        }
        RecurrenceType.MONTHLY -> {
            val freq = if (interval == 1) "Monthly" else "Every $interval months"
            if (cfg.lastDayOfMonth) {
                "$freq (Last day)"
            } else {
                val day = cfg.dayOfMonth ?: "—"
                val policy = when (cfg.missingDayPolicy) {
                    MonthlyMissingDayPolicy.CLAMP_TO_LAST_DAY -> "clamp"
                    MonthlyMissingDayPolicy.SKIP_MONTH -> "skip missing"
                }
                "$freq (Day $day, $policy)"
            }
        }
        RecurrenceType.YEARLY -> {
            val freq = if (interval == 1) "Yearly" else "Every $interval years"
            val monthName = cfg.monthOfYear?.let {
                Month.of(it.coerceIn(1, 12)).getDisplayName(TextStyle.SHORT, Locale.getDefault())
            } ?: "—"
            val day = cfg.dayOfMonth ?: "—"
            val leapNote = if (cfg.monthOfYear == 2 && cfg.dayOfMonth == 29) {
                when (cfg.yearlyLeapDayPolicy) {
                    YearlyLeapDayPolicy.FEBRUARY_28 -> ", non-leap: Feb 28"
                    YearlyLeapDayPolicy.MARCH_1 -> ", non-leap: Mar 1"
                    YearlyLeapDayPolicy.SKIP_YEAR -> ", leap years only"
                }
            } else {
                ""
            }
            "$freq ($monthName $day$leapNote)"
        }
    }
    val extras = buildList {
        cfg.startDate?.let { add("from $it") }
        cfg.endDate?.let { add("until $it") }
        cfg.maxOccurrences?.let { add("max $it") }
    }
    return if (extras.isEmpty()) base else "$base · ${extras.joinToString(" · ")}"
}

