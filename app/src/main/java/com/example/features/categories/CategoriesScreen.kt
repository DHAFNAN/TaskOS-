package com.example.features.categories

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.RestoreFromTrash
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.core.theme.CategoryIconBadge
import com.example.core.theme.CategoryPalette
import com.example.core.theme.ConfirmActionDialog
import com.example.core.theme.EmptyStateCard
import com.example.core.theme.TaskOsSectionHeader
import com.example.core.theme.TaskOsSpacing
import com.example.core.theme.TaskOsSurfaceCard
import com.example.core.theme.categoryIconOptions
import com.example.domain.models.Category

@Composable
fun CategoriesScreen(
    viewModel: CategoriesViewModel,
    onOpenCategory: (String) -> Unit,
    onOpenArchive: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var pendingArchiveCategory by remember { mutableStateOf<Category?>(null) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .testTag("screen_categories"),
        contentAlignment = Alignment.TopCenter,
    ) {
        if (uiState.isLoading) {
            CircularProgressIndicator(
                modifier = Modifier
                    .align(Alignment.Center)
                    .testTag("categories_loading"),
            )
        } else {
            LazyColumn(
                modifier = Modifier
                    .widthIn(max = TaskOsSpacing.maxContentWidth)
                    .fillMaxSize(),
                contentPadding = PaddingValues(
                    start = TaskOsSpacing.md,
                    end = TaskOsSpacing.md,
                    top = TaskOsSpacing.md,
                    bottom = 88.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(TaskOsSpacing.sm),
            ) {
                item {
                    TaskOsSectionHeader(
                        title = "Active Categories (${uiState.activeCategories.size})",
                        subtitle = "Group tasks by subject or focus area. Sections are optional inside each category.",
                    )
                }

                if (uiState.activeCategories.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Filled.Category,
                            title = "No categories yet",
                            message = "Create a category with a color and icon to start organizing your tasks.",
                            actionLabel = "Create Category",
                            onAction = viewModel::openCreateDialog,
                            actionTestTag = "categories_empty_create_button",
                        )
                    }
                } else {
                    items(uiState.activeCategories, key = { it.category.id }) { item ->
                        val category = item.category
                        TaskOsSurfaceCard(
                            onClick = { onOpenCategory(category.id) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("category_card_${category.id}"),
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
                                    val desc = if (category.description.isNotBlank()) {
                                        category.description
                                    } else {
                                        "${item.activeTaskCount} active ${if (item.activeTaskCount == 1) "task" else "tasks"}"
                                    }
                                    Text(
                                        text = desc,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    if (category.description.isNotBlank()) {
                                        Text(
                                            text = "${item.activeTaskCount} active ${if (item.activeTaskCount == 1) "task" else "tasks"}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary,
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = { viewModel.openEditDialog(category) },
                                    modifier = Modifier.testTag("category_edit_${category.id}"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Edit,
                                        contentDescription = stringResource(R.string.cd_edit),
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                                IconButton(
                                    onClick = { pendingArchiveCategory = category },
                                    modifier = Modifier.testTag("category_archive_${category.id}"),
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

                if (uiState.archivedCategories.isNotEmpty()) {
                    item {
                        Spacer(modifier = Modifier.height(TaskOsSpacing.sm))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            TaskOsSectionHeader(
                                title = "Archived (${uiState.archivedCategories.size})",
                                subtitle = "Historical tasks under archived categories remain intact",
                                modifier = Modifier.weight(1f),
                            )
                            TextButton(
                                onClick = onOpenArchive,
                                modifier = Modifier.minimumInteractiveComponentSize(),
                            ) {
                                Text("View Archive")
                            }
                        }
                    }

                    items(uiState.archivedCategories, key = { "arch_${it.category.id}" }) { item ->
                        val category = item.category
                        TaskOsSurfaceCard(
                            onClick = { onOpenCategory(category.id) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("category_archived_card_${category.id}"),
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
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = category.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Text(
                                        text = "Archived",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                TextButton(
                                    onClick = { viewModel.restoreCategory(category.id) },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("category_restore_${category.id}"),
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

        FloatingActionButton(
            onClick = viewModel::openCreateDialog,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(TaskOsSpacing.md)
                .testTag("categories_create_fab"),
        ) {
            Icon(
                imageVector = Icons.Filled.Add,
                contentDescription = stringResource(R.string.cd_create_category),
            )
        }
    }

    if (uiState.editor.isOpen) {
        CategoryEditorDialog(
            state = uiState.editor,
            onNameChange = viewModel::onNameChange,
            onDescriptionChange = viewModel::onDescriptionChange,
            onColorSelected = viewModel::onColorSelected,
            onIconSelected = viewModel::onIconSelected,
            onSave = viewModel::saveCategory,
            onDismiss = viewModel::dismissDialog,
        )
    }

    pendingArchiveCategory?.let { category ->
        ConfirmActionDialog(
            title = "Archive Category?",
            message = "Archiving \"${category.name}\" keeps all existing tasks and completion history safe. You can restore it anytime from Archive.",
            confirmLabel = "Archive",
            isDestructive = true,
            onConfirm = {
                viewModel.archiveCategory(category.id)
                pendingArchiveCategory = null
            },
            onDismiss = { pendingArchiveCategory = null },
            confirmTestTag = "confirm_archive_category_button",
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CategoryEditorDialog(
    state: CategoryEditorState,
    onNameChange: (String) -> Unit,
    onDescriptionChange: (String) -> Unit,
    onColorSelected: (Long) -> Unit,
    onIconSelected: (String) -> Unit,
    onSave: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (state.editingCategoryId == null) "New Category" else "Edit Category",
                style = MaterialTheme.typography.titleLarge,
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(TaskOsSpacing.sm),
            ) {
                OutlinedTextField(
                    value = state.name,
                    onValueChange = onNameChange,
                    label = { Text("Category Name *") },
                    isError = state.nameError != null,
                    supportingText = state.nameError?.let { error ->
                        { Text(text = error, modifier = Modifier.testTag("category_name_error")) }
                    },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("category_name_input"),
                )

                OutlinedTextField(
                    value = state.description,
                    onValueChange = onDescriptionChange,
                    label = { Text("Description (optional)") },
                    maxLines = 3,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("category_description_input"),
                )

                Text(
                    text = "Color",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(TaskOsSpacing.xs),
                    verticalArrangement = Arrangement.spacedBy(TaskOsSpacing.xs),
                ) {
                    CategoryPalette.swatches.forEachIndexed { index, (label, colorValue) ->
                        val selected = state.color == colorValue
                        Surface(
                            onClick = { onColorSelected(colorValue) },
                            shape = CircleShape,
                            color = Color(colorValue),
                            border = if (selected) {
                                BorderStroke(3.dp, MaterialTheme.colorScheme.onSurface)
                            } else {
                                null
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("category_color_$index"),
                        ) {
                            if (selected) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Filled.Check,
                                        contentDescription = "$label selected",
                                        tint = Color.White,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            }
                        }
                    }
                }

                Text(
                    text = "Icon",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(TaskOsSpacing.xs),
                    verticalArrangement = Arrangement.spacedBy(TaskOsSpacing.xs),
                ) {
                    categoryIconOptions.forEach { option ->
                        val selected = state.icon == option.key
                        Surface(
                            onClick = { onIconSelected(option.key) },
                            shape = MaterialTheme.shapes.small,
                            color = if (selected) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant
                            },
                            border = if (selected) {
                                BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
                            } else {
                                null
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("category_icon_${option.key}"),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = option.icon,
                                    contentDescription = option.label,
                                    tint = if (selected) {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onSave,
                enabled = !state.isSaving,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("category_save_button"),
            ) {
                Text(if (state.isSaving) "Saving..." else "Save")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("category_cancel_button"),
            ) {
                Text("Cancel")
            }
        },
    )
}
