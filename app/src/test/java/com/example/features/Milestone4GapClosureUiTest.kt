package com.example.features

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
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
import com.example.domain.engines.DefaultCarryOverEngine
import com.example.domain.engines.DefaultRecurrenceEngine
import com.example.domain.engines.RecurrenceEngine
import com.example.domain.models.CarryOverDestinationOverride
import com.example.domain.models.CarryOverDestinationPolicy
import com.example.domain.models.CarryOverOverride
import com.example.domain.models.CompletionPolicy
import com.example.domain.models.MeasurementType
import com.example.domain.models.OccurrenceStatus
import com.example.domain.models.RecurrenceConfiguration
import com.example.domain.models.RecurrenceType
import com.example.domain.models.TaskOccurrence
import com.example.domain.models.TaskPriority
import com.example.domain.models.TaskTemplate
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
import com.example.domain.usecases.CompleteTaskOccurrenceUseCase
import com.example.domain.usecases.DomainResult
import com.example.domain.usecases.FilterAndSortTasksUseCase
import com.example.domain.usecases.GenerateMissingOccurrencesUseCase
import com.example.domain.usecases.PreviewRecurrenceDatesUseCase
import com.example.domain.usecases.ProcessCarryOverUseCase
import com.example.domain.usecases.ReconcileTemplateOccurrencesUseCase
import com.example.domain.usecases.RecordTaskProgressUseCase
import com.example.domain.usecases.ReorderSectionsUseCase
import com.example.domain.usecases.RestoreCategoryUseCase
import com.example.domain.usecases.RestoreTaskUseCase
import com.example.domain.usecases.SaveCategoryUseCase
import com.example.domain.usecases.SaveSectionUseCase
import com.example.domain.usecases.SaveTaskUseCase
import com.example.domain.usecases.StartTaskOccurrenceUseCase
import com.example.domain.usecases.UndoTaskCompletionUseCase
import com.example.domain.usecases.UpdateTaskPriorityUseCase
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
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
class Milestone4GapClosureUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var testContainer: TestAppContainer
    private lateinit var defaultCategoryId: String

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        testContainer = TestAppContainer(context)
        runBlocking {
            val savedCategory = (testContainer.saveCategoryUseCase(
                name = "Focus",
                description = "Core work",
                color = 0xFF2B4CE0L,
                icon = "work",
            ) as DomainResult.Success).data
            defaultCategoryId = savedCategory.id
        }
    }

    @After
    fun tearDown() {
        testContainer.database.close()
    }

    @Test
    fun `settings destination policy persists and reflects in TaskEditor override selection`() {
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

        // Navigate to Settings -> choose Next Available Scheduled Day
        composeRule.onNodeWithTag("bottom_nav_settings").performClick()
        composeRule.waitUntil(timeoutMillis = 3_000) {
            composeRule.onAllNodesWithTag("screen_settings").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("settings_carry_over_dest_next_available_day")
            .performScrollTo()
            .performClick()
        composeRule.waitForIdle()

        val persistedSettings = runBlocking {
            testContainer.userSettingsRepository.getOrCreateDefaultSettings()
        }
        assertEquals(
            CarryOverDestinationPolicy.NEXT_AVAILABLE_DAY,
            persistedSettings.globalCarryOverDestinationPolicy,
        )

        // Navigate to Tasks -> Create Task -> TaskEditor
        composeRule.onNodeWithTag("bottom_nav_tasks").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("tasks_create_fab").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("screen_task_editor").fetchSemanticsNodes().isNotEmpty()
        }

        // Verify Inherit global chip displays resolved global destination policy
        composeRule.onNodeWithTag("task_carry_over_destination_inherit_global").performScrollTo()
        composeRule.onNodeWithText("Inherit global (Next Available Scheduled Day)")
            .performScrollTo()
            .assertIsDisplayed()

        // Override per-task destination to Next Day and save task
        composeRule.onNodeWithTag("task_title_input").performScrollTo().performTextInput("Carry-Over Policy Task")
        composeRule.onNodeWithTag("task_carry_over_destination_next_day").performScrollTo().performClick()
        composeRule.onNodeWithTag("task_save_button").performScrollTo().performClick()

        composeRule.waitUntil(timeoutMillis = 3_000) {
            composeRule.onAllNodesWithTag("screen_tasks").fetchSemanticsNodes().isNotEmpty()
        }

        val savedTemplate = runBlocking { testContainer.taskRepository.getActiveTemplates() }
            .single { it.title == "Carry-Over Policy Task" }
        assertEquals(
            CarryOverDestinationOverride.NEXT_DAY,
            savedTemplate.carryOverDestinationOverride,
        )
    }

    @Test
    fun `task detail renders carry-over date links without internal IDs and updates completion history across complete undo recomplete`() {
        val templateId = "tmpl-history-ui"
        val sourceOccId = "occ-src-ui-1"
        val carriedOccId = "occ-carry-ui-2"
        val now = Instant.parse("2026-01-07T09:00:00Z").toEpochMilli()

        runBlocking {
            val template = TaskTemplate(
                id = templateId,
                title = "Weekly Hydration Check",
                description = "Verify history and carry-over labels",
                categoryId = defaultCategoryId,
                sectionId = null,
                priority = TaskPriority.HIGH,
                measurementType = MeasurementType.YES_NO,
                measurementTarget = null,
                measurementUnit = null,
                measurementUnitId = null,
                completionPolicy = CompletionPolicy.STRICT,
                recurrenceType = RecurrenceType.WEEKLY,
                recurrenceConfiguration = RecurrenceConfiguration(
                    interval = 1,
                    daysOfWeek = setOf(1, 3),
                    startDate = "2026-01-05",
                ),
                scheduledStartTime = "09:00",
                scheduledEndTime = "10:00",
                timezoneId = "UTC",
                carryOverOverride = CarryOverOverride.ENABLED,
                carryOverDestinationOverride = CarryOverDestinationOverride.NEXT_AVAILABLE_DAY,
                carryOverExpirationHours = 72,
                customScoringConfiguration = null,
                customReminderPreferences = null,
                isActive = true,
                archivedAt = null,
                createdAt = now,
                updatedAt = now,
            )
            val sourceOccurrence = TaskOccurrence(
                id = sourceOccId,
                taskTemplateId = templateId,
                categoryId = defaultCategoryId,
                templateTitleSnapshot = "Weekly Hydration Check",
                measurementTypeSnapshot = MeasurementType.YES_NO,
                measurementTargetSnapshot = null,
                measurementUnitSnapshot = null,
                completionPolicySnapshot = CompletionPolicy.STRICT,
                scheduledDate = "2026-01-05",
                scheduledStartAt = null,
                scheduledEndAt = null,
                timezoneId = "UTC",
                status = OccurrenceStatus.CARRIED_OVER,
                actualStartedAt = null,
                completedAt = null,
                measurementValue = null,
                isCarryOver = false,
                originalOccurrenceId = null,
                carryOverExpiresAt = null,
                createdAt = now,
                updatedAt = now,
            )
            val carriedOccurrence = TaskOccurrence(
                id = carriedOccId,
                taskTemplateId = templateId,
                categoryId = defaultCategoryId,
                templateTitleSnapshot = "Weekly Hydration Check",
                measurementTypeSnapshot = MeasurementType.YES_NO,
                measurementTargetSnapshot = null,
                measurementUnitSnapshot = null,
                completionPolicySnapshot = CompletionPolicy.STRICT,
                scheduledDate = "2026-01-07",
                scheduledStartAt = null,
                scheduledEndAt = null,
                timezoneId = "UTC",
                status = OccurrenceStatus.PENDING,
                actualStartedAt = null,
                completedAt = null,
                measurementValue = null,
                isCarryOver = true,
                originalOccurrenceId = sourceOccId,
                carryOverExpiresAt = now + 72 * 3_600_000L,
                createdAt = now,
                updatedAt = now,
            )
            testContainer.taskRepository.createTemplateWithOccurrences(
                template = template,
                occurrences = listOf(sourceOccurrence, carriedOccurrence),
            )
        }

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

        // Navigate to Tasks -> open TaskDetail
        composeRule.onNodeWithTag("bottom_nav_tasks").performClick()
        composeRule.waitUntil(timeoutMillis = 3_000) {
            composeRule.onAllNodesWithText("Weekly Hydration Check").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("Weekly Hydration Check").performClick()
        composeRule.waitUntil(timeoutMillis = 3_000) {
            composeRule.onAllNodesWithTag("screen_task_detail").fetchSemanticsNodes().isNotEmpty()
        }

        // Scroll to Configuration row for Carry-Over Destination
        composeRule.onNode(hasScrollToNodeAction())
            .performScrollToNode(androidx.compose.ui.test.hasText("Carry-Over Destination"))
        composeRule.onNodeWithText("Carry-Over Destination").assertIsDisplayed()
        composeRule.onNodeWithText("Next Available Scheduled Day").assertIsDisplayed()

        // Verify source and carried-over occurrence date links without internal IDs
        composeRule.onNode(hasScrollToNodeAction())
            .performScrollToNode(hasTestTag("task_detail_occurrence_$sourceOccId"))
        composeRule.onNodeWithTag("carry_over_destination_$sourceOccId").assertIsDisplayed()
        composeRule.onNodeWithText("Carried forward to 2026-01-07").assertIsDisplayed()

        composeRule.onNode(hasScrollToNodeAction())
            .performScrollToNode(hasTestTag("task_detail_occurrence_$carriedOccId"))
        composeRule.onNodeWithTag("carry_over_source_$carriedOccId").assertIsDisplayed()
        composeRule.onNodeWithText("Carried over from 2026-01-05").assertIsDisplayed()

        assertTrue(
            composeRule.onAllNodesWithText(sourceOccId, substring = true)
                .fetchSemanticsNodes().isEmpty(),
        )
        assertTrue(
            composeRule.onAllNodesWithText(carriedOccId, substring = true)
                .fetchSemanticsNodes().isEmpty(),
        )

        // Complete -> Completion History (1)
        composeRule.onNodeWithTag("complete_occurrence_$carriedOccId").performClick()
        composeRule.waitUntil(timeoutMillis = 3_000) {
            composeRule.onAllNodesWithTag("occurrence_completion_history_$carriedOccId")
                .fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNode(hasScrollToNodeAction())
            .performScrollToNode(hasTestTag("task_detail_occurrence_$carriedOccId"))
        composeRule.onNodeWithText("Completion History (1)").assertIsDisplayed()
        composeRule.onNodeWithTag("completion_event_${carriedOccId}_0").assertIsDisplayed()

        // Undo -> Completion History (2)
        composeRule.onNodeWithTag("undo_occurrence_$carriedOccId").performClick()
        composeRule.waitUntil(timeoutMillis = 3_000) {
            composeRule.onAllNodesWithTag("completion_event_${carriedOccId}_1")
                .fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNode(hasScrollToNodeAction())
            .performScrollToNode(hasTestTag("task_detail_occurrence_$carriedOccId"))
        composeRule.onNodeWithText("Completion History (2)").assertIsDisplayed()
        composeRule.onNodeWithTag("completion_event_${carriedOccId}_1").assertIsDisplayed()

        // Re-complete -> Completion History (3)
        composeRule.onNodeWithTag("complete_occurrence_$carriedOccId").performClick()
        composeRule.waitUntil(timeoutMillis = 3_000) {
            composeRule.onAllNodesWithTag("completion_event_${carriedOccId}_2")
                .fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNode(hasScrollToNodeAction())
            .performScrollToNode(hasTestTag("task_detail_occurrence_$carriedOccId"))
        composeRule.onNodeWithText("Completion History (3)").assertIsDisplayed()
        composeRule.onNodeWithTag("completion_event_${carriedOccId}_0").assertIsDisplayed()
        composeRule.onNodeWithTag("completion_event_${carriedOccId}_1").assertIsDisplayed()
        composeRule.onNodeWithTag("completion_event_${carriedOccId}_2").assertIsDisplayed()
    }

    private class TestAppContainer(context: Context) : AppContainer {
        override val dispatchers: AppDispatchers = object : AppDispatchers {
            override val io: CoroutineDispatcher = Dispatchers.Unconfined
            override val default: CoroutineDispatcher = Dispatchers.Unconfined
            override val main: CoroutineDispatcher = Dispatchers.Main.immediate
        }
        override val timeProvider: TimeProvider = object : TimeProvider {
            override fun currentTimeMillis(): Long = Instant.parse("2026-01-07T09:00:00Z").toEpochMilli()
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

        override val carryOverEngine = DefaultCarryOverEngine(recurrenceEngine)
        override val startTaskOccurrenceUseCase = StartTaskOccurrenceUseCase(taskRepository, timeProvider)
        override val recordTaskProgressUseCase = RecordTaskProgressUseCase(taskRepository, timeProvider)
        override val completeTaskOccurrenceUseCase = CompleteTaskOccurrenceUseCase(taskRepository, timeProvider)
        override val undoTaskCompletionUseCase = UndoTaskCompletionUseCase(taskRepository, timeProvider)
        override val processCarryOverUseCase =
            ProcessCarryOverUseCase(taskRepository, userSettingsRepository, carryOverEngine, timeProvider)
    }
}
