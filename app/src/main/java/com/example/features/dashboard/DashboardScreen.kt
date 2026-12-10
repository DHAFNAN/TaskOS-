package com.example.features.dashboard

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
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.navigation.TaskOsDestination
import com.example.core.theme.TaskOsSectionHeader
import com.example.core.theme.TaskOsSpacing
import com.example.core.theme.TaskOsStatusBadge
import com.example.core.theme.TaskOsSurfaceCard
import com.example.core.theme.ThemeMode

private data class ModuleShortcut(
    val destination: TaskOsDestination,
    val title: String,
    val milestone: String,
    val description: String,
    val testTag: String,
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DashboardScreen(
    themeMode: ThemeMode,
    onThemeModeChange: (ThemeMode) -> Unit,
    onNavigate: (TaskOsDestination) -> Unit,
    modifier: Modifier = Modifier,
) {
    val modules = listOf(
        ModuleShortcut(
            destination = TaskOsDestination.Tasks,
            title = "Tasks & Recurrence",
            milestone = "M2 · M3",
            description = "Templates, occurrences, measurements & carry-over",
            testTag = "module_card_tasks",
        ),
        ModuleShortcut(
            destination = TaskOsDestination.Categories,
            title = "Categories & Sections",
            milestone = "M2",
            description = "Subject grouping and custom scoring overrides",
            testTag = "module_card_categories",
        ),
        ModuleShortcut(
            destination = TaskOsDestination.Calendar,
            title = "Schedule & Windows",
            milestone = "M3 · M6",
            description = "Time windows, overnight schedules & reminders",
            testTag = "module_card_calendar",
        ),
        ModuleShortcut(
            destination = TaskOsDestination.Streaks,
            title = "Streak Engine",
            milestone = "M5",
            description = "Occurrence-based task, category & global streaks",
            testTag = "module_card_streaks",
        ),
        ModuleShortcut(
            destination = TaskOsDestination.Rankings,
            title = "Ranks & Points Ledger",
            milestone = "M5",
            description = "Immutable point ledger, ranks & achievements",
            testTag = "module_card_rankings",
        ),
        ModuleShortcut(
            destination = TaskOsDestination.Analytics,
            title = "Productivity Insights",
            milestone = "M6",
            description = "Daily, weekly, monthly & yearly performance",
            testTag = "module_card_analytics",
        ),
        ModuleShortcut(
            destination = TaskOsDestination.Backup,
            title = "Backup & Restore",
            milestone = "M7",
            description = "Local SAF & optional Google Drive snapshots",
            testTag = "module_card_backup",
        ),
    )

    Box(
        modifier = modifier.fillMaxSize(),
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
            // Hero Banner
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surface,
                border = androidx.compose.foundation.BorderStroke(
                    width = 1.dp,
                    color = MaterialTheme.colorScheme.outlineVariant,
                ),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            brush = Brush.linearGradient(
                                colors = listOf(
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                                    MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.35f),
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
                                label = stringResource(R.string.m0_foundation_badge),
                                icon = Icons.Filled.Verified,
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                            TaskOsStatusBadge(
                                label = stringResource(R.string.m0_offline_badge),
                                icon = Icons.Filled.CloudOff,
                                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                            )
                        }

                        Text(
                            text = stringResource(R.string.m0_dashboard_headline),
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = stringResource(R.string.m0_dashboard_subtitle),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )

                        Spacer(modifier = Modifier.height(TaskOsSpacing.xxs))

                        // Quick Theme Preview Switcher
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(TaskOsSpacing.xs),
                            verticalArrangement = Arrangement.spacedBy(TaskOsSpacing.xs),
                        ) {
                            ThemeMode.entries.forEach { mode ->
                                val selected = themeMode == mode
                                val label = when (mode) {
                                    ThemeMode.SYSTEM -> "System Theme"
                                    ThemeMode.LIGHT -> "Light"
                                    ThemeMode.DARK -> "Dark"
                                }
                                FilterChip(
                                    selected = selected,
                                    onClick = { onThemeModeChange(mode) },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("theme_chip_${mode.name.lowercase()}"),
                                    label = { Text(label) },
                                    leadingIcon = {
                                        val icon = when (mode) {
                                            ThemeMode.LIGHT -> Icons.Filled.LightMode
                                            ThemeMode.DARK -> Icons.Filled.DarkMode
                                            ThemeMode.SYSTEM -> Icons.Filled.Verified
                                        }
                                        Icon(
                                            imageVector = icon,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp),
                                        )
                                    },
                                )
                            }
                        }
                    }
                }
            }

            TaskOsSectionHeader(
                title = stringResource(R.string.m0_quick_routes_title),
                subtitle = stringResource(R.string.m0_placeholder_note),
            )

            modules.forEach { module ->
                TaskOsSurfaceCard(
                    onClick = { onNavigate(module.destination) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag(module.testTag),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(TaskOsSpacing.sm),
                    ) {
                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        ) {
                            Icon(
                                imageVector = module.destination.selectedIcon,
                                contentDescription = null,
                                modifier = Modifier
                                    .padding(10.dp)
                                    .size(22.dp),
                            )
                        }

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(TaskOsSpacing.xs),
                            ) {
                                Text(
                                    text = module.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Surface(
                                    shape = MaterialTheme.shapes.extraSmall,
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                ) {
                                    Text(
                                        text = module.milestone,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                    )
                                }
                            }
                            Text(
                                text = module.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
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

            Spacer(modifier = Modifier.height(TaskOsSpacing.sm))
        }
    }
}
