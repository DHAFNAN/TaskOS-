package com.example.features.analytics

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
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import com.example.core.theme.TaskOsModuleShellCard
import com.example.core.theme.TaskOsSpacing

@Composable
fun AnalyticsScreen(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .testTag("screen_analytics"),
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
                icon = Icons.Filled.Analytics,
                title = "Productivity Analytics",
                milestoneBadge = "Scheduled for Milestone 6",
                summary = "Daily, weekly, monthly, and yearly productivity trends, completion ratios, and category breakdowns.",
                plannedCapabilities = listOf(
                    "Completed, pending, and overdue occurrence metrics",
                    "Points earned & category performance trends",
                    "Multi-period (daily, weekly, monthly, yearly) aggregation",
                ),
            )
        }
    }
}
