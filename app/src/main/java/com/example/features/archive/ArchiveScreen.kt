package com.example.features.archive

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.RestoreFromTrash
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.common.ScheduleDateHelper
import com.example.core.theme.CategoryIconBadge
import com.example.core.theme.EmptyStateCard
import com.example.core.theme.TaskOsSpacing
import com.example.core.theme.TaskOsSurfaceCard
import com.example.core.theme.TaskPriorityBadge

@Composable
fun ArchiveScreen(
    viewModel: ArchiveViewModel,
    onOpenTask: (String) -> Unit,
    onOpenCategory: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var selectedTab by rememberSaveable { mutableIntStateOf(0) } // 0 = Tasks, 1 = Categories

    Box(
        modifier = modifier
            .fillMaxSize()
            .testTag("screen_archive"),
        contentAlignment = Alignment.TopCenter,
    ) {
        if (uiState.isLoading) {
            CircularProgressIndicator(
                modifier = Modifier
                    .align(Alignment.Center)
                    .testTag("archive_loading"),
            )
        } else {
            Column(
                modifier = Modifier
                    .widthIn(max = TaskOsSpacing.maxContentWidth)
                    .fillMaxSize(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = TaskOsSpacing.md, vertical = TaskOsSpacing.sm),
                    horizontalArrangement = Arrangement.spacedBy(TaskOsSpacing.xs),
                ) {
                    FilterChip(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        label = { Text("Tasks (${uiState.archivedTasks.size})") },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("archive_tab_tasks"),
                    )
                    FilterChip(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        label = { Text("Categories (${uiState.archivedCategories.size})") },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("archive_tab_categories"),
                    )
                }

                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(
                        start = TaskOsSpacing.md,
                        end = TaskOsSpacing.md,
                        top = TaskOsSpacing.xs,
                        bottom = TaskOsSpacing.lg,
                    ),
                    verticalArrangement = Arrangement.spacedBy(TaskOsSpacing.sm),
                ) {
                    if (selectedTab == 0) {
                        if (uiState.archivedTasks.isEmpty()) {
                            item {
                                EmptyStateCard(
                                    icon = Icons.Filled.Archive,
                                    title = "No archived tasks",
                                    message = "Archived tasks remain non-destructive and keep their full occurrence history.",
                                )
                            }
                        } else {
                            items(uiState.archivedTasks, key = { it.id }) { task ->
                                val category = uiState.categoriesById[task.categoryId]
                                TaskOsSurfaceCard(
                                    onClick = { onOpenTask(task.id) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("archive_task_card_${task.id}"),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(TaskOsSpacing.sm),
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
                                                if (category != null) {
                                                    Text(
                                                        text = category.name,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    )
                                                }
                                            }
                                            task.archivedAt?.let { archivedMillis ->
                                                Text(
                                                    text = "Archived ${ScheduleDateHelper.formatTimestampDate(archivedMillis)}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                            }
                                        }
                                        OutlinedButton(
                                            onClick = { viewModel.restoreTask(task.id) },
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .testTag("archive_restore_task_${task.id}"),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.RestoreFromTrash,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp),
                                            )
                                            Spacer(modifier = Modifier.size(4.dp))
                                            Text("Restore")
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        if (uiState.archivedCategories.isEmpty()) {
                            item {
                                EmptyStateCard(
                                    icon = Icons.Filled.Archive,
                                    title = "No archived categories",
                                    message = "Archived categories can be restored here at any time.",
                                )
                            }
                        } else {
                            items(uiState.archivedCategories, key = { it.id }) { category ->
                                TaskOsSurfaceCard(
                                    onClick = { onOpenCategory(category.id) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("archive_category_card_${category.id}"),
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
                                            category.archivedAt?.let { archivedMillis ->
                                                Text(
                                                    text = "Archived ${ScheduleDateHelper.formatTimestampDate(archivedMillis)}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                            }
                                        }
                                        OutlinedButton(
                                            onClick = { viewModel.restoreCategory(category.id) },
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .testTag("archive_restore_category_${category.id}"),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.RestoreFromTrash,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp),
                                            )
                                            Spacer(modifier = Modifier.size(4.dp))
                                            Text("Restore")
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
