package com.example.features.backup

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Backup
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import com.example.core.theme.TaskOsModuleShellCard
import com.example.core.theme.TaskOsSpacing

@Composable
fun BackupScreen(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .testTag("screen_backup"),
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
            TaskOsModuleShellCard(
                icon = Icons.Filled.Backup,
                title = "Backup & Restore",
                milestoneBadge = "Scheduled for Milestone 7",
                summary = "Zero-cost manual and WorkManager-scheduled backups via Storage Access Framework and optional Google Drive.",
                plannedCapabilities = listOf(
                    "Versioned, integrity-verified & optionally encrypted backups",
                    "Daily automatic local retention (latest 7 backups)",
                    "Pre-restore content preview and automatic safety backup",
                    "Duplicate-safe restore preserving historical records",
                ),
            )
        }
    }
}
