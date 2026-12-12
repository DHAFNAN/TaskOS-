package com.example.features

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.example.core.common.AppDispatchers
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
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Instant

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Milestone3RecurrenceUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var testContainer: TestAppContainer

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        testContainer = TestAppContainer(context)
        runBlocking {
            testContainer.saveCategoryUseCase(
                name = "Routine",
                description = "Daily & weekly habits",
                color = 0xFF2B4CE0L,
                icon = "star",
            )
        }
    }

    @After
    fun tearDown() {
        testContainer.database.close()
    }

    @Test
    fun `weekly recurrence configuration shows live engine preview, validates inputs, and persists occurrences`() {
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

        // Navigate to Tasks -> Create Task
        composeRule.onNodeWithTag("bottom_nav_tasks").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("tasks_create_fab").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("screen_task_editor").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("screen_task_editor").assertIsDisplayed()

        // Fill title and overnight window
        composeRule.onNodeWithTag("task_title_input").performScrollTo().performTextInput("Evening Review")
        composeRule.onNodeWithTag("task_start_time_input", useUnmergedTree = true).performScrollTo().performTextInput("23:00")
        composeRule.onNodeWithTag("task_end_time_input", useUnmergedTree = true).performScrollTo().performTextInput("00:30")
        composeRule.onNodeWithTag("task_overnight_banner").performScrollTo().assertIsDisplayed()

        // Select Weekly recurrence
        composeRule.onNodeWithTag("task_recurrence_weekly").performScrollTo().performClick()
        composeRule.waitForIdle()

        // Preview card renders upcoming occurrences computed by RecurrenceEngine
        composeRule.onNodeWithTag("task_recurrence_preview_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("task_recurrence_preview_item_0").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("task_recurrence_preview_item_5").performScrollTo().assertIsDisplayed()

        // Toggle off Monday (default 2026-01-05 is Monday) -> triggers weekday validation error on save
        composeRule.onNodeWithTag("task_weekday_1").performScrollTo().performClick()
        composeRule.onNodeWithTag("task_save_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("task_recurrence_days_error").performScrollTo().assertIsDisplayed()

        // Select Monday and Wednesday with interval = 1 and save
        composeRule.onNodeWithTag("task_weekday_1").performScrollTo().performClick()
        composeRule.onNodeWithTag("task_weekday_3").performScrollTo().performClick()
        composeRule.onNodeWithTag("task_recurrence_interval_input", useUnmergedTree = true).performScrollTo().performTextClearance()
        composeRule.onNodeWithTag("task_recurrence_interval_input", useUnmergedTree = true).performTextInput("1")
        composeRule.waitForIdle()

        // Preview updates immediately for Mon & Wed
        composeRule.onNodeWithText("1. Mon, Jan 5, 2026 (2026-01-05) · 23:00–00:30 (+1d)")
            .performScrollTo()
            .assertIsDisplayed()
        composeRule.onNodeWithText("2. Wed, Jan 7, 2026 (2026-01-07) · 23:00–00:30 (+1d)")
            .performScrollTo()
            .assertIsDisplayed()

        composeRule.onNodeWithTag("task_save_button").performScrollTo().performClick()
        composeRule.waitUntil(timeoutMillis = 3_000) {
            composeRule.onAllNodesWithTag("screen_tasks").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("Evening Review").assertIsDisplayed()

        // Verify occurrences were persisted into Room
        val savedTemplates = runBlocking { testContainer.taskRepository.getActiveTemplates() }
        val createdTemplate = savedTemplates.single { it.title == "Evening Review" }
        val occurrences = runBlocking { testContainer.taskRepository.getOccurrencesForTemplate(createdTemplate.id) }
        assertTrue(occurrences.size >= 8)
        assertTrue(occurrences.any { it.scheduledDate == "2026-01-05" })
        assertTrue(occurrences.any { it.scheduledDate == "2026-01-07" })
    }

    private class TestAppContainer(context: Context) : AppContainer {
        override val dispatchers: AppDispatchers = object : AppDispatchers {
            override val io: CoroutineDispatcher = Dispatchers.Unconfined
            override val default: CoroutineDispatcher = Dispatchers.Unconfined
            override val main: CoroutineDispatcher = Dispatchers.Main.immediate
        }
        override val timeProvider: TimeProvider = object : TimeProvider {
            override fun currentTimeMillis(): Long = Instant.parse("2026-01-05T10:00:00Z").toEpochMilli() // Monday
            override fun currentTimeZoneId(): String = "UTC"
        }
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
