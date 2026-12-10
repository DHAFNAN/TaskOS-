package com.example.features.categories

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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.RestoreFromTrash
import androidx.compose.material.icons.filled.ViewAgenda
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import com.example.core.theme.CategoryIconBadge
import com.example.core.theme.ConfirmActionDialog
import com.example.core.theme.EmptyStateCard
import com.example.core.theme.TaskOsSectionHeader
import com.example.core.theme.TaskOsSpacing
import com.example.core.theme.TaskOsSurfaceCard
import com.example.core.theme.TaskPriorityBadge
import com.example.core.theme.measurementSummary
import com.example.domain.models.Section

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CategoryDetailScreen(
    viewModel: CategoryDetailViewModel,
    onCreateTaskInCategory: (String) -> Unit,
    onOpenTask: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var confirmArchiveCategory by remember { mutableStateOf(false) }
    var pendingArchiveSection by remember { mutableStateOf<Section?>(null) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .testTag("screen_category_detail"),
        contentAlignment = Alignment.TopCenter,
    ) {
        if (uiState.isLoading) {
            CircularProgressIndicator(
                modifier = Modifier
                    .align(Alignment.Center)
                    .testTag("category_detail_loading"),
            )
        } else if (uiState.category == null) {
            Box(
                modifier = Modifier
                    .widthIn(max = TaskOsSpacing.maxContentWidth)
                    .padding(TaskOsSpacing.md),
            ) {
                EmptyStateCard(
                    icon = Icons.Filled.ViewAgenda,
                    title = "Category not found",
                    message = "This category could not be loaded.",
                )
            }
        } else {
            val category = uiState.category!!
            val sectionsById = uiState.sections.associateBy { it.id }

            LazyColumn(
                modifier = Modifier
                    .widthIn(max = TaskOsSpacing.maxContentWidth)
                    .fillMaxSize(),
                contentPadding = PaddingValues(TaskOsSpacing.md),
                verticalArrangement = Arrangement.spacedBy(TaskOsSpacing.md),
            ) {
                // Category Summary Header
                item {
                    TaskOsSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(TaskOsSpacing.sm),
                        ) {
                            CategoryIconBadge(
                                iconKey = category.icon,
                                colorValue = category.color,
                                containerSize = 48.dp,
                                iconSize = 24.dp,
                            )
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Text(
                                    text = category.name,
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                if (category.description.isNotBlank()) {
                                    Text(
                                        text = category.description,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Text(
                                    text = "Created ${ScheduleDateHelper.formatTimestampDate(category.createdAt)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(TaskOsSpacing.sm))

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(TaskOsSpacing.xs),
                            verticalArrangement = Arrangement.spacedBy(TaskOsSpacing.xs),
                        ) {
                            if (category.archivedAt == null) {
                                Button(
                                    onClick = { onCreateTaskInCategory(category.id) },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("category_detail_add_task_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Add,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(modifier = Modifier.size(6.dp))
                                    Text("Add Task")
                                }
                                OutlinedButton(
                                    onClick = { confirmArchiveCategory = true },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("category_detail_archive_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Archive,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(modifier = Modifier.size(6.dp))
                                    Text("Archive Category")
                                }
                            } else {
                                Button(
                                    onClick = viewModel::restoreCategory,
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("category_detail_restore_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.RestoreFromTrash,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(modifier = Modifier.size(6.dp))
                                    Text("Restore Category")
                                }
                            }
                        }
                    }
                }

                // Optional Sections Header
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        TaskOsSectionHeader(
                            title = "Sections (${uiState.sections.size})",
                            subtitle = "Optional sub-groups within ${category.name}",
                            modifier = Modifier.weight(1f),
                        )
                        OutlinedButton(
                            onClick = viewModel::openCreateSectionDialog,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("category_detail_add_section_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Add,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.size(4.dp))
                            Text("Section")
                        }
                    }
                }

                if (uiState.sections.isEmpty()) {
                    item {
                        TaskOsSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = "No sections configured. Tasks can belong directly to ${category.name} without sections.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                } else {
                    itemsIndexed(uiState.sections, key = { _, section -> section.id }) { index, section ->
                        TaskOsSurfaceCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("section_card_${section.id}"),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = section.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    val sectionTaskCount = uiState.tasks.count { it.sectionId == section.id }
                                    Text(
                                        text = "$sectionTaskCount active ${if (sectionTaskCount == 1) "task" else "tasks"}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                IconButton(
                                    onClick = { viewModel.moveSectionUp(index) },
                                    enabled = index > 0,
                                    modifier = Modifier.testTag("section_up_${section.id}"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.KeyboardArrowUp,
                                        contentDescription = stringResource(R.string.cd_move_up),
                                    )
                                }
                                IconButton(
                                    onClick = { viewModel.moveSectionDown(index) },
                                    enabled = index < uiState.sections.lastIndex,
                                    modifier = Modifier.testTag("section_down_${section.id}"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.KeyboardArrowDown,
                                        contentDescription = stringResource(R.string.cd_move_down),
                                    )
                                }
                                IconButton(
                                    onClick = { viewModel.openRenameSectionDialog(section) },
                                    modifier = Modifier.testTag("section_rename_${section.id}"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Edit,
                                        contentDescription = stringResource(R.string.cd_edit),
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                                IconButton(
                                    onClick = { pendingArchiveSection = section },
                                    modifier = Modifier.testTag("section_archive_${section.id}"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Archive,
                                        contentDescription = stringResource(R.string.cd_archive),
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }
                    }
                }

                // Tasks in Category
                item {
                    TaskOsSectionHeader(
                        title = "Tasks in ${category.name} (${uiState.tasks.size})",
                        subtitle = "Active task templates assigned to this category",
                    )
                }

                if (uiState.tasks.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Filled.Checklist,
                            title = "No tasks in this category",
                            message = "Add a task directly to ${category.name} to track it here.",
                            actionLabel = if (category.archivedAt == null) "Add Task" else null,
                            onAction = if (category.archivedAt == null) {
                                { onCreateTaskInCategory(category.id) }
                            } else {
                                null
                            },
                        )
                    }
                } else {
                    items(uiState.tasks, key = { it.id }) { task ->
                        val sectionName = task.sectionId?.let { sectionsById[it]?.name }
                        TaskOsSurfaceCard(
                            onClick = { onOpenTask(task.id) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("category_task_card_${task.id}"),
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
                                        text = task.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(TaskOsSpacing.xs),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        TaskPriorityBadge(priority = task.priority)
                                        if (sectionName != null) {
                                            Surface(
                                                shape = MaterialTheme.shapes.extraSmall,
                                                color = MaterialTheme.colorScheme.surfaceVariant,
                                            ) {
                                                Text(
                                                    text = sectionName,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                                )
                                            }
                                        }
                                        Text(
                                            text = measurementSummary(task),
                                            style = MaterialTheme.typography.labelSmall,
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

    if (uiState.sectionEditor.isOpen) {
        val editor = uiState.sectionEditor
        AlertDialog(
            onDismissRequest = viewModel::dismissSectionDialog,
            title = {
                Text(
                    text = if (editor.editingSectionId == null) "New Section" else "Rename Section",
                    style = MaterialTheme.typography.titleLarge,
                )
            },
            text = {
                OutlinedTextField(
                    value = editor.name,
                    onValueChange = viewModel::onSectionNameChange,
                    label = { Text("Section Name *") },
                    isError = editor.error != null,
                    supportingText = editor.error?.let { err ->
                        { Text(text = err, modifier = Modifier.testTag("section_name_error")) }
                    },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("section_name_input"),
                )
            },
            confirmButton = {
                Button(
                    onClick = viewModel::saveSection,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("section_save_button"),
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = viewModel::dismissSectionDialog,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("section_cancel_button"),
                ) {
                    Text("Cancel")
                }
            },
        )
    }

    if (confirmArchiveCategory && uiState.category != null) {
        ConfirmActionDialog(
            title = "Archive Category?",
            message = "Archiving \"${uiState.category!!.name}\" preserves all tasks and occurrence history.",
            confirmLabel = "Archive",
            isDestructive = true,
            onConfirm = {
                viewModel.archiveCategory()
                confirmArchiveCategory = false
            },
            onDismiss = { confirmArchiveCategory = false },
            confirmTestTag = "confirm_archive_category_detail_button",
        )
    }

    pendingArchiveSection?.let { section ->
        ConfirmActionDialog(
            title = "Archive Section?",
            message = "Archiving section \"${section.name}\" keeps all tasks inside this category intact.",
            confirmLabel = "Archive",
            isDestructive = true,
            onConfirm = {
                viewModel.archiveSection(section.id)
                pendingArchiveSection = null
            },
            onDismiss = { pendingArchiveSection = null },
            confirmTestTag = "confirm_archive_section_button",
        )
    }
}
