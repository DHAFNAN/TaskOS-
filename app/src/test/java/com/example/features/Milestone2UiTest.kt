package com.example.features

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.example.core.common.AppDispatchers
import com.example.core.common.SystemTimeProvider
import com.example.core.common.TimeProvider
import com.example.core.di.AppContainer
import com.example.core.navigation.TaskOsAppShell
import com.example.core.theme.TaskOsTheme
import com.example.core.theme.ThemeMode
import com.example.data.local.dao.BackupMetadataDao
import com.example.data.local.dao.CategoryDao
import com.example.data.local.dao.GamificationDao
import com.example.data.local.dao.LedgerDao
import com.example.data.local.dao.TaskDao
import com.example.data.local.dao.UserSettingsDao
import com.example.data.local.db.TaskOsDatabase
import com.example.data.repository.LocalBackupMetadataRepository
import com.example.data.repository.LocalCategoryRepository
import com.example.data.repository.LocalGamificationRepository
import com.example.data.repository.LocalLedgerRepository
import com.example.data.repository.LocalTaskRepository
import com.example.data.repository.LocalUserSettingsRepository
import com.example.domain.engines.DefaultRecurrenceEngine
import com.example.domain.engines.RecurrenceEngine
import com.example.domain.repository.BackupMetadataRepository
import com.example.domain.repository.CategoryRepository
import com.example.domain.repository.GamificationRepository
import com.example.domain.repository.LedgerRepository
import com.example.domain.repository.TaskRepository
import com.example.domain.repository.UserSettingsRepository
import com.example.domain.usecases.ArchiveCategoryUseCase
import com.example.domain.usecases.ArchiveSectionUseCase
import com.example.domain.usecases.ArchiveTaskUseCase
import com.example.domain.usecases.BuildDashboardSnapshotUseCase
import com.example.domain.usecases.FilterAndSortTasksUseCase
import com.example.domain.usecases.GenerateMissingOccurrencesUseCase
import com.example.domain.usecases.PreviewRecurrenceDatesUseCase
import com.example.domain.usecases.ReconcileTemplateOccurrencesUseCase
import com.example.domain.usecases.ReorderSectionsUseCase
import com.example.domain.usecases.RestoreCategoryUseCase
import com.example.domain.usecases.RestoreTaskUseCase
import com.example.domain.usecases.SaveCategoryUseCase
import com.example.domain.usecases.SaveSectionUseCase
import com.example.domain.usecases.SaveTaskUseCase
import com.example.domain.usecases.UpdateTaskPriorityUseCase
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Milestone2UiTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var testContainer: TestAppContainer

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        testContainer = TestAppContainer(context)
    }

    @After
    fun tearDown() {
        testContainer.database.close()
    }

    @Test
    fun `create category and task flows validate inputs and persist to dashboard and tasks list`() {
        composeRule.setContent {
            TaskOsTheme(themeMode = ThemeMode.LIGHT) {
                TaskOsAppShell(
                    appContainer = testContainer,
                    themeMode = ThemeMode.LIGHT,
                    onThemeModeChange = {},
                )
            }
        }
        composeRule.waitForIdle()

        // Navigate to Categories tab
        composeRule.onNodeWithTag("bottom_nav_categories").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("screen_categories").assertIsDisplayed()

        // Open Create Category dialog and test empty-name validation
        composeRule.onNodeWithTag("categories_create_fab").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("category_save_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("category_name_error", useUnmergedTree = true).assertIsDisplayed()

        // Enter valid category name and save
        composeRule.onNodeWithTag("category_name_input").performTextInput("Deep Work")
        composeRule.onNodeWithTag("category_save_button").performClick()
        composeRule.waitUntil(timeoutMillis = 3_000) {
            composeRule.onAllNodesWithTag("category_name_input").fetchSemanticsNodes().isEmpty()
        }
        composeRule.onNodeWithText("Deep Work").assertIsDisplayed()

        // Navigate to Tasks tab and open TaskEditor
        composeRule.onNodeWithTag("bottom_nav_tasks").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("tasks_create_fab").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("screen_task_editor").assertIsDisplayed()

        // Attempt save with empty title -> inline validation error appears
        composeRule.onNodeWithTag("task_save_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("task_title_input").performScrollTo()
        composeRule.onNodeWithTag("task_title_error", useUnmergedTree = true).assertIsDisplayed()

        // Fill title, select Today occurrence date chip, and save
        composeRule.onNodeWithTag("task_title_input").performScrollTo().performTextInput("Architecture Review")
        composeRule.onNodeWithTag("task_date_today_chip").performScrollTo().performClick()
        composeRule.onNodeWithTag("task_save_button").performScrollTo().performClick()

        composeRule.waitUntil(timeoutMillis = 3_000) {
            composeRule.onAllNodesWithTag("screen_tasks").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("Architecture Review").assertIsDisplayed()

        // Switch to Dashboard tab and verify real Room occurrence appears
        composeRule.onNodeWithTag("bottom_nav_dashboard").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Architecture Review").performScrollTo().assertIsDisplayed()
    }

    private class TestAppContainer(context: Context) : AppContainer {
        override val dispatchers: AppDispatchers = object : AppDispatchers {
            override val io: CoroutineDispatcher = Dispatchers.Main.immediate
            override val default: CoroutineDispatcher = Dispatchers.Main.immediate
            override val main: CoroutineDispatcher = Dispatchers.Main.immediate
        }
        override val timeProvider: TimeProvider = SystemTimeProvider()
        override val database: TaskOsDatabase = TaskOsDatabase.buildInMemory(context, allowMainThreadQueries = true)

        override val categoryDao: CategoryDao = database.categoryDao()
        override val taskDao: TaskDao = database.taskDao()
        override val ledgerDao: LedgerDao = database.ledgerDao()
        override val gamificationDao: GamificationDao = database.gamificationDao()
        override val userSettingsDao: UserSettingsDao = database.userSettingsDao()
        override val backupMetadataDao: BackupMetadataDao = database.backupMetadataDao()

        override val categoryRepository: CategoryRepository =
            LocalCategoryRepository(categoryDao, dispatchers, timeProvider, database)
        override val taskRepository: TaskRepository =
            LocalTaskRepository(database, taskDao, ledgerDao, dispatchers, timeProvider)
        override val ledgerRepository: LedgerRepository =
            LocalLedgerRepository(ledgerDao, dispatchers)
        override val gamificationRepository: GamificationRepository =
            LocalGamificationRepository(gamificationDao, dispatchers)
        override val userSettingsRepository: UserSettingsRepository =
            LocalUserSettingsRepository(userSettingsDao, dispatchers, timeProvider)
        override val backupMetadataRepository: BackupMetadataRepository =
            LocalBackupMetadataRepository(backupMetadataDao, dispatchers)

        override val recurrenceEngine: RecurrenceEngine = DefaultRecurrenceEngine()
        override val generateMissingOccurrencesUseCase =
            GenerateMissingOccurrencesUseCase(taskRepository, recurrenceEngine, timeProvider)
        override val reconcileTemplateOccurrencesUseCase =
            ReconcileTemplateOccurrencesUseCase(taskRepository, recurrenceEngine, timeProvider)
        override val previewRecurrenceDatesUseCase =
            PreviewRecurrenceDatesUseCase(recurrenceEngine, timeProvider)

        override val saveCategoryUseCase = SaveCategoryUseCase(categoryRepository, timeProvider)
        override val archiveCategoryUseCase = ArchiveCategoryUseCase(categoryRepository)
        override val restoreCategoryUseCase = RestoreCategoryUseCase(categoryRepository)
        override val saveSectionUseCase = SaveSectionUseCase(categoryRepository, timeProvider)
        override val reorderSectionsUseCase = ReorderSectionsUseCase(categoryRepository)
        override val archiveSectionUseCase = ArchiveSectionUseCase(categoryRepository)
        override val saveTaskUseCase =
            SaveTaskUseCase(taskRepository, categoryRepository, timeProvider, recurrenceEngine)
        override val archiveTaskUseCase =
            ArchiveTaskUseCase(taskRepository, recurrenceEngine, timeProvider)
        override val restoreTaskUseCase =
            RestoreTaskUseCase(taskRepository, recurrenceEngine, timeProvider)
        override val updateTaskPriorityUseCase = UpdateTaskPriorityUseCase(taskRepository)
        override val filterAndSortTasksUseCase = FilterAndSortTasksUseCase()
        override val buildDashboardSnapshotUseCase = BuildDashboardSnapshotUseCase(timeProvider)

        override val carryOverEngine = com.example.domain.engines.DefaultCarryOverEngine()
        override val startTaskOccurrenceUseCase = com.example.domain.usecases.StartTaskOccurrenceUseCase(taskRepository, timeProvider)
        override val recordTaskProgressUseCase = com.example.domain.usecases.RecordTaskProgressUseCase(taskRepository, timeProvider)
        override val completeTaskOccurrenceUseCase = com.example.domain.usecases.CompleteTaskOccurrenceUseCase(taskRepository, timeProvider)
        override val undoTaskCompletionUseCase = com.example.domain.usecases.UndoTaskCompletionUseCase(taskRepository, timeProvider)
        override val processCarryOverUseCase = com.example.domain.usecases.ProcessCarryOverUseCase(taskRepository, userSettingsRepository, carryOverEngine, timeProvider)
    }
}
