package com.example.features.dashboard

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Today
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.common.ScheduleDateHelper
import com.example.core.navigation.TaskOsDestination
import com.example.core.theme.CategoryIconBadge
import com.example.core.theme.EmptyStateCard
import com.example.core.theme.OccurrenceStatusBadge
import com.example.core.theme.TaskOsSectionHeader
import com.example.core.theme.TaskOsSpacing
import com.example.core.theme.TaskOsStatusBadge
import com.example.core.theme.TaskOsSurfaceCard
import com.example.domain.models.MeasurementType
import com.example.domain.models.TaskOccurrence

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DashboardScreen(
    viewModel: DashboardViewModel,
    onNavigate: (TaskOsDestination) -> Unit,
    onCreateTask: () -> Unit,
    onOpenCategory: (String) -> Unit,
    onOpenTask: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    if (uiState.isLoading || uiState.snapshot == null) {
        Box(
            modifier = modifier.fillMaxSize(),
            contentAlignment = Alignment.Center,
        ) {
            CircularProgressIndicator(modifier = Modifier.testTag("dashboard_loading"))
        }
        return
    }

    val snapshot = uiState.snapshot!!
    val overdueIds = snapshot.overdueOccurrences.map { it.id }.toSet()

    Box(
        modifier = modifier
            .fillMaxSize()
            .testTag("screen_dashboard"),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = TaskOsSpacing.maxContentWidth)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = TaskOsSpacing.md, vertical = TaskOsSpacing.md),
            verticalArrangement = Arrangement.spacedBy(TaskOsSpacing.md),
        ) {
            // Hero Header Card
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            brush = Brush.linearGradient(
                                colors = listOf(
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                                    MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.3f),
                                    MaterialTheme.colorScheme.surface,
                                ),
                            ),
                        )
                        .padding(TaskOsSpacing.lg),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(TaskOsSpacing.sm)) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(TaskOsSpacing.xs),
                            verticalArrangement = Arrangement.spacedBy(TaskOsSpacing.xs),
                        ) {
                            TaskOsStatusBadge(
                                label = "Today · ${snapshot.todayDate}",
                                icon = Icons.Filled.Today,
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                            TaskOsStatusBadge(
                                label = "Offline · Local Room DB",
                                icon = Icons.Filled.CloudOff,
                                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                            )
                        }

                        Text(
                            text = "${snapshot.activeTemplateCount} Active Tasks · ${snapshot.activeCategoryCount} Categories",
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "Organize responsibilities into categories, optional sections, and scheduled time windows.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(TaskOsSpacing.xs),
                            verticalArrangement = Arrangement.spacedBy(TaskOsSpacing.xs),
                        ) {
                            Button(
                                onClick = onCreateTask,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("dashboard_create_task_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Add,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.size(6.dp))
                                Text("New Task")
                            }
                            OutlinedButton(
                                onClick = { onNavigate(TaskOsDestination.Categories) },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("dashboard_categories_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Category,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.size(6.dp))
                                Text("Categories")
                            }
                        }
                    }
                }
            }

            // Real Room Metrics Grid
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(TaskOsSpacing.xs),
            ) {
                DashboardMetricTile(
                    label = "Scheduled",
                    value = snapshot.todayOccurrences.size.toString(),
                    icon = Icons.Filled.Today,
                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("metric_today_scheduled"),
                )
                DashboardMetricTile(
                    label = "Completed",
                    value = snapshot.completedTodayOccurrences.size.toString(),
                    icon = Icons.Filled.CheckCircle,
                    containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("metric_today_completed"),
                )
                DashboardMetricTile(
                    label = "Pending",
                    value = snapshot.pendingTodayOccurrences.size.toString(),
                    icon = Icons.Filled.Schedule,
                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("metric_today_pending"),
                )
                DashboardMetricTile(
                    label = "Overdue",
                    value = snapshot.overdueOccurrences.size.toString(),
                    icon = Icons.Filled.Warning,
                    containerColor = if (snapshot.overdueOccurrences.isNotEmpty()) {
                        MaterialTheme.colorScheme.errorContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant
                    },
                    contentColor = if (snapshot.overdueOccurrences.isNotEmpty()) {
                        MaterialTheme.colorScheme.onErrorContainer
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("metric_overdue"),
                )
            }

            // Overdue Occurrences Section
            if (snapshot.overdueOccurrences.isNotEmpty()) {
                TaskOsSectionHeader(
                    title = "Overdue Tasks",
                    subtitle = "Scheduled occurrences past their due date or window",
                )
                snapshot.overdueOccurrences.forEach { occurrence ->
                    DashboardOccurrenceCard(
                        occurrence = occurrence,
                        isOverdue = true,
                        onClick = { onOpenTask(occurrence.taskTemplateId) },
                        modifier = Modifier.testTag("dashboard_overdue_${occurrence.id}"),
                    )
                }
            }

            // Today's Scheduled Occurrences
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TaskOsSectionHeader(
                    title = "Today's Schedule",
                    subtitle = "Occurrences scheduled for ${snapshot.todayDate}",
                    modifier = Modifier.weight(1f),
                )
                TextButton(
                    onClick = { onNavigate(TaskOsDestination.Tasks) },
                    modifier = Modifier.minimumInteractiveComponentSize(),
                ) {
                    Text("All Tasks")
                }
            }

            if (snapshot.todayOccurrences.isEmpty()) {
                EmptyStateCard(
                    icon = Icons.Filled.Today,
                    title = "Nothing scheduled for today",
                    message = "Create a task with today's date to add a scheduled occurrence, or manage templates in Tasks.",
                    actionLabel = "Create Task",
                    onAction = onCreateTask,
                    actionTestTag = "dashboard_empty_create_task",
                )
            } else {
                snapshot.todayOccurrences.forEach { occurrence ->
                    DashboardOccurrenceCard(
                        occurrence = occurrence,
                        isOverdue = occurrence.id in overdueIds,
                        onClick = { onOpenTask(occurrence.taskTemplateId) },
                        modifier = Modifier.testTag("dashboard_occurrence_${occurrence.id}"),
                    )
                }
            }

            // Categories Overview
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TaskOsSectionHeader(
                    title = "Categories",
                    subtitle = "Tap a category to manage its optional sections & tasks",
                    modifier = Modifier.weight(1f),
                )
                TextButton(
                    onClick = { onNavigate(TaskOsDestination.Categories) },
                    modifier = Modifier.minimumInteractiveComponentSize(),
                ) {
                    Text("Manage")
                }
            }

            if (snapshot.activeCategoriesWithTaskCounts.isEmpty()) {
                EmptyStateCard(
                    icon = Icons.Filled.Category,
                    title = "No categories yet",
                    message = "Create your first category to organize tasks by subject or life area.",
                    actionLabel = "Open Categories",
                    onAction = { onNavigate(TaskOsDestination.Categories) },
                    actionTestTag = "dashboard_empty_open_categories",
                )
            } else {
                snapshot.activeCategoriesWithTaskCounts.forEach { (category, count) ->
                    TaskOsSurfaceCard(
                        onClick = { onOpenCategory(category.id) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("dashboard_category_${category.id}"),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(TaskOsSpacing.sm),
                        ) {
                            CategoryIconBadge(
                                iconKey = category.icon,
                                colorValue = category.color,
                            )
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Text(
                                    text = category.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                val subtitle = if (category.description.isNotBlank()) {
                                    "$count active ${if (count == 1) "task" else "tasks"} · ${category.description}"
                                } else {
                                    "$count active ${if (count == 1) "task" else "tasks"}"
                                }
                                Text(
                                    text = subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(TaskOsSpacing.md))
        }
    }
}

@Composable
private fun DashboardMetricTile(
    label: String,
    value: String,
    icon: ImageVector,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        color = containerColor,
        contentColor = contentColor,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun DashboardOccurrenceCard(
    occurrence: TaskOccurrence,
    isOverdue: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    TaskOsSurfaceCard(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = if (occurrence.isCarryOver) {
                        "${occurrence.templateTitleSnapshot} · Carried Over"
                    } else {
                        occurrence.templateTitleSnapshot
                    },
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val timeMeta = buildString {
                    append(occurrence.scheduledDate)
                    if (occurrence.scheduledStartAt != null) {
                        append(" · ")
                        append(
                            ScheduleDateHelper.formatTimeOfDay(
                                occurrence.scheduledStartAt,
                                occurrence.timezoneId,
                            ),
                        )
                    }
                    if (occurrence.measurementTypeSnapshot == MeasurementType.QUANTITY &&
                        occurrence.measurementTargetSnapshot != null
                    ) {
                        val target = if (occurrence.measurementTargetSnapshot % 1.0 == 0.0) {
                            occurrence.measurementTargetSnapshot.toLong().toString()
                        } else {
                            occurrence.measurementTargetSnapshot.toString()
                        }
                        val unit = occurrence.measurementUnitSnapshot.orEmpty()
                        val progress = occurrence.measurementValue
                        if (progress != null && progress > 0.0) {
                            val progressStr = if (progress % 1.0 == 0.0) {
                                progress.toLong().toString()
                            } else {
                                progress.toString()
                            }
                            append(" · $progressStr/$target $unit".trimEnd())
                        } else {
                            append(" · Target $target $unit".trimEnd())
                        }
                    }
                }
                Text(
                    text = timeMeta,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(modifier = Modifier.size(TaskOsSpacing.xs))
            OccurrenceStatusBadge(
                status = occurrence.status,
                isOverdue = isOverdue,
            )
        }
    }
}
