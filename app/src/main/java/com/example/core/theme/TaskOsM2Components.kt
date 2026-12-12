package com.example.core.theme

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Work
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.domain.models.CarryOverDestinationOverride
import com.example.domain.models.CarryOverDestinationPolicy
import com.example.domain.models.CarryOverOverride
import com.example.domain.models.CompletionEventType
import com.example.domain.models.CompletionPolicy
import com.example.domain.models.MeasurementType
import com.example.domain.models.OccurrenceStatus
import com.example.domain.models.RecurrenceType
import com.example.domain.models.TaskPriority
import com.example.domain.models.TaskTemplate

data class CategoryIconOption(
    val key: String,
    val label: String,
    val icon: ImageVector,
)

val categoryIconOptions: List<CategoryIconOption> = listOf(
    CategoryIconOption("folder", "General", Icons.Filled.Folder),
    CategoryIconOption("work", "Work", Icons.Filled.Work),
    CategoryIconOption("fitness", "Fitness", Icons.Filled.FitnessCenter),
    CategoryIconOption("book", "Study", Icons.AutoMirrored.Filled.MenuBook),
    CategoryIconOption("home", "Home", Icons.Filled.Home),
    CategoryIconOption("heart", "Health", Icons.Filled.Favorite),
    CategoryIconOption("code", "Coding", Icons.Filled.Code),
    CategoryIconOption("star", "Goals", Icons.Filled.Star),
)

fun categoryIconForKey(key: String): ImageVector =
    categoryIconOptions.firstOrNull { it.key == key }?.icon ?: Icons.Filled.Folder

@Composable
fun CategoryIconBadge(
    iconKey: String,
    colorValue: Long,
    modifier: Modifier = Modifier,
    containerSize: Dp = 40.dp,
    iconSize: Dp = 20.dp,
) {
    val accent = Color(colorValue)
    Surface(
        modifier = modifier.size(containerSize),
        shape = MaterialTheme.shapes.small,
        color = accent.copy(alpha = 0.16f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.4f)),
    ) {
        Column(
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(
                imageVector = categoryIconForKey(iconKey),
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(iconSize),
            )
        }
    }
}

@Composable
fun CategoryChip(
    name: String,
    iconKey: String,
    colorValue: Long,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
) {
    val accent = Color(colorValue)
    val content: @Composable () -> Unit = {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                imageVector = categoryIconForKey(iconKey),
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(14.dp),
            )
            Text(
                text = name,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
    if (onClick != null) {
        Surface(
            onClick = onClick,
            modifier = modifier.minimumInteractiveComponentSize(),
            shape = MaterialTheme.shapes.small,
            color = accent.copy(alpha = 0.12f),
            border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
            content = content,
        )
    } else {
        Surface(
            modifier = modifier,
            shape = MaterialTheme.shapes.small,
            color = accent.copy(alpha = 0.12f),
            border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
            content = content,
        )
    }
}

@Composable
fun TaskPriorityBadge(
    priority: TaskPriority,
    modifier: Modifier = Modifier,
) {
    val (container, content) = when (priority) {
        TaskPriority.LOW -> MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
        TaskPriority.MEDIUM -> MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
        TaskPriority.HIGH -> MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.onTertiaryContainer
        TaskPriority.CRITICAL -> MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer
    }
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.extraSmall,
        color = container,
        contentColor = content,
    ) {
        Text(
            text = priorityLabel(priority),
            style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
        )
    }
}

@Composable
fun OccurrenceStatusBadge(
    status: OccurrenceStatus,
    isOverdue: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val label = if (isOverdue) {
        "Overdue"
    } else {
        when (status) {
            OccurrenceStatus.PENDING -> "Pending"
            OccurrenceStatus.IN_PROGRESS -> "In Progress"
            OccurrenceStatus.COMPLETED -> "Completed"
            OccurrenceStatus.PARTIAL -> "Partial"
            OccurrenceStatus.MISSED -> "Missed"
            OccurrenceStatus.CARRIED_OVER -> "Carried Over"
            OccurrenceStatus.SKIPPED -> "Skipped"
            OccurrenceStatus.CANCELLED -> "Cancelled"
        }
    }
    val (container, content) = when {
        isOverdue || status == OccurrenceStatus.MISSED ->
            MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer
        status == OccurrenceStatus.CANCELLED || status == OccurrenceStatus.SKIPPED ->
            MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
        status == OccurrenceStatus.COMPLETED ->
            MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
        status == OccurrenceStatus.PARTIAL || status == OccurrenceStatus.CARRIED_OVER ->
            MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.onTertiaryContainer
        else ->
            MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
    }
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.extraSmall,
        color = container,
        contentColor = content,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
        )
    }
}

