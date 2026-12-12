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
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.R
import com.example.core.di.AppContainer
import com.example.core.theme.ThemeMode
import com.example.features.analytics.AnalyticsScreen
import com.example.features.archive.ArchiveScreen
import com.example.features.archive.ArchiveViewModel
import com.example.features.backup.BackupScreen
import com.example.features.calendar.CalendarScreen
import com.example.features.categories.CategoriesScreen
import com.example.features.categories.CategoriesViewModel
import com.example.features.categories.CategoryDetailScreen
import com.example.features.categories.CategoryDetailViewModel
import com.example.features.dashboard.DashboardScreen
import com.example.features.dashboard.DashboardViewModel
import com.example.features.rankings.RankingsScreen
import com.example.features.settings.SettingsScreen
import com.example.features.settings.SettingsViewModel
import com.example.features.streaks.StreaksScreen
import com.example.features.tasks.TaskDetailScreen
import com.example.features.tasks.TaskDetailViewModel
import com.example.features.tasks.TaskEditorScreen
import com.example.features.tasks.TaskEditorViewModel
import com.example.features.tasks.TasksScreen
import com.example.features.tasks.TasksViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TaskOsAppShell(
    appContainer: AppContainer,
    themeMode: ThemeMode,
    onThemeModeChange: (ThemeMode) -> Unit,
    modifier: Modifier = Modifier,
    navController: NavHostController = rememberNavController(),
) {
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route
    val currentDestination = TaskOsDestination.fromRoute(currentRoute)
    val isTopLevel = currentDestination in TaskOsDestination.topLevelDestinations
    val isEditingTask = currentDestination == TaskOsDestination.TaskEditor &&
        !navBackStackEntry?.arguments?.getString(TaskOsDestination.TaskEditor.ARG_TEMPLATE_ID).isNullOrBlank()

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
                        val titleRes = when {
                            currentDestination == TaskOsDestination.Dashboard -> R.string.app_name
                            isEditingTask -> R.string.title_task_edit
                            else -> currentDestination.labelRes
                        }
                        Text(
                            text = stringResource(titleRes),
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
                    appContainer = appContainer,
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
    appContainer: AppContainer,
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
            val viewModel: DashboardViewModel = viewModel(
                factory = DashboardViewModel.provideFactory(
                    categoryRepository = appContainer.categoryRepository,
                    taskRepository = appContainer.taskRepository,
                    buildDashboardSnapshotUseCase = appContainer.buildDashboardSnapshotUseCase,
                ),
            )
            DashboardScreen(
                viewModel = viewModel,
                onNavigate = onNavigate,
                onCreateTask = {
                    navController.navigate(TaskOsDestination.taskEditorRoute())
                },
                onOpenCategory = { categoryId ->
                    navController.navigate(TaskOsDestination.categoryDetailRoute(categoryId))
                },
                onOpenTask = { templateId ->
                    navController.navigate(TaskOsDestination.taskDetailRoute(templateId))
                },
            )
        }

        composable(TaskOsDestination.Tasks.route) {
            val viewModel: TasksViewModel = viewModel(
                factory = TasksViewModel.provideFactory(
                    taskRepository = appContainer.taskRepository,
                    categoryRepository = appContainer.categoryRepository,
                    filterAndSortTasksUseCase = appContainer.filterAndSortTasksUseCase,
                    archiveTaskUseCase = appContainer.archiveTaskUseCase,
                    restoreTaskUseCase = appContainer.restoreTaskUseCase,
                    updateTaskPriorityUseCase = appContainer.updateTaskPriorityUseCase,
                ),
            )
            TasksScreen(
                viewModel = viewModel,
                onCreateTask = {
                    navController.navigate(TaskOsDestination.taskEditorRoute())
                },
                onOpenTask = { templateId ->
                    navController.navigate(TaskOsDestination.taskDetailRoute(templateId))
                },
                onEditTask = { templateId ->
                    navController.navigate(TaskOsDestination.taskEditorRoute(templateId = templateId))
                },
                onOpenCategories = {
                    onNavigate(TaskOsDestination.Categories)
                },
            )
        }

        composable(TaskOsDestination.Categories.route) {
            val viewModel: CategoriesViewModel = viewModel(
                factory = CategoriesViewModel.provideFactory(
                    categoryRepository = appContainer.categoryRepository,
                    taskRepository = appContainer.taskRepository,
                    saveCategoryUseCase = appContainer.saveCategoryUseCase,
                    archiveCategoryUseCase = appContainer.archiveCategoryUseCase,
                    restoreCategoryUseCase = appContainer.restoreCategoryUseCase,
                ),
            )
            CategoriesScreen(
                viewModel = viewModel,
                onOpenCategory = { categoryId ->
                    navController.navigate(TaskOsDestination.categoryDetailRoute(categoryId))
                },
                onOpenArchive = {
                    onNavigate(TaskOsDestination.Archive)
                },
            )
        }

        composable(TaskOsDestination.Archive.route) {
            val viewModel: ArchiveViewModel = viewModel(
                factory = ArchiveViewModel.provideFactory(
                    categoryRepository = appContainer.categoryRepository,
                    taskRepository = appContainer.taskRepository,
                    restoreCategoryUseCase = appContainer.restoreCategoryUseCase,
                    restoreTaskUseCase = appContainer.restoreTaskUseCase,
                ),
            )
            ArchiveScreen(
                viewModel = viewModel,
                onOpenTask = { templateId ->
                    navController.navigate(TaskOsDestination.taskDetailRoute(templateId))
                },
                onOpenCategory = { categoryId ->
                    navController.navigate(TaskOsDestination.categoryDetailRoute(categoryId))
                },
            )
        }

        composable(
            route = TaskOsDestination.CategoryDetail.route,
            arguments = listOf(
                navArgument(TaskOsDestination.CategoryDetail.ARG_CATEGORY_ID) {
                    type = NavType.StringType
                },
            ),
        ) { backStackEntry ->
            val categoryId = backStackEntry.arguments?.getString(
                TaskOsDestination.CategoryDetail.ARG_CATEGORY_ID,
            ).orEmpty()
            val viewModel: CategoryDetailViewModel = viewModel(
                factory = CategoryDetailViewModel.provideFactory(
                    categoryId = categoryId,
                    categoryRepository = appContainer.categoryRepository,
                    taskRepository = appContainer.taskRepository,
                    saveSectionUseCase = appContainer.saveSectionUseCase,
                    reorderSectionsUseCase = appContainer.reorderSectionsUseCase,
                    archiveSectionUseCase = appContainer.archiveSectionUseCase,
                    archiveCategoryUseCase = appContainer.archiveCategoryUseCase,
                    restoreCategoryUseCase = appContainer.restoreCategoryUseCase,
                ),
            )
            CategoryDetailScreen(
                viewModel = viewModel,
                onCreateTaskInCategory = { catId ->
                    navController.navigate(TaskOsDestination.taskEditorRoute(categoryId = catId))
                },
                onOpenTask = { templateId ->
                    navController.navigate(TaskOsDestination.taskDetailRoute(templateId))
                },
            )
        }

        composable(
            route = TaskOsDestination.TaskDetail.route,
            arguments = listOf(
                navArgument(TaskOsDestination.TaskDetail.ARG_TEMPLATE_ID) {
                    type = NavType.StringType
                },
            ),
        ) { backStackEntry ->
            val templateId = backStackEntry.arguments?.getString(
                TaskOsDestination.TaskDetail.ARG_TEMPLATE_ID,
            ).orEmpty()
            val viewModel: TaskDetailViewModel = viewModel(
                factory = TaskDetailViewModel.provideFactory(
                    templateId = templateId,
                    taskRepository = appContainer.taskRepository,
                    categoryRepository = appContainer.categoryRepository,
                    updateTaskPriorityUseCase = appContainer.updateTaskPriorityUseCase,
                    archiveTaskUseCase = appContainer.archiveTaskUseCase,
                    restoreTaskUseCase = appContainer.restoreTaskUseCase,
                    startTaskOccurrenceUseCase = appContainer.startTaskOccurrenceUseCase,
                    recordTaskProgressUseCase = appContainer.recordTaskProgressUseCase,
                    completeTaskOccurrenceUseCase = appContainer.completeTaskOccurrenceUseCase,
                    undoTaskCompletionUseCase = appContainer.undoTaskCompletionUseCase,
                    userSettingsRepository = appContainer.userSettingsRepository,
                ),
            )
            TaskDetailScreen(
                viewModel = viewModel,
                onEditTask = { id ->
                    navController.navigate(TaskOsDestination.taskEditorRoute(templateId = id))
                },
                onOpenCategory = { catId ->
                    navController.navigate(TaskOsDestination.categoryDetailRoute(catId))
                },
            )
        }

        composable(
            route = TaskOsDestination.TaskEditor.route,
            arguments = listOf(
                navArgument(TaskOsDestination.TaskEditor.ARG_TEMPLATE_ID) {
                    type = NavType.StringType
                    nullable = true
                    defaultValue = null
                },
                navArgument(TaskOsDestination.TaskEditor.ARG_CATEGORY_ID) {
                    type = NavType.StringType
                    nullable = true
                    defaultValue = null
                },
            ),
        ) { backStackEntry ->
            val templateId = backStackEntry.arguments?.getString(
                TaskOsDestination.TaskEditor.ARG_TEMPLATE_ID,
            )
            val categoryId = backStackEntry.arguments?.getString(
                TaskOsDestination.TaskEditor.ARG_CATEGORY_ID,
            )
            val viewModel: TaskEditorViewModel = viewModel(
                factory = TaskEditorViewModel.provideFactory(
                    templateId = templateId,
                    initialCategoryId = categoryId,
                    taskRepository = appContainer.taskRepository,
                    categoryRepository = appContainer.categoryRepository,
                    saveTaskUseCase = appContainer.saveTaskUseCase,
                    previewRecurrenceDatesUseCase = appContainer.previewRecurrenceDatesUseCase,
                    timeProvider = appContainer.timeProvider,
                    userSettingsRepository = appContainer.userSettingsRepository,
                ),
            )
            TaskEditorScreen(
                viewModel = viewModel,
                onSaved = { navController.popBackStack() },
                onCancel = { navController.popBackStack() },
                onGoToCategories = {
                    navController.popBackStack()
                    onNavigate(TaskOsDestination.Categories)
                },
            )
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
            val settingsViewModel: SettingsViewModel = viewModel(
                factory = SettingsViewModel.provideFactory(
                    userSettingsRepository = appContainer.userSettingsRepository,
                    timeProvider = appContainer.timeProvider,
                ),
            )
            SettingsScreen(
                themeMode = themeMode,
                onThemeModeChange = onThemeModeChange,
                onNavigate = onNavigate,
                settingsViewModel = settingsViewModel,
            )
        }
    }
}
