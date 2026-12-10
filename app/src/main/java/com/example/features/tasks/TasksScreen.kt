package com.example.features.tasks

import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.RestoreFromTrash
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.core.common.ScheduleDateHelper
import com.example.core.theme.CategoryChip
import com.example.core.theme.ConfirmActionDialog
import com.example.core.theme.EmptyStateCard
import com.example.core.theme.TaskOsSpacing
import com.example.core.theme.TaskOsSurfaceCard
import com.example.core.theme.TaskPriorityBadge
import com.example.core.theme.measurementSummary
import com.example.core.theme.priorityLabel
import com.example.core.theme.recurrenceLabel
import com.example.domain.models.RecurrenceType
import com.example.domain.models.TaskPriority
import com.example.domain.models.TaskTemplate
import com.example.domain.usecases.TaskArchiveFilter
import com.example.domain.usecases.TaskSortOption

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TasksScreen(
    viewModel: TasksViewModel,
    onCreateTask: () -> Unit,
    onOpenTask: (String) -> Unit,
    onEditTask: (String) -> Unit,
    onOpenCategories: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var pendingArchiveTask by remember { mutableStateOf<TaskTemplate?>(null) }
    var sortMenuExpanded by remember { mutableStateOf(false) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .testTag("screen_tasks"),
        contentAlignment = Alignment.TopCenter,
    ) {
        if (uiState.isLoading) {
            CircularProgressIndicator(
                modifier = Modifier
                    .align(Alignment.Center)
                    .testTag("tasks_loading"),
            )
        } else {
            Column(
                modifier = Modifier
                    .widthIn(max = TaskOsSpacing.maxContentWidth)
                    .fillMaxSize(),
            ) {
                // Search & Filters Header
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = TaskOsSpacing.md, vertical = TaskOsSpacing.sm),
                    verticalArrangement = Arrangement.spacedBy(TaskOsSpacing.xs),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(TaskOsSpacing.xs),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        OutlinedTextField(
                            value = uiState.searchQuery,
                            onValueChange = viewModel::onSearchQueryChange,
                            placeholder = { Text("Search tasks...") },
                            leadingIcon = {
                                Icon(Icons.Filled.Search, contentDescription = null)
                            },
                            trailingIcon = {
                                if (uiState.searchQuery.isNotEmpty()) {
                                    IconButton(
                                        onClick = { viewModel.onSearchQueryChange("") },
                                        modifier = Modifier.testTag("tasks_search_clear"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Clear,
                                            contentDescription = stringResource(R.string.cd_clear_search),
                                        )
                                    }
                                }
                            },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("tasks_search_input"),
                        )

                        Box {
                            OutlinedButton(
                                onClick = { sortMenuExpanded = true },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("tasks_sort_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Sort,
                                    contentDescription = "Sort tasks",
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                            DropdownMenu(
                                expanded = sortMenuExpanded,
                                onDismissRequest = { sortMenuExpanded = false },
                            ) {
                                TaskSortOption.entries.forEach { option ->
                                    val label = when (option) {
                                        TaskSortOption.CREATED_DESC -> "Newest created"
                                        TaskSortOption.UPDATED_DESC -> "Recently updated"
                                        TaskSortOption.PRIORITY_DESC -> "Highest priority"
                                        TaskSortOption.TITLE_ASC -> "Title (A–Z)"
                                    }
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = if (uiState.sortOption == option) "✓ $label" else label,
                                            )
                                        },
                                        onClick = {
                                            viewModel.onSortOptionChange(option)
                                            sortMenuExpanded = false
                                        },
                                        modifier = Modifier.testTag("tasks_sort_${option.name.lowercase()}"),
                                    )
                                }
                            }
                        }
                    }

                    // Archive Status Filter Row
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(TaskOsSpacing.xs),
                    ) {
                        TaskArchiveFilter.entries.forEach { filter ->
                            val label = when (filter) {
                                TaskArchiveFilter.ACTIVE -> "Active"
                                TaskArchiveFilter.ARCHIVED -> "Archived"
                                TaskArchiveFilter.ALL -> "All"
                            }
                            FilterChip(
                                selected = uiState.archiveFilter == filter,
                                onClick = { viewModel.onArchiveFilterChange(filter) },
                                label = { Text(label) },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("tasks_filter_${filter.name.lowercase()}"),
                            )
                        }
                    }

                    // Category Filter Chips
                    if (uiState.categories.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(TaskOsSpacing.xs),
                        ) {
                            FilterChip(
                                selected = uiState.selectedCategoryId == null,
                                onClick = { viewModel.onCategoryFilterChange(null) },
                                label = { Text("All Categories") },
                                modifier = Modifier.minimumInteractiveComponentSize(),
                            )
                            uiState.categories.forEach { category ->
                                FilterChip(
                                    selected = uiState.selectedCategoryId == category.id,
                                    onClick = {
                                        val next = if (uiState.selectedCategoryId == category.id) null else category.id
                                        viewModel.onCategoryFilterChange(next)
                                    },
                                    label = { Text(category.name) },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("tasks_filter_cat_${category.id}"),
                                )
                            }
                        }
                    }

                    // Priority Filter Chips
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(TaskOsSpacing.xs),
                    ) {
                        FilterChip(
                            selected = uiState.selectedPriority == null,
                            onClick = { viewModel.onPriorityFilterChange(null) },
                            label = { Text("Any Priority") },
                            modifier = Modifier.minimumInteractiveComponentSize(),
                        )
                        TaskPriority.entries.forEach { priority ->
                            FilterChip(
                                selected = uiState.selectedPriority == priority,
                                onClick = {
                                    val next = if (uiState.selectedPriority == priority) null else priority
                                    viewModel.onPriorityFilterChange(next)
                                },
                                label = { Text(priorityLabel(priority)) },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("tasks_filter_priority_${priority.name.lowercase()}"),
                            )
                        }
                    }
                }

                // Task List
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(
                        start = TaskOsSpacing.md,
                        end = TaskOsSpacing.md,
                        top = TaskOsSpacing.xs,
                        bottom = 88.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(TaskOsSpacing.sm),
                ) {
                    if (uiState.tasks.isEmpty()) {
                        item {
                            val noCategories = uiState.categories.isEmpty()
                            EmptyStateCard(
                                icon = Icons.Filled.Checklist,
                                title = when {
                                    uiState.searchQuery.isNotBlank() -> "No matching tasks"
                                    noCategories -> "Create a category first"
                                    uiState.archiveFilter == TaskArchiveFilter.ARCHIVED -> "No archived tasks"
                                    else -> "No tasks yet"
                                },
                                message = when {
                                    uiState.searchQuery.isNotBlank() -> "Try adjusting your search or filter selections."
                                    noCategories -> "Tasks belong to categories. Set up a category to begin creating tasks."
                                    uiState.archiveFilter == TaskArchiveFilter.ARCHIVED -> "Archived tasks appear here and preserve all historical occurrences."
                                    else -> "Tap New Task to create your first task template with schedule and measurement settings."
                                },
                                actionLabel = if (noCategories) "Manage Categories" else "Create Task",
                                onAction = if (noCategories) onOpenCategories else onCreateTask,
                                actionTestTag = "tasks_empty_action_button",
                            )
                        }
                    } else {
                        items(uiState.tasks, key = { it.id }) { task ->
                            val category = uiState.categoriesById[task.categoryId]
                            TaskTemplateCard(
                                task = task,
                                categoryName = category?.name,
                                categoryIcon = category?.icon ?: "folder",
                                categoryColor = category?.color ?: 0xFF2B4CE0L,
                                onOpen = { onOpenTask(task.id) },
                                onEdit = { onEditTask(task.id) },
                                onArchiveRequest = { pendingArchiveTask = task },
                                onRestore = { viewModel.restoreTask(task.id) },
                                onChangePriority = { viewModel.updatePriority(task.id, it) },
                            )
                        }
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = onCreateTask,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(TaskOsSpacing.md)
                .testTag("tasks_create_fab"),
        ) {
            Icon(
                imageVector = Icons.Filled.Add,
                contentDescription = stringResource(R.string.cd_create_task),
            )
        }
    }

    pendingArchiveTask?.let { task ->
        ConfirmActionDialog(
            title = "Archive Task?",
            message = "Archiving \"${task.title}\" hides it from active lists while preserving all historical occurrences and completion records.",
            confirmLabel = "Archive",
            isDestructive = true,
            onConfirm = {
                viewModel.archiveTask(task.id)
                pendingArchiveTask = null
            },
            onDismiss = { pendingArchiveTask = null },
            confirmTestTag = "confirm_archive_task_button",
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TaskTemplateCard(
    task: TaskTemplate,
    categoryName: String?,
    categoryIcon: String,
    categoryColor: Long,
    onOpen: () -> Unit,
    onEdit: () -> Unit,
    onArchiveRequest: () -> Unit,
    onRestore: () -> Unit,
    onChangePriority: (TaskPriority) -> Unit,
) {
    var priorityMenuExpanded by remember { mutableStateOf(false) }

    TaskOsSurfaceCard(
        onClick = onOpen,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("task_card_${task.id}"),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(TaskOsSpacing.xs),
                ) {
                    Text(
                        text = task.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (task.archivedAt != null) {
                        Surface(
                            shape = MaterialTheme.shapes.extraSmall,
                            color = MaterialTheme.colorScheme.surfaceVariant,
                        ) {
                            Text(
                                text = "Archived",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
                    }
                }
                if (task.description.isNotBlank()) {
                    Text(
                        text = task.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onEdit,
                    modifier = Modifier.testTag("task_edit_${task.id}"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Edit,
                        contentDescription = stringResource(R.string.cd_edit),
                        modifier = Modifier.size(18.dp),
                    )
                }
                if (task.archivedAt == null) {
                    IconButton(
                        onClick = onArchiveRequest,
                        modifier = Modifier.testTag("task_archive_${task.id}"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Archive,
                            contentDescription = stringResource(R.string.cd_archive),
                            modifier = Modifier.size(18.dp),
                        )
                    }
                } else {
                    IconButton(
                        onClick = onRestore,
                        modifier = Modifier.testTag("task_restore_${task.id}"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.RestoreFromTrash,
                            contentDescription = stringResource(R.string.cd_restore),
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(TaskOsSpacing.xs))

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(TaskOsSpacing.xs),
            verticalArrangement = Arrangement.spacedBy(TaskOsSpacing.xs),
        ) {
            if (categoryName != null) {
                CategoryChip(
                    name = categoryName,
                    iconKey = categoryIcon,
                    colorValue = categoryColor,
                )
            }

            Box {
                Surface(
                    onClick = { priorityMenuExpanded = true },
                    shape = MaterialTheme.shapes.extraSmall,
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.testTag("task_priority_${task.id}"),
                ) {
                    TaskPriorityBadge(priority = task.priority)
                }
                DropdownMenu(
                    expanded = priorityMenuExpanded,
                    onDismissRequest = { priorityMenuExpanded = false },
                ) {
                    TaskPriority.entries.forEach { option ->
                        DropdownMenuItem(
                            text = { Text(priorityLabel(option)) },
                            onClick = {
                                onChangePriority(option)
                                priorityMenuExpanded = false
                            },
                        )
                    }
                }
            }

            Surface(
                shape = MaterialTheme.shapes.extraSmall,
                color = MaterialTheme.colorScheme.surfaceVariant,
            ) {
                Text(
                    text = measurementSummary(task),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                )
            }

            if (!task.scheduledStartTime.isNullOrBlank() || !task.scheduledEndTime.isNullOrBlank()) {
                val windowText = buildString {
                    append(task.scheduledStartTime ?: "—")
                    append("–")
                    append(task.scheduledEndTime ?: "—")
                    if (ScheduleDateHelper.isOvernightWindow(task.scheduledStartTime, task.scheduledEndTime)) {
                        append(" (+1d)")
                    }
                }
                Surface(
                    shape = MaterialTheme.shapes.extraSmall,
                    color = MaterialTheme.colorScheme.surfaceVariant,
                ) {
                    Text(
                        text = windowText,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                }
            }

            if (task.recurrenceType != RecurrenceType.NONE) {
                Surface(
                    shape = MaterialTheme.shapes.extraSmall,
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                ) {
                    Text(
                        text = recurrenceLabel(task.recurrenceType),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                }
            }
        }
    }
}
