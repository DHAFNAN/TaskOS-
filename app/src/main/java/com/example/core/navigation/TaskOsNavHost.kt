package com.example.core.navigation

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScaffoldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.R
import com.example.core.theme.ThemeMode
import com.example.features.analytics.AnalyticsScreen
import com.example.features.backup.BackupScreen
import com.example.features.calendar.CalendarScreen
import com.example.features.categories.CategoriesScreen
import com.example.features.dashboard.DashboardScreen
import com.example.features.rankings.RankingsScreen
import com.example.features.settings.SettingsScreen
import com.example.features.streaks.StreaksScreen
import com.example.features.tasks.TasksScreen

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TaskOsAppShell(
    themeMode: ThemeMode,
    onThemeModeChange: (ThemeMode) -> Unit,
    modifier: Modifier = Modifier,
    navController: NavHostController = rememberNavController(),
) {
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route
    val currentDestination = TaskOsDestination.fromRoute(currentRoute)
    val isTopLevel = currentDestination in TaskOsDestination.topLevelDestinations

    val navigateToTopLevel: (TaskOsDestination) -> Unit = { destination ->
        navController.navigate(destination.route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    val navigateToDestination: (TaskOsDestination) -> Unit = { destination ->
        if (destination in TaskOsDestination.topLevelDestinations) {
            navigateToTopLevel(destination)
        } else {
            navController.navigate(destination.route) {
                launchSingleTop = true
            }
        }
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val useNavigationRail = maxWidth >= 600.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = ScaffoldDefaults.contentWindowInsets,
            topBar = {
                TopAppBar(
                    title = {
                        Text(
                            text = if (currentDestination == TaskOsDestination.Dashboard) {
                                stringResource(R.string.app_name)
                            } else {
                                stringResource(currentDestination.labelRes)
                            },
                            style = MaterialTheme.typography.titleLarge,
                        )
                    },
                    navigationIcon = {
                        if (!isTopLevel) {
                            IconButton(
                                onClick = { navController.popBackStack() },
                                modifier = Modifier.testTag("nav_back_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = stringResource(R.string.cd_navigate_back),
                                )
                            }
                        }
                    },
                    actions = {
                        if (currentDestination == TaskOsDestination.Dashboard) {
                            IconButton(
                                onClick = { navigateToDestination(TaskOsDestination.Calendar) },
                                modifier = Modifier.testTag("topbar_calendar_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.CalendarMonth,
                                    contentDescription = stringResource(R.string.cd_open_schedule),
                                )
                            }
                            IconButton(
                                onClick = { navigateToDestination(TaskOsDestination.Backup) },
                                modifier = Modifier.testTag("topbar_backup_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Backup,
                                    contentDescription = stringResource(R.string.cd_open_backup),
                                )
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background,
                        titleContentColor = MaterialTheme.colorScheme.onBackground,
                    ),
                )
            },
            bottomBar = {
                if (!useNavigationRail && isTopLevel) {
                    NavigationBar(
                        windowInsets = WindowInsets(0, 0, 0, 0),
                        modifier = Modifier.navigationBarsPadding(),
                        containerColor = MaterialTheme.colorScheme.surface,
                    ) {
                        TaskOsDestination.topLevelDestinations.forEach { destination ->
                            val selected = navBackStackEntry?.destination?.hierarchy?.any {
                                it.route == destination.route
                            } == true
                            val label = stringResource(destination.labelRes)
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateToTopLevel(destination) },
                                modifier = Modifier.testTag("bottom_nav_${destination.route}"),
                                icon = {
                                    Icon(
                                        imageVector = if (selected) destination.selectedIcon else destination.unselectedIcon,
                                        contentDescription = label,
                                    )
                                },
                                label = { Text(text = label) },
                            )
                        }
                    }
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                if (useNavigationRail && isTopLevel) {
                    NavigationRail(
                        modifier = Modifier
                            .fillMaxHeight()
                            .statusBarsPadding()
                            .navigationBarsPadding(),
                        containerColor = MaterialTheme.colorScheme.surface,
                    ) {
                        TaskOsDestination.topLevelDestinations.forEach { destination ->
                            val selected = navBackStackEntry?.destination?.hierarchy?.any {
                                it.route == destination.route
                            } == true
                            val label = stringResource(destination.labelRes)
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateToTopLevel(destination) },
                                modifier = Modifier.testTag("rail_nav_${destination.route}"),
                                icon = {
                                    Icon(
                                        imageVector = if (selected) destination.selectedIcon else destination.unselectedIcon,
                                        contentDescription = label,
                                    )
                                },
                                label = { Text(text = label) },
                            )
                        }
                    }
                }

                TaskOsNavHost(
                    navController = navController,
                    themeMode = themeMode,
                    onThemeModeChange = onThemeModeChange,
                    onNavigate = navigateToDestination,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
fun TaskOsNavHost(
    navController: NavHostController,
    themeMode: ThemeMode,
    onThemeModeChange: (ThemeMode) -> Unit,
    onNavigate: (TaskOsDestination) -> Unit,
    modifier: Modifier = Modifier,
) {
    NavHost(
        navController = navController,
        startDestination = TaskOsDestination.Dashboard.route,
        modifier = modifier.fillMaxSize(),
    ) {
        composable(TaskOsDestination.Dashboard.route) {
            DashboardScreen(
                themeMode = themeMode,
                onThemeModeChange = onThemeModeChange,
                onNavigate = onNavigate,
            )
        }
        composable(TaskOsDestination.Tasks.route) {
            TasksScreen()
        }
        composable(TaskOsDestination.Categories.route) {
            CategoriesScreen()
        }
        composable(TaskOsDestination.Calendar.route) {
            CalendarScreen()
        }
        composable(TaskOsDestination.Analytics.route) {
            AnalyticsScreen()
        }
        composable(TaskOsDestination.Rankings.route) {
            RankingsScreen()
        }
        composable(TaskOsDestination.Streaks.route) {
            StreaksScreen()
        }
        composable(TaskOsDestination.Backup.route) {
            BackupScreen()
        }
        composable(TaskOsDestination.Settings.route) {
            SettingsScreen(
                themeMode = themeMode,
                onThemeModeChange = onThemeModeChange,
                onNavigate = onNavigate,
            )
        }
    }
}
