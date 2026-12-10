package com.example.features.categories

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
import androidx.compose.material.icons.filled.Category
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import com.example.core.theme.TaskOsModuleShellCard
import com.example.core.theme.TaskOsSpacing

@Composable
fun CategoriesScreen(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .testTag("screen_categories"),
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
                icon = Icons.Filled.Category,
                title = "Categories & Sections",
                milestoneBadge = "Scheduled for Milestone 2",
                summary = "Organize tasks into subjects, custom sections, and category-level scoring overrides.",
                plannedCapabilities = listOf(
                    "Multi-task grouping under named categories and sections",
                    "Category-level scoring rule overrides",
                    "Dedicated category streaks and rank progression",
                ),
            )
        }
    }
}
