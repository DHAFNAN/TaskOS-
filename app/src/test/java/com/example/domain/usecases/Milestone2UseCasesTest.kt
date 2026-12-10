package com.example.domain.usecases

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.core.common.AppDispatchers
import com.example.core.common.ScheduleDateHelper
import com.example.core.common.TimeProvider
import com.example.data.local.db.TaskOsDatabase
import com.example.data.repository.LocalCategoryRepository
import com.example.data.repository.LocalLedgerRepository
import com.example.data.repository.LocalTaskRepository
import com.example.domain.models.CompletionPolicy
import com.example.domain.models.MeasurementType
import com.example.domain.models.OccurrenceStatus
import com.example.domain.models.RecurrenceType
import com.example.domain.models.TaskPriority
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Milestone2UseCasesTest {

    private lateinit var db: TaskOsDatabase
    private lateinit var categoryRepo: LocalCategoryRepository
    private lateinit var taskRepo: LocalTaskRepository
    private lateinit var ledgerRepo: LocalLedgerRepository

    private lateinit var saveCategory: SaveCategoryUseCase
    private lateinit var archiveCategory: ArchiveCategoryUseCase
    private lateinit var restoreCategory: RestoreCategoryUseCase
    private lateinit var saveSection: SaveSectionUseCase
    private lateinit var reorderSections: ReorderSectionsUseCase
    private lateinit var archiveSection: ArchiveSectionUseCase

    private lateinit var saveTask: SaveTaskUseCase
    private lateinit var archiveTask: ArchiveTaskUseCase
    private lateinit var restoreTask: RestoreTaskUseCase
    private lateinit var updateTaskPriority: UpdateTaskPriorityUseCase
    private lateinit var filterAndSortTasks: FilterAndSortTasksUseCase
    private lateinit var buildDashboardSnapshot: BuildDashboardSnapshotUseCase

    private var fakeNow = 1_765_382_400_000L // 2025-12-10 ~16:00 UTC
    private val testTimeProvider = object : TimeProvider {
        override fun currentTimeMillis(): Long = fakeNow
        override fun currentTimeZoneId(): String = "UTC"
    }

    private val testDispatchers = object : AppDispatchers {
        override val io: CoroutineDispatcher = Dispatchers.Unconfined
        override val default: CoroutineDispatcher = Dispatchers.Unconfined
        override val main: CoroutineDispatcher = Dispatchers.Unconfined
    }

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = TaskOsDatabase.buildInMemory(context, allowMainThreadQueries = true)
        categoryRepo = LocalCategoryRepository(db.categoryDao(), testDispatchers, testTimeProvider, db)
        taskRepo = LocalTaskRepository(db, db.taskDao(), db.ledgerDao(), testDispatchers, testTimeProvider)
        ledgerRepo = LocalLedgerRepository(db.ledgerDao(), testDispatchers)

        saveCategory = SaveCategoryUseCase(categoryRepo, testTimeProvider)
        archiveCategory = ArchiveCategoryUseCase(categoryRepo)
        restoreCategory = RestoreCategoryUseCase(categoryRepo)
        saveSection = SaveSectionUseCase(categoryRepo, testTimeProvider)
        reorderSections = ReorderSectionsUseCase(categoryRepo)
        archiveSection = ArchiveSectionUseCase(categoryRepo)

        saveTask = SaveTaskUseCase(taskRepo, categoryRepo, testTimeProvider)
        archiveTask = ArchiveTaskUseCase(taskRepo)
        restoreTask = RestoreTaskUseCase(taskRepo)
        updateTaskPriority = UpdateTaskPriorityUseCase(taskRepo)
        filterAndSortTasks = FilterAndSortTasksUseCase()
        buildDashboardSnapshot = BuildDashboardSnapshotUseCase(testTimeProvider)
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `category CRUD validates empty and duplicate names and supports archive and restore`() = runTest {
        val emptyResult = saveCategory(name = "   ", description = "", color = 0xFF2B4CE0L, icon = "folder")
        assertTrue(emptyResult is DomainResult.ValidationError)

        val created = saveCategory(name = "Health", description = "Wellness", color = 0xFF0D9488L, icon = "heart")
        assertTrue(created is DomainResult.Success)
        val health = (created as DomainResult.Success).data

        val dupResult = saveCategory(name = "  health ", description = "", color = 0xFF2B4CE0L, icon = "folder")
        assertTrue(dupResult is DomainResult.ValidationError)

        val renamed = saveCategory(
            categoryId = health.id,
            name = "Fitness & Health",
            description = "Daily workouts",
            color = 0xFF059669L,
            icon = "fitness",
        )
        assertTrue(renamed is DomainResult.Success)
        assertEquals("Fitness & Health", categoryRepo.getCategoryById(health.id)?.name)

        archiveCategory(health.id)
        assertTrue(categoryRepo.observeActiveCategories().first().isEmpty())
        assertNotNull(categoryRepo.getCategoryById(health.id)?.archivedAt)

        // Duplicate check still catches archived category so accidental reuse is prevented
        val dupArchived = saveCategory(name = "fitness & health", description = "", color = 0xFF2B4CE0L, icon = "folder")
        assertTrue(dupArchived is DomainResult.ValidationError)

        restoreCategory(health.id)
        assertEquals(1, categoryRepo.observeActiveCategories().first().size)
        assertNull(categoryRepo.getCategoryById(health.id)?.archivedAt)
    }

    @Test
    fun `sections are optional and support create rename reorder and archive`() = runTest {
        val cat = (saveCategory(name = "Work", description = "", color = 0xFF2B4CE0L, icon = "work") as DomainResult.Success).data

        val sec1 = (saveSection(categoryId = cat.id, name = "Deep Work", nextSortOrder = 0) as DomainResult.Success).data
        val sec2 = (saveSection(categoryId = cat.id, name = "Admin", nextSortOrder = 1) as DomainResult.Success).data

        // Duplicate section name in same category is rejected
        val dupSec = saveSection(categoryId = cat.id, name = "deep work", nextSortOrder = 2)
        assertTrue(dupSec is DomainResult.ValidationError)

        // Reorder sec2 before sec1
        reorderSections(listOf(sec2, sec1))
        val ordered = categoryRepo.observeActiveSections(cat.id).first()
        assertEquals(listOf("Admin", "Deep Work"), ordered.map { it.name })

        // Rename sec2
        saveSection(categoryId = cat.id, sectionId = sec2.id, name = "Operations")
        assertEquals("Operations", categoryRepo.getSectionById(sec2.id)?.name)

        // Archive sec1
        archiveSection(sec1.id)
        val activeAfterArchive = categoryRepo.observeActiveSections(cat.id).first()
        assertEquals(1, activeAfterArchive.size)
        assertEquals("Operations", activeAfterArchive.first().name)
    }

    @Test
    fun `task creation validates inputs and never fakes completions or awards points`() = runTest {
        val cat = (saveCategory(name = "Study", description = "", color = 0xFF4F46E5L, icon = "book") as DomainResult.Success).data

        val missingTitle = saveTask(TaskDraft(title = "  ", categoryId = cat.id))
        assertTrue(missingTitle is DomainResult.ValidationError)
        assertTrue((missingTitle as DomainResult.ValidationError).errors.containsKey(TaskValidation.FIELD_TITLE))

        val missingCat = saveTask(TaskDraft(title = "Read", categoryId = ""))
        assertTrue(missingCat is DomainResult.ValidationError)
        assertTrue((missingCat as DomainResult.ValidationError).errors.containsKey(TaskValidation.FIELD_CATEGORY))

        val invalidQuantity = saveTask(
            TaskDraft(
                title = "Read pages",
                categoryId = cat.id,
                measurementType = MeasurementType.QUANTITY,
                measurementTargetInput = "0",
                measurementUnit = "",
            ),
        )
        assertTrue(invalidQuantity is DomainResult.ValidationError)
        val qErrors = (invalidQuantity as DomainResult.ValidationError).errors
        assertTrue(qErrors.containsKey(TaskValidation.FIELD_TARGET))
        assertTrue(qErrors.containsKey(TaskValidation.FIELD_UNIT))

        // Create one-time template WITHOUT scheduledDate -> 0 occurrences, 0 completions, 0 points
        val templateOnly = (
            saveTask(
                TaskDraft(
                    title = "Template Only Task",
                    categoryId = cat.id,
                    priority = TaskPriority.HIGH,
                    recurrenceType = RecurrenceType.NONE,
                ),
            ) as DomainResult.Success
            ).data
        assertEquals(0, taskRepo.getOccurrencesForTemplate(templateOnly.id).size)

        // Create template WITH scheduledDate and overnight window -> 1 occurrence, 0 completions, 0 points
        val todayIso = ScheduleDateHelper.todayIsoDate(fakeNow, "UTC")
        val scheduledTask = (
            saveTask(
                TaskDraft(
                    title = "Night Study",
                    categoryId = cat.id,
                    measurementType = MeasurementType.QUANTITY,
                    measurementTargetInput = "2",
                    measurementUnit = "hr",
                    completionPolicy = CompletionPolicy.PROPORTIONAL,
                    scheduledDate = todayIso,
                    scheduledStartTime = "22:00",
                    scheduledEndTime = "06:00",
                    timezoneId = "UTC",
                ),
            ) as DomainResult.Success
            ).data

        val occurrences = taskRepo.getOccurrencesForTemplate(scheduledTask.id)
        assertEquals(1, occurrences.size)
        val occ = occurrences.first()
        assertEquals(OccurrenceStatus.PENDING, occ.status)
        assertEquals("Night Study", occ.templateTitleSnapshot)
        assertTrue((occ.scheduledEndAt ?: 0L) > (occ.scheduledStartAt ?: 0L))
        assertNull(taskRepo.getCompletionForOccurrence(occ.id))
        assertEquals(0L, ledgerRepo.getTotalPoints())
    }

    @Test
    fun `editing and archiving template preserves historical occurrence snapshot`() = runTest {
        val cat = (saveCategory(name = "Habits", description = "", color = 0xFF0D9488L, icon = "star") as DomainResult.Success).data
        val todayIso = ScheduleDateHelper.todayIsoDate(fakeNow, "UTC")

        val created = (
            saveTask(
                TaskDraft(
                    title = "Morning Walk",
                    categoryId = cat.id,
                    scheduledDate = todayIso,
                    timezoneId = "UTC",
                ),
            ) as DomainResult.Success
            ).data

        // Edit template title -> historical occurrence snapshot must stay "Morning Walk"
        fakeNow += 5_000L
        val edited = saveTask(
            TaskDraft(
                templateId = created.id,
                title = "Evening Walk",
                categoryId = cat.id,
                priority = TaskPriority.CRITICAL,
                timezoneId = "UTC",
            ),
        )
        assertTrue(edited is DomainResult.Success)
        val occAfterEdit = taskRepo.getOccurrencesForTemplate(created.id).single()
        assertEquals("Morning Walk", occAfterEdit.templateTitleSnapshot)
        assertEquals("Evening Walk", taskRepo.getTemplateById(created.id)?.title)

        // Archive and restore template -> occurrence still intact
        archiveTask(created.id)
        assertTrue(taskRepo.observeActiveTemplates().first().isEmpty())
        assertEquals(1, taskRepo.observeArchivedTemplates().first().size)
        assertEquals(1, taskRepo.getOccurrencesForTemplate(created.id).size)

        restoreTask(created.id)
        assertEquals(1, taskRepo.observeActiveTemplates().first().size)
        assertTrue(taskRepo.observeArchivedTemplates().first().isEmpty())
    }

    @Test
    fun `filter sort and dashboard snapshot compute real counts including overdue`() = runTest {
        val work = (saveCategory(name = "Work", description = "", color = 0xFF2B4CE0L, icon = "work") as DomainResult.Success).data
        val home = (saveCategory(name = "Home", description = "", color = 0xFFB45309L, icon = "home") as DomainResult.Success).data

        val todayIso = ScheduleDateHelper.todayIsoDate(fakeNow, "UTC")
        val yesterdayIso = ScheduleDateHelper.todayIsoDate(fakeNow - 86_400_000L, "UTC")

        val t1 = (
            saveTask(
                TaskDraft(
                    title = "Alpha Report",
                    categoryId = work.id,
                    priority = TaskPriority.LOW,
                    scheduledDate = todayIso,
                    scheduledStartTime = "20:00",
                    scheduledEndTime = "23:00",
                    timezoneId = "UTC",
                ),
            ) as DomainResult.Success
            ).data
        fakeNow += 1_000L
        val t2 = (
            saveTask(
                TaskDraft(
                    title = "Beta Cleaning",
                    categoryId = home.id,
                    priority = TaskPriority.CRITICAL,
                    scheduledDate = yesterdayIso,
                    timezoneId = "UTC",
                ),
            ) as DomainResult.Success
            ).data

        val allTemplates = taskRepo.observeAllTemplates().first()
        val byPriority = filterAndSortTasks(
            templates = allTemplates,
            searchQuery = "",
            categoryId = null,
            priority = null,
            archiveFilter = TaskArchiveFilter.ACTIVE,
            sortOption = TaskSortOption.PRIORITY_DESC,
        )
        assertEquals(listOf(t2.id, t1.id), byPriority.map { it.id })

        val searchWork = filterAndSortTasks(
            templates = allTemplates,
            searchQuery = "alpha",
            categoryId = work.id,
            priority = TaskPriority.LOW,
            archiveFilter = TaskArchiveFilter.ACTIVE,
            sortOption = TaskSortOption.TITLE_ASC,
        )
        assertEquals(listOf(t1.id), searchWork.map { it.id })

        updateTaskPriority(t1.id, TaskPriority.HIGH)
        assertEquals(TaskPriority.HIGH, taskRepo.getTemplateById(t1.id)?.priority)

        val snapshot = buildDashboardSnapshot(
            categories = categoryRepo.observeAllCategories().first(),
            templates = taskRepo.observeAllTemplates().first(),
            occurrences = taskRepo.observeAllOccurrences().first(),
        )
        assertEquals(1, snapshot.todayOccurrences.size)
        assertEquals(0, snapshot.completedTodayOccurrences.size)
        assertEquals(1, snapshot.pendingTodayOccurrences.size)
        assertEquals(1, snapshot.overdueOccurrences.size)
        assertEquals(2, snapshot.activeCategoryCount)
        assertEquals(2, snapshot.activeTemplateCount)
    }
}
