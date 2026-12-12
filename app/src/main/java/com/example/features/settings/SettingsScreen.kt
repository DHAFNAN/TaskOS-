package com.example.features.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Autorenew
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.navigation.TaskOsDestination
import com.example.core.theme.TaskOsSectionHeader
import com.example.core.theme.TaskOsSpacing
import com.example.core.theme.TaskOsSurfaceCard
import com.example.core.theme.ThemeMode
import com.example.core.theme.carryOverDestinationPolicyLabel
import com.example.domain.models.CarryOverDestinationPolicy

@Composable
fun SettingsScreen(
    themeMode: ThemeMode,
    onThemeModeChange: (ThemeMode) -> Unit,
    onNavigate: (TaskOsDestination) -> Unit,
    settingsViewModel: SettingsViewModel,
    modifier: Modifier = Modifier,
) {
    val settingsState by settingsViewModel.uiState.collectAsStateWithLifecycle()

    Box(
        modifier = modifier
            .fillMaxSize()
            .testTag("screen_settings"),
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
            TaskOsSectionHeader(
                title = "Appearance",
                subtitle = "Verified Light & Dark Material 3 themes",
            )

            TaskOsSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(TaskOsSpacing.sm),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Palette,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = "Theme Mode",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }

                Column(
                    modifier = Modifier.padding(top = TaskOsSpacing.sm),
                    verticalArrangement = Arrangement.spacedBy(TaskOsSpacing.xxs),
                ) {
                    ThemeMode.entries.forEach { mode ->
                        val label = when (mode) {
                            ThemeMode.SYSTEM -> "Follow system setting"
                            ThemeMode.LIGHT -> "Light theme"
                            ThemeMode.DARK -> "Dark theme"
                        }
                        Surface(
                            onClick = { onThemeModeChange(mode) },
                            shape = MaterialTheme.shapes.small,
                            color = if (themeMode == mode) {
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                            } else {
                                MaterialTheme.colorScheme.surface
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .testTag("settings_theme_${mode.name.lowercase()}"),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = TaskOsSpacing.sm, vertical = TaskOsSpacing.xs),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                RadioButton(
                                    selected = themeMode == mode,
                                    onClick = null,
                                )
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(start = TaskOsSpacing.xs),
                                )
                            }
                        }
                    }
                }
            }

            TaskOsSectionHeader(
                title = "Task Carry-Over",
                subtitle = "Default behavior when tasks inherit global carry-over settings",
            )

            TaskOsSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(TaskOsSpacing.sm),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Autorenew,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                        )
                        Column {
                            Text(
                                text = "Enable Global Carry-Over",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "Carry unfinished occurrences forward automatically",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Switch(
                        checked = settingsState.globalCarryOverEnabled,
                        onCheckedChange = settingsViewModel::setGlobalCarryOverEnabled,
                        modifier = Modifier.testTag("settings_carry_over_switch"),
                    )
                }

                Spacer(modifier = Modifier.height(TaskOsSpacing.sm))

                Text(
                    text = "Default Destination Policy",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(modifier = Modifier.height(TaskOsSpacing.xxs))

                Column(
                    verticalArrangement = Arrangement.spacedBy(TaskOsSpacing.xxs),
                ) {
                    CarryOverDestinationPolicy.entries.forEach { policy ->
                        val description = when (policy) {
                            CarryOverDestinationPolicy.NEXT_DAY ->
                                "Moves unfinished tasks to the next calendar day"
                            CarryOverDestinationPolicy.NEXT_AVAILABLE_DAY ->
                                "Moves recurring tasks to their next scheduled recurrence date"
                        }
                        Surface(
                            onClick = { settingsViewModel.setGlobalCarryOverDestinationPolicy(policy) },
                            shape = MaterialTheme.shapes.small,
                            color = if (settingsState.globalCarryOverDestinationPolicy == policy) {
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                            } else {
                                MaterialTheme.colorScheme.surface
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .testTag("settings_carry_over_dest_${policy.name.lowercase()}"),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = TaskOsSpacing.sm, vertical = TaskOsSpacing.xs),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                RadioButton(
                                    selected = settingsState.globalCarryOverDestinationPolicy == policy,
                                    onClick = null,
                                )
                                Column(modifier = Modifier.padding(start = TaskOsSpacing.xs)) {
                                    Text(
                                        text = carryOverDestinationPolicyLabel(policy),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        text = description,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(TaskOsSpacing.sm))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(TaskOsSpacing.xs),
                ) {
                    OutlinedTextField(
                        value = settingsState.expirationHoursInput,
                        onValueChange = settingsViewModel::onExpirationHoursInputChange,
                        label = { Text("Default Expiration (hours)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        isError = settingsState.expirationHoursError != null,
                        supportingText = settingsState.expirationHoursError?.let { err ->
                            {
                                Text(
                                    text = err,
                                    modifier = Modifier.testTag("settings_carry_over_hours_error"),
                                )
                            }
                        },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("settings_carry_over_hours_input"),
                    )
                    Button(
                        onClick = settingsViewModel::saveExpirationHours,
                        modifier = Modifier
                            .padding(top = 6.dp)
                            .minimumInteractiveComponentSize()
                            .testTag("settings_carry_over_save_button"),
                    ) {
                        Text("Save")
                    }
                }

                settingsState.statusMessage?.let { msg ->
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .padding(top = 4.dp)
                            .testTag("settings_carry_over_status"),
                    )
                }
            }

            TaskOsSectionHeader(
                title = "Data & Architecture",
                subtitle = "Quick access to planned system settings modules",
            )

            TaskOsSurfaceCard(
                onClick = { onNavigate(TaskOsDestination.Backup) },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("settings_backup_entry"),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(TaskOsSpacing.sm),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Backup,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Backup & Restore",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "Local SAF & Google Drive (Milestone 7)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            TaskOsSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "TaskOS · Milestone 4",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = "Offline-first Kotlin + Jetpack Compose with Room SQLite storage (v4), immutable point & completion-event ledgers, Task & Category Management, Recurrence Engine, and Completion, Measurement & Carry-Over Engine.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
        }
    }
}
