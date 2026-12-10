package com.example.core.navigation

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Today
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Today
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.R

sealed interface TaskOsDestination {
    val route: String
    @get:StringRes val labelRes: Int
    val selectedIcon: ImageVector
    val unselectedIcon: ImageVector

    data object Dashboard : TaskOsDestination {
        override val route = "dashboard"
        override val labelRes = R.string.nav_dashboard
        override val selectedIcon = Icons.Filled.Today
        override val unselectedIcon = Icons.Outlined.Today
    }

    data object Tasks : TaskOsDestination {
        override val route = "tasks"
        override val labelRes = R.string.nav_tasks
        override val selectedIcon = Icons.Filled.Checklist
        override val unselectedIcon = Icons.Outlined.Checklist
    }

    data object Analytics : TaskOsDestination {
        override val route = "analytics"
        override val labelRes = R.string.nav_analytics
        override val selectedIcon = Icons.Filled.Analytics
        override val unselectedIcon = Icons.Outlined.Analytics
    }

    data object Rankings : TaskOsDestination {
        override val route = "rankings"
        override val labelRes = R.string.nav_rankings
        override val selectedIcon = Icons.Filled.EmojiEvents
        override val unselectedIcon = Icons.Outlined.EmojiEvents
    }

    data object Settings : TaskOsDestination {
        override val route = "settings"
        override val labelRes = R.string.nav_settings
        override val selectedIcon = Icons.Filled.Settings
        override val unselectedIcon = Icons.Outlined.Settings
    }

    data object Categories : TaskOsDestination {
        override val route = "categories"
        override val labelRes = R.string.title_categories
        override val selectedIcon = Icons.Filled.Category
        override val unselectedIcon = Icons.Outlined.Category
    }

    data object Calendar : TaskOsDestination {
        override val route = "calendar"
        override val labelRes = R.string.title_calendar
        override val selectedIcon = Icons.Filled.CalendarMonth
        override val unselectedIcon = Icons.Outlined.CalendarMonth
    }

    data object Streaks : TaskOsDestination {
        override val route = "streaks"
        override val labelRes = R.string.title_streaks
        override val selectedIcon = Icons.Filled.LocalFireDepartment
        override val unselectedIcon = Icons.Outlined.LocalFireDepartment
    }

    data object Backup : TaskOsDestination {
        override val route = "backup"
        override val labelRes = R.string.title_backup
        override val selectedIcon = Icons.Filled.Backup
        override val unselectedIcon = Icons.Outlined.Backup
    }

    companion object {
        val topLevelDestinations: List<TaskOsDestination> = listOf(
            Dashboard,
            Tasks,
            Analytics,
            Rankings,
            Settings,
        )

        val allDestinations: List<TaskOsDestination> = listOf(
            Dashboard,
            Tasks,
            Analytics,
            Rankings,
            Settings,
            Categories,
            Calendar,
            Streaks,
            Backup,
        )

        fun fromRoute(route: String?): TaskOsDestination =
            allDestinations.firstOrNull { it.route == route } ?: Dashboard
    }
}
