package com.example.features.streaks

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
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import com.example.core.theme.TaskOsModuleShellCard
import com.example.core.theme.TaskOsSpacing

@Composable
fun StreaksScreen(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .testTag("screen_streaks"),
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
                icon = Icons.Filled.LocalFireDepartment,
                title = "Consistency Streaks",
                milestoneBadge = "Scheduled for Milestone 5",
                summary = "Occurrence-based streak tracking at individual task, category, and overall productivity levels.",
                plannedCapabilities = listOf(
                    "Calculated from scheduled task occurrences, not raw calendar days",
                    "Carry-over completions never retroactively restore missed streaks",
                    "Individual task, category, and global streak history",
                ),
            )
        }
    }
}
