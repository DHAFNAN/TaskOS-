package com.example

import com.example.core.navigation.TaskOsDestination
import com.example.core.theme.ThemeMode
import org.junit.Assert.assertEquals
import org.junit.Test

class TaskOsFoundationTest {

    @Test
    fun `MainViewModel defaults to system theme and updates cleanly`() {
        val viewModel = MainViewModel()
        assertEquals(ThemeMode.SYSTEM, viewModel.uiState.value.themeMode)

        viewModel.setThemeMode(ThemeMode.DARK)
        assertEquals(ThemeMode.DARK, viewModel.uiState.value.themeMode)

        viewModel.setThemeMode(ThemeMode.LIGHT)
        assertEquals(ThemeMode.LIGHT, viewModel.uiState.value.themeMode)
    }

    @Test
    fun `TaskOsDestination resolves known routes and falls back to Dashboard`() {
        assertEquals(TaskOsDestination.Tasks, TaskOsDestination.fromRoute("tasks"))
        assertEquals(TaskOsDestination.Backup, TaskOsDestination.fromRoute("backup"))
        assertEquals(TaskOsDestination.Dashboard, TaskOsDestination.fromRoute("unknown_route"))
        assertEquals(TaskOsDestination.Dashboard, TaskOsDestination.fromRoute(null))
    }
}
