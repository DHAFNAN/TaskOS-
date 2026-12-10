package com.example.features.calendar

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
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import com.example.core.theme.TaskOsModuleShellCard
import com.example.core.theme.TaskOsSpacing

@Composable
fun CalendarScreen(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .testTag("screen_calendar"),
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
                icon = Icons.Filled.CalendarMonth,
                title = "Schedule & Calendar",
                milestoneBadge = "Scheduled for Milestone 3",
                summary = "Inspect scheduled start/end windows, overnight occurrences, and carried-over items.",
                plannedCapabilities = listOf(
                    "Occurrence-based calendar timeline without duplicate generation",
                    "Overnight schedule & time-zone change handling",
                    "Start, deadline, and recurring reminder markers",
                ),
            )
        }
    }
}
