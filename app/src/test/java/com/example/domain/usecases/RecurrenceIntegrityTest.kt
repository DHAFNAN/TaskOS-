package com.example.domain.usecases

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.core.common.AppDispatchers
import com.example.core.common.TimeProvider
import com.example.data.local.db.TaskOsDatabase
import com.example.data.repository.LocalCategoryRepository
import com.example.data.repository.LocalTaskRepository
import com.example.domain.engines.DefaultRecurrenceEngine
import com.example.domain.engines.RecurrenceEngine
import com.example.domain.models.OccurrenceStatus
import com.example.domain.models.RecurrenceType
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Instant

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class RecurrenceIntegrityTest {

    private lateinit var db: TaskOsDatabase
    private lateinit var categoryRepo: LocalCategoryRepository
    private lateinit var taskRepo: LocalTaskRepository
    private val recurrenceEngine = DefaultRecurrenceEngine()

    private lateinit var saveCategory: SaveCategoryUseCase
    private lateinit var saveTask: SaveTaskUseCase
    private lateinit var archiveTask: ArchiveTaskUseCase
    private lateinit var restoreTask: RestoreTaskUseCase
    private lateinit var generateMissingOccurrences: GenerateMissingOccurrencesUseCase

    private var fakeNow = Instant.parse("2026-01-05T10:00:00Z").toEpochMilli() // Monday 2026-01-05
    private val timeProvider = object : TimeProvider {
        override fun currentTimeMillis(): Long = fakeNow
        override fun currentTimeZoneId(): String = "UTC"
    }
    private val dispatchers = object : AppDispatchers {
        override val io: CoroutineDispatcher = Dispatchers.Unconfined
        override val default: CoroutineDispatcher = Dispatchers.Unconfined
        override val main: CoroutineDispatcher = Dispatchers.Unconfined
    }

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = TaskOsDatabase.buildInMemory(context, allowMainThreadQueries = true)
        categoryRepo = LocalCategoryRepository(db.categoryDao(), dispatchers, timeProvider, db)
        taskRepo = LocalTaskRepository(db, db.taskDao(), db.ledgerDao(), dispatchers, timeProvider)

        saveCategory = SaveCategoryUseCase(categoryRepo, timeProvider)
        saveTask = SaveTaskUseCase(taskRepo, categoryRepo, timeProvider, recurrenceEngine)
        archiveTask = ArchiveTaskUseCase(taskRepo, recurrenceEngine, timeProvider)
        restoreTask = RestoreTaskUseCase(taskRepo, recurrenceEngine, timeProvider)
        generateMissingOccurrences = GenerateMissingOccurrencesUseCase(taskRepo, recurrenceEngine, timeProvider)
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `creating daily task generates 30 occurrences and repeated runs produce zero duplicates`() = runTest {
        val cat = (saveCategory(name = "Habits", description = "", color = 0xFF0D9488L, icon = "star") as DomainResult.Success).data

        val created = (
            saveTask(
                TaskDraft(
                    title = "Hydrate",
                    categoryId = cat.id,
                    recurrenceType = RecurrenceType.DAILY,
                    recurrenceStartDate = "2026-01-05",
                    recurrenceIntervalInput = "1",
                    timezoneId = "UTC",
                ),
            ) as DomainResult.Success
            ).data

        val initial = taskRepo.getOccurrencesForTemplate(created.id)
        assertEquals(RecurrenceEngine.DEFAULT_HORIZON_DAYS, initial.size)
        assertEquals("2026-01-05", initial.first().scheduledDate)
        assertEquals("2026-02-03", initial.last().scheduledDate)

        // Repeated run on same day inserts 0 rows
        assertEquals(0, generateMissingOccurrences())
        assertEquals(0, generateMissingOccurrences(horizonDays = 30))
        assertEquals(30, taskRepo.getOccurrencesForTemplate(created.id).size)

        // App restart 10 days later extends horizon by exactly 10 new days
        fakeNow = Instant.parse("2026-01-15T10:00:00Z").toEpochMilli()
        val addedOnRestart = generateMissingOccurrences()
        assertEquals(10, addedOnRestart)
        val afterRestart = taskRepo.getOccurrencesForTemplate(created.id)
        assertEquals(40, afterRestart.size)
        assertEquals(40, afterRestart.map { it.scheduledDate }.toSet().size)
        assertEquals("2026-02-13", afterRestart.last().scheduledDate)
    }

    @Test
    fun `template edits reconcile future pending occurrences without altering completed or past occurrences`() = runTest {
        val cat = (saveCategory(name = "Fitness", description = "", color = 0xFF2B4CE0L, icon = "fitness") as DomainResult.Success).data

        // Mon/Wed/Fri weekly task starting 2026-01-05 (Mon)
        val created = (
            saveTask(
                TaskDraft(
                    title = "Strength Training",
                    categoryId = cat.id,
                    recurrenceType = RecurrenceType.WEEKLY,
                    recurrenceStartDate = "2026-01-05",
                    recurrenceDaysOfWeek = setOf(1, 3, 5),
                    scheduledStartTime = "07:00",
                    scheduledEndTime = "08:00",
                    timezoneId = "UTC",
                ),
            ) as DomainResult.Success
            ).data

        val initial = taskRepo.getOccurrencesForTemplate(created.id)
        // Mark 2026-01-05 (Mon) and 2026-01-07 (Wed) as COMPLETED
        val mon05 = initial.first { it.scheduledDate == "2026-01-05" }
        val wed07 = initial.first { it.scheduledDate == "2026-01-07" }
        taskRepo.updateOccurrence(mon05.copy(status = OccurrenceStatus.COMPLETED, completedAt = fakeNow))
        taskRepo.updateOccurrence(wed07.copy(status = OccurrenceStatus.COMPLETED, completedAt = fakeNow))

        // Advance clock to 2026-01-08 (Thu) and edit template: change title + switch days from Mon/Wed/Fri to Mon/Fri + time 18:00-19:00
        fakeNow = Instant.parse("2026-01-08T10:00:00Z").toEpochMilli()
        val editResult = saveTask(
            TaskDraft(
                templateId = created.id,
                title = "Evening Strength",
                categoryId = cat.id,
                recurrenceType = RecurrenceType.WEEKLY,
                recurrenceStartDate = "2026-01-05",
                recurrenceDaysOfWeek = setOf(1, 5),
                scheduledStartTime = "18:00",
                scheduledEndTime = "19:00",
                timezoneId = "UTC",
            ),
        )
        assertTrue(editResult is DomainResult.Success)

        val afterEdit = taskRepo.getOccurrencesForTemplate(created.id).associateBy { it.scheduledDate }
        // Historical COMPLETED occurrences preserve original snapshot & status
        assertEquals(OccurrenceStatus.COMPLETED, afterEdit["2026-01-05"]?.status)
        assertEquals("Strength Training", afterEdit["2026-01-05"]?.templateTitleSnapshot)
        assertEquals(OccurrenceStatus.COMPLETED, afterEdit["2026-01-07"]?.status)
        assertEquals("Strength Training", afterEdit["2026-01-07"]?.templateTitleSnapshot)

        // Future Wed 2026-01-14 was cancelled rather than deleted
        assertEquals(OccurrenceStatus.CANCELLED, afterEdit["2026-01-14"]?.status)

        // Future Fri 2026-01-09 stayed PENDING with updated snapshot & 18:00 window
        assertEquals(OccurrenceStatus.PENDING, afterEdit["2026-01-09"]?.status)
        assertEquals("Evening Strength", afterEdit["2026-01-09"]?.templateTitleSnapshot)
        assertEquals(
            Instant.parse("2026-01-09T18:00:00Z").toEpochMilli(),
            afterEdit["2026-01-09"]?.scheduledStartAt,
        )

        // Re-adding Wednesday later reactivates 2026-01-14 cleanly with zero duplicate rows
        saveTask(
            TaskDraft(
                templateId = created.id,
                title = "Evening Strength",
                categoryId = cat.id,
                recurrenceType = RecurrenceType.WEEKLY,
                recurrenceStartDate = "2026-01-05",
                recurrenceDaysOfWeek = setOf(1, 3, 5),
                scheduledStartTime = "18:00",
                scheduledEndTime = "19:00",
                timezoneId = "UTC",
            ),
        )
        val afterReactivate = taskRepo.getOccurrencesForTemplate(created.id)
        assertEquals(afterReactivate.size, afterReactivate.map { it.scheduledDate }.toSet().size)
        assertEquals(
            OccurrenceStatus.PENDING,
            afterReactivate.first { it.scheduledDate == "2026-01-14" }.status,
        )
    }

    @Test
    fun `archiving cancels future pending occurrences and restoring reactivates them without affecting completed history`() = runTest {
        val cat = (saveCategory(name = "Study", description = "", color = 0xFF4F46E5L, icon = "book") as DomainResult.Success).data
        val created = (
            saveTask(
                TaskDraft(
                    title = "Daily Reading",
                    categoryId = cat.id,
                    recurrenceType = RecurrenceType.DAILY,
                    recurrenceStartDate = "2026-01-05",
                    timezoneId = "UTC",
                ),
            ) as DomainResult.Success
            ).data

        val initial = taskRepo.getOccurrencesForTemplate(created.id)
        val day0 = initial.first { it.scheduledDate == "2026-01-05" }
        taskRepo.updateOccurrence(day0.copy(status = OccurrenceStatus.COMPLETED, completedAt = fakeNow))

        archiveTask(created.id)
        val afterArchive = taskRepo.getOccurrencesForTemplate(created.id).associateBy { it.scheduledDate }
        assertEquals(OccurrenceStatus.COMPLETED, afterArchive["2026-01-05"]?.status)
        assertEquals(OccurrenceStatus.CANCELLED, afterArchive["2026-01-06"]?.status)
        assertEquals(0, generateMissingOccurrences())

        restoreTask(created.id)
        val afterRestore = taskRepo.getOccurrencesForTemplate(created.id).associateBy { it.scheduledDate }
        assertEquals(OccurrenceStatus.COMPLETED, afterRestore["2026-01-05"]?.status)
        assertEquals(OccurrenceStatus.PENDING, afterRestore["2026-01-06"]?.status)
    }

    @Test
    fun `database transaction rolls back atomically on failure`() = runTest {
        val cat = (saveCategory(name = "Work", description = "", color = 0xFF2B4CE0L, icon = "work") as DomainResult.Success).data
        val tpl = (
            saveTask(
                TaskDraft(
                    title = "Standup",
                    categoryId = cat.id,
                    recurrenceType = RecurrenceType.DAILY,
                    recurrenceStartDate = "2026-01-05",
                    timezoneId = "UTC",
                ),
            ) as DomainResult.Success
            ).data

        val countBefore = taskRepo.getOccurrencesForTemplate(tpl.id).size
        assertEquals(30, countBefore)

        // Attempt atomic update with bogus category FK so transaction aborts mid-way
        val failed = runCatching {
            taskRepo.updateTemplateAndReconcileOccurrences(
                template = tpl.copy(categoryId = "non_existent_category", title = "Broken"),
                toUpdate = emptyList(),
                toInsert = listOf(
                    recurrenceEngine.buildOccurrence(
                        tpl,
                        java.time.LocalDate.of(2026, 3, 1),
                        fakeNow,
                    ),
                ),
            )
        }
        assertTrue(failed.isFailure)
        assertEquals("Standup", taskRepo.getTemplateById(tpl.id)?.title)
        assertEquals(30, taskRepo.getOccurrencesForTemplate(tpl.id).size)
    }

    @Test
    fun `rescheduling or clearing a future one-time task reconciles its occurrence and dashboard respects occurrence timezone`() = runTest {
        val cat = (saveCategory(name = "Travel", description = "", color = 0xFF0D9488L, icon = "star") as DomainResult.Success).data

        // 1. Create a future one-time task on 2026-01-10, reschedule to 2026-01-12, then clear to template-only
        val created = (
            saveTask(
                TaskDraft(
                    title = "Flight Check-In",
                    categoryId = cat.id,
                    recurrenceType = RecurrenceType.NONE,
                    scheduledDate = "2026-01-10",
                    timezoneId = "UTC",
                ),
            ) as DomainResult.Success
            ).data
        assertEquals(listOf("2026-01-10"), taskRepo.getOccurrencesForTemplate(created.id).map { it.scheduledDate })

        saveTask(
            TaskDraft(
                templateId = created.id,
                title = "Flight Check-In",
                categoryId = cat.id,
                recurrenceType = RecurrenceType.NONE,
                scheduledDate = "2026-01-12",
                timezoneId = "UTC",
            ),
        )
        val afterReschedule = taskRepo.getOccurrencesForTemplate(created.id).associateBy { it.scheduledDate }
        assertEquals(OccurrenceStatus.CANCELLED, afterReschedule["2026-01-10"]?.status)
        assertEquals(OccurrenceStatus.PENDING, afterReschedule["2026-01-12"]?.status)

        saveTask(
            TaskDraft(
                templateId = created.id,
                title = "Flight Check-In",
                categoryId = cat.id,
                recurrenceType = RecurrenceType.NONE,
                scheduledDate = "",
                timezoneId = "UTC",
            ),
        )
        val afterClear = taskRepo.getOccurrencesForTemplate(created.id).associateBy { it.scheduledDate }
        assertEquals(OccurrenceStatus.CANCELLED, afterClear["2026-01-12"]?.status)

        // 2. Timezone-isolated overdue check:
        // At 2026-01-06T01:00:00+09:00 (2026-01-05T16:00:00Z), Tokyo is Jan 6, while Los Angeles is still Jan 5 08:00 PST.
        val tokyoDeviceTime = object : TimeProvider {
            override fun currentTimeMillis(): Long = Instant.parse("2026-01-05T16:00:00Z").toEpochMilli()
            override fun currentTimeZoneId(): String = "Asia/Tokyo"
        }
        val laSaveTask = SaveTaskUseCase(taskRepo, categoryRepo, tokyoDeviceTime, recurrenceEngine)
        val laTask = (
            laSaveTask(
                TaskDraft(
                    title = "LA Untimed Task",
                    categoryId = cat.id,
                    recurrenceType = RecurrenceType.NONE,
                    scheduledDate = "2026-01-05",
                    timezoneId = "America/Los_Angeles",
                ),
            ) as DomainResult.Success
            ).data
        val laOcc = taskRepo.getOccurrencesForTemplate(laTask.id).single()
        val snapshot = BuildDashboardSnapshotUseCase(tokyoDeviceTime)(
            categories = listOf(cat),
            templates = listOf(laTask),
            occurrences = listOf(laOcc),
        )
        assertTrue(
            "2026-01-05 in America/Los_Angeles must not be marked overdue while it is still Jan 5 in LA",
            snapshot.overdueOccurrences.none { it.id == laOcc.id },
        )

        // 3. Explicit JSON null values in TaskOsConverters must not throw
        val converters = com.example.data.local.converter.TaskOsConverters()
        val reminder = converters.toReminderPreferences(
            """{"remindersEnabled":true,"defaultStartReminderMinutesBefore":15,"defaultDeadlineReminderMinutesBefore":30,"recurringReminderIntervalMinutes":null}""",
        )
        assertEquals(null, reminder.recurringReminderIntervalMinutes)
        val backup = converters.toBackupPreferences(
            """{"passwordEncryptionEnabled":false,"lastManualBackupUri":null}""",
        )
        assertEquals(null, backup.lastManualBackupUri)
    }
}
