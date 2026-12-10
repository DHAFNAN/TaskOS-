package com.example.core.navigation

import android.net.Uri
import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Today
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material.icons.outlined.Edit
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

    data object Categories : TaskOsDestination {
        override val route = "categories"
        override val labelRes = R.string.nav_categories
        override val selectedIcon = Icons.Filled.Category
        override val unselectedIcon = Icons.Outlined.Category
    }

    data object Archive : TaskOsDestination {
        override val route = "archive"
        override val labelRes = R.string.nav_archive
        override val selectedIcon = Icons.Filled.Archive
        override val unselectedIcon = Icons.Outlined.Archive
    }

    data object Settings : TaskOsDestination {
        override val route = "settings"
        override val labelRes = R.string.nav_settings
        override val selectedIcon = Icons.Filled.Settings
        override val unselectedIcon = Icons.Outlined.Settings
    }

    data object CategoryDetail : TaskOsDestination {
        const val ARG_CATEGORY_ID = "categoryId"
        override val route = "category_detail/{$ARG_CATEGORY_ID}"
        override val labelRes = R.string.title_category_detail
        override val selectedIcon = Icons.Filled.Category
        override val unselectedIcon = Icons.Outlined.Category
    }

    data object TaskDetail : TaskOsDestination {
        const val ARG_TEMPLATE_ID = "templateId"
        override val route = "task_detail/{$ARG_TEMPLATE_ID}"
        override val labelRes = R.string.title_task_detail
        override val selectedIcon = Icons.Filled.Checklist
        override val unselectedIcon = Icons.Outlined.Checklist
    }

    data object TaskEditor : TaskOsDestination {
        const val ARG_TEMPLATE_ID = "templateId"
        const val ARG_CATEGORY_ID = "categoryId"
        override val route = "task_editor?$ARG_TEMPLATE_ID={$ARG_TEMPLATE_ID}&$ARG_CATEGORY_ID={$ARG_CATEGORY_ID}"
        override val labelRes = R.string.title_task_create
        override val selectedIcon = Icons.Filled.Edit
        override val unselectedIcon = Icons.Outlined.Edit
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
            Categories,
            Archive,
            Settings,
        )

        val allDestinations: List<TaskOsDestination> = listOf(
            Dashboard,
            Tasks,
            Categories,
            Archive,
            Settings,
            CategoryDetail,
            TaskDetail,
            TaskEditor,
            Analytics,
            Rankings,
            Calendar,
            Streaks,
            Backup,
        )

        fun categoryDetailRoute(categoryId: String): String =
            "category_detail/${Uri.encode(categoryId)}"

        fun taskDetailRoute(templateId: String): String =
            "task_detail/${Uri.encode(templateId)}"

        fun taskEditorRoute(templateId: String? = null, categoryId: String? = null): String {
            val params = buildList {
                if (!templateId.isNullOrBlank()) {
                    add("${TaskEditor.ARG_TEMPLATE_ID}=${Uri.encode(templateId)}")
                }
                if (!categoryId.isNullOrBlank()) {
                    add("${TaskEditor.ARG_CATEGORY_ID}=${Uri.encode(categoryId)}")
                }
            }
            return if (params.isEmpty()) "task_editor" else "task_editor?${params.joinToString("&")}"
        }

        fun fromRoute(route: String?): TaskOsDestination {
            if (route == null) return Dashboard
            return when {
                route.startsWith("category_detail") -> CategoryDetail
                route.startsWith("task_detail") -> TaskDetail
                route.startsWith("task_editor") -> TaskEditor
                else -> allDestinations.firstOrNull { it.route == route } ?: Dashboard
            }
        }
    }
}