@Composable
fun EmptyStateCard(
    icon: ImageVector,
    title: String,
    message: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    actionTestTag: String? = null,
) {
    TaskOsSurfaceCard(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = TaskOsSpacing.md),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(TaskOsSpacing.xs),
        ) {
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier
                        .padding(TaskOsSpacing.sm)
                        .size(28.dp),
                )
            }
            Spacer(modifier = Modifier.height(TaskOsSpacing.xxs))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            if (actionLabel != null && onAction != null) {
                Spacer(modifier = Modifier.height(TaskOsSpacing.xs))
                Button(
                    onClick = onAction,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .let { if (actionTestTag != null) it.testTag(actionTestTag) else it },
                ) {
                    Text(actionLabel)
                }
            }
        }
    }
}

@Composable
fun ConfirmActionDialog(
    title: String,
    message: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    confirmTestTag: String = "dialog_confirm_button",
    dismissTestTag: String = "dialog_dismiss_button",
    isDestructive: Boolean = false,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = title, style = MaterialTheme.typography.titleLarge) },
        text = {
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = if (isDestructive) {
                    ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError,
                    )
                } else {
                    ButtonDefaults.buttonColors()
                },
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag(confirmTestTag),
            ) {
                Text(confirmLabel)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag(dismissTestTag),
            ) {
                Text("Cancel")
            }
        },
    )
}

fun priorityLabel(priority: TaskPriority): String = when (priority) {
    TaskPriority.LOW -> "Low"
    TaskPriority.MEDIUM -> "Medium"
    TaskPriority.HIGH -> "High"
    TaskPriority.CRITICAL -> "Critical"
}

fun recurrenceLabel(type: RecurrenceType): String = when (type) {
    RecurrenceType.NONE -> "One-time"
    RecurrenceType.DAILY -> "Daily"
    RecurrenceType.WEEKLY -> "Weekly"
    RecurrenceType.MONTHLY -> "Monthly"
    RecurrenceType.YEARLY -> "Yearly"
}

fun completionPolicyLabel(policy: CompletionPolicy): String = when (policy) {
    CompletionPolicy.STRICT -> "Strict"
    CompletionPolicy.PROPORTIONAL -> "Proportional"
}

fun carryOverLabel(override: CarryOverOverride): String = when (override) {
    CarryOverOverride.INHERIT_GLOBAL -> "Inherit global"
    CarryOverOverride.ENABLED -> "Enabled"
    CarryOverOverride.DISABLED -> "Disabled"
}

fun carryOverDestinationPolicyLabel(policy: CarryOverDestinationPolicy): String = when (policy) {
    CarryOverDestinationPolicy.NEXT_DAY -> "Next Day"
    CarryOverDestinationPolicy.NEXT_AVAILABLE_DAY -> "Next Available Scheduled Day"
}

fun carryOverDestinationOverrideLabel(
    override: CarryOverDestinationOverride,
    globalPolicy: CarryOverDestinationPolicy? = null,
): String = when (override) {
    CarryOverDestinationOverride.INHERIT_GLOBAL -> {
        if (globalPolicy != null) {
            "Inherit global (${carryOverDestinationPolicyLabel(globalPolicy)})"
        } else {
            "Inherit global"
        }
    }
    CarryOverDestinationOverride.NEXT_DAY -> "Next Day"
    CarryOverDestinationOverride.NEXT_AVAILABLE_DAY -> "Next Available Scheduled Day"
}

fun completionEventLabel(eventType: CompletionEventType): String = when (eventType) {
    CompletionEventType.COMPLETED -> "Completed"
    CompletionEventType.UNDONE -> "Undone"
}

fun measurementSummary(template: TaskTemplate): String {
    return if (template.measurementType == MeasurementType.YES_NO) {
        "Yes / No"
    } else {
        val target = template.measurementTarget?.let {
            if (it % 1.0 == 0.0) it.toLong().toString() else it.toString()
        } ?: "—"
        val unit = template.measurementUnit.orEmpty()
        "$target $unit (${completionPolicyLabel(template.completionPolicy)})".trim()
    }
}
