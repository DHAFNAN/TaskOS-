package com.example.domain.usecases

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.core.common.AppDispatchers
import com.example.core.common.TimeProvider
import com.example.data.local.db.TaskOsDatabase
import com.example.data.repository.LocalLedgerRepository
import com.example.data.repository.LocalTaskRepository
import com.example.data.repository.LocalUserSettingsRepository
import com.example.domain.engines.DefaultCarryOverEngine
import com.example.domain.models.CarryOverOverride
import com.example.domain.models.CompletionPolicy
import com.example.domain.models.MeasurementType
import com.example.domain.models.OccurrenceStatus
import com.example.domain.models.RecurrenceConfiguration
import com.example.domain.models.RecurrenceType
import com.example.domain.models.TaskOccurrence
import com.example.domain.models.TaskPriority
import com.example.domain.models.TaskTemplate
import com.example.domain.models.UserSettings
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.test.StandardTestDispatcher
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
class ExecutionUseCasesTest {

    private lateinit var database: TaskOsDatabase
    private lateinit var taskRepository: LocalTaskRepository
    private lateinit var ledgerRepository: LocalLedgerRepository
    private lateinit var userSettingsRepository: LocalUserSettingsRepository

    private val dispatchers = object : AppDispatchers {
        override val main: CoroutineDispatcher = kotlinx.coroutines.Dispatchers.Unconfined
        override val io: CoroutineDispatcher = kotlinx.coroutines.Dispatchers.Unconfined
        override val default: CoroutineDispatcher = kotlinx.coroutines.Dispatchers.Unconfined
    }

    private var currentTime = 1_000_000L
    private val timeProvider = object : TimeProvider {
        override fun currentTimeMillis(): Long = currentTime
        override fun currentTimeZoneId(): String = "UTC"
    }

    private val carryOverEngine = DefaultCarryOverEngine()

    private lateinit var startTaskOccurrenceUseCase: StartTaskOccurrenceUseCase
    private lateinit var recordTaskProgressUseCase: RecordTaskProgressUseCase
    private lateinit var completeTaskOccurrenceUseCase: CompleteTaskOccurrenceUseCase
    private lateinit var undoTaskCompletionUseCase: UndoTaskCompletionUseCase
    private lateinit var processCarryOverUseCase: ProcessCarryOverUseCase

    @Before
    fun setUp() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = TaskOsDatabase.buildInMemory(context, allowMainThreadQueries = true)
        taskRepository = LocalTaskRepository(
            database = database,
            taskDao = database.taskDao(),
            ledgerDao = database.ledgerDao(),
            dispatchers = dispatchers,
            timeProvider = timeProvider,
        )
        ledgerRepository = LocalLedgerRepository(
            ledgerDao = database.ledgerDao(),
            dispatchers = dispatchers,
        )
        userSettingsRepository = LocalUserSettingsRepository(
            userSettingsDao = database.userSettingsDao(),
            dispatchers = dispatchers,
            timeProvider = timeProvider,
        )

        startTaskOccurrenceUseCase = StartTaskOccurrenceUseCase(taskRepository, timeProvider)
        recordTaskProgressUseCase = RecordTaskProgressUseCase(taskRepository, timeProvider)
        completeTaskOccurrenceUseCase = CompleteTaskOccurrenceUseCase(taskRepository, timeProvider)
        undoTaskCompletionUseCase = UndoTaskCompletionUseCase(taskRepository, timeProvider)
        processCarryOverUseCase = ProcessCarryOverUseCase(taskRepository, userSettingsRepository, carryOverEngine, timeProvider)

        database.openHelper.writableDatabase.execSQL(
            "INSERT INTO categories (id, name, description, color, icon, createdAt, updatedAt) VALUES ('cat_1', 'Health', '', 123, 'health', 100, 100)"
        )
    }

    @After
    fun tearDown() {
        database.close()
    }

    private suspend fun insertTemplate(
        id: String = "tpl_1",
        type: MeasurementType = MeasurementType.QUANTITY,
        target: Double? = 5.0,
        policy: CompletionPolicy = CompletionPolicy.STRICT,
        carryOverOverride: CarryOverOverride = CarryOverOverride.INHERIT_GLOBAL,
    ): TaskTemplate {
        val template = TaskTemplate(
            id = id,
            categoryId = "cat_1",
            title = "Test Task",
            priority = TaskPriority.HIGH,
            measurementType = type,
            measurementTarget = target,
            measurementUnit = if (type == MeasurementType.QUANTITY) "km" else null,
            completionPolicy = policy,
            timezoneId = "UTC",
            recurrenceType = RecurrenceType.NONE,
            recurrenceConfiguration = RecurrenceConfiguration(),
            carryOverOverride = carryOverOverride,
            createdAt = 1000L,
            updatedAt = 1000L,
        )
        taskRepository.createTemplate(template)
        return template
    }

    private suspend fun insertOccurrence(
        id: String = "occ_1",
        templateId: String = "tpl_1",
        scheduledDate: String = "2026-03-10",
        type: MeasurementType = MeasurementType.QUANTITY,
        target: Double? = 5.0,
        policy: CompletionPolicy = CompletionPolicy.STRICT,
        status: OccurrenceStatus = OccurrenceStatus.PENDING,
        actualStartedAt: Long? = null,
        measurementValue: Double? = null,
        createdAt: Long = currentTime,
    ): TaskOccurrence {
        val occ = TaskOccurrence(
            id = id,
            taskTemplateId = templateId,
            categoryId = "cat_1",
            templateTitleSnapshot = "Test Task",
            measurementTypeSnapshot = type,
            measurementTargetSnapshot = target,
            measurementUnitSnapshot = if (type == MeasurementType.QUANTITY) "km" else null,
            completionPolicySnapshot = policy,
            scheduledDate = scheduledDate,
            timezoneId = "UTC",
            status = status,
            actualStartedAt = actualStartedAt,
            measurementValue = measurementValue,
            createdAt = createdAt,
            updatedAt = createdAt,
        )
        taskRepository.createOccurrence(occ)
        return occ
    }

    @Test
    fun `start task updates status and preserves original actualStartedAt timestamp`() = runTest {
        insertTemplate()
        insertOccurrence(id = "occ_start", actualStartedAt = 500L)

        currentTime = 1500L
        val result = startTaskOccurrenceUseCase("occ_start")
        assertTrue(result is DomainResult.Success)
        val started = (result as DomainResult.Success).data
        assertEquals(OccurrenceStatus.IN_PROGRESS, started.status)
        assertEquals(500L, started.actualStartedAt) // preserved original

        val reloaded = taskRepository.getOccurrenceById("occ_start")
        assertEquals(500L, reloaded?.actualStartedAt)
        assertEquals(OccurrenceStatus.IN_PROGRESS, reloaded?.status)
    }

    @Test
    fun `quantity progress rejects negative and non-finite values`() = runTest {
        insertTemplate()
        insertOccurrence(id = "occ_qty")

        val negativeResult = recordTaskProgressUseCase("occ_qty", -2.0)
        assertTrue(negativeResult is DomainResult.ValidationError)

        val nanResult = recordTaskProgressUseCase("occ_qty", Double.NaN)
        assertTrue(nanResult is DomainResult.ValidationError)

        val infResult = recordTaskProgressUseCase("occ_qty", Double.POSITIVE_INFINITY)
        assertTrue(infResult is DomainResult.ValidationError)
    }

    @Test
    fun `multiple progress entries are preserved and total progress is calculated correctly`() = runTest {
        insertTemplate(target = 10.0)
        insertOccurrence(id = "occ_multi", target = 10.0)

        // Entry 1: 3.0 km
        currentTime = 2000L
        val res1 = recordTaskProgressUseCase("occ_multi", 3.0)
        assertTrue(res1 is DomainResult.Success)
        val occ1 = (res1 as DomainResult.Success).data
        assertEquals(3.0, occ1.measurementValue ?: 0.0, 0.001)
        assertEquals(OccurrenceStatus.PARTIAL, occ1.status)

        // Entry 2: 4.0 km
        currentTime = 3000L
        val res2 = recordTaskProgressUseCase("occ_multi", 4.0)
        assertTrue(res2 is DomainResult.Success)
        val occ2 = (res2 as DomainResult.Success).data
        assertEquals(7.0, occ2.measurementValue ?: 0.0, 0.001)
        assertEquals(OccurrenceStatus.PARTIAL, occ2.status)

        // Entry 3: 3.0 km -> reaches target 10.0
        currentTime = 4000L
        val res3 = recordTaskProgressUseCase("occ_multi", 3.0)
        assertTrue(res3 is DomainResult.Success)
        val occ3 = (res3 as DomainResult.Success).data
        assertEquals(10.0, occ3.measurementValue ?: 0.0, 0.001)
        assertEquals(OccurrenceStatus.COMPLETED, occ3.status)
        assertNotNull(occ3.completedAt)

        // Verify task_progress_logs table holds all 3 entries with audit trail
        val logs = taskRepository.getProgressLogsForOccurrence("occ_multi")
        assertEquals(3, logs.size)
        assertEquals(3.0, logs[0].measurementValue, 0.001)
        assertEquals(2000L, logs[0].loggedAt)
        assertEquals(4.0, logs[1].measurementValue, 0.001)
        assertEquals(3000L, logs[1].loggedAt)
        assertEquals(3.0, logs[2].measurementValue, 0.001)
        assertEquals(4000L, logs[2].loggedAt)

        // Completion record created
        val completion = taskRepository.getCompletionForOccurrence("occ_multi")
        assertNotNull(completion)
        assertEquals(10.0, completion?.measurementValue ?: 0.0, 0.001)
    }

    @Test
    fun `strict completion policy rejects completion below target while proportional allows partial completion`() = runTest {
        // Strict task
        insertTemplate(id = "tpl_strict", target = 5.0, policy = CompletionPolicy.STRICT)
        insertOccurrence(id = "occ_strict", templateId = "tpl_strict", target = 5.0, policy = CompletionPolicy.STRICT, measurementValue = 3.0)

        val strictFail = completeTaskOccurrenceUseCase("occ_strict")
        assertTrue(strictFail is DomainResult.ValidationError)

        // Proportional task
        insertTemplate(id = "tpl_prop", target = 5.0, policy = CompletionPolicy.PROPORTIONAL)
        insertOccurrence(id = "occ_prop", templateId = "tpl_prop", target = 5.0, policy = CompletionPolicy.PROPORTIONAL, measurementValue = 3.0)

        val propSuccess = completeTaskOccurrenceUseCase("occ_prop")
        assertTrue(propSuccess is DomainResult.Success)
        val completedProp = (propSuccess as DomainResult.Success).data
        assertEquals(OccurrenceStatus.COMPLETED, completedProp.status)
        assertEquals(3.0, completedProp.measurementValue ?: 0.0, 0.001)
    }

    @Test
    fun `undo completion removes completion record and restores partial progress state`() = runTest {
        insertTemplate(target = 10.0)
        insertOccurrence(id = "occ_undo", target = 10.0, measurementValue = 10.0, status = OccurrenceStatus.PENDING)
        completeTaskOccurrenceUseCase("occ_undo")

        assertNotNull(taskRepository.getCompletionForOccurrence("occ_undo"))

        currentTime = 5000L
        val undoRes = undoTaskCompletionUseCase("occ_undo")
        assertTrue(undoRes is DomainResult.Success)
        val restored = (undoRes as DomainResult.Success).data
        assertEquals(OccurrenceStatus.PARTIAL, restored.status)
        assertNull(restored.completedAt)

        // Completion record removed
        assertNull(taskRepository.getCompletionForOccurrence("occ_undo"))

        // Point ledger was not mutated
        assertEquals(0L, ledgerRepository.getTotalPoints())
    }

    @Test
    fun `carry-over engine respects per-task overrides and carries unfinished occurrence forward idempotently`() = runTest {
        // Run carryover for today 2026-03-10
        currentTime = java.time.LocalDate.of(2026, 3, 10).atStartOfDay().toEpochSecond(java.time.ZoneOffset.UTC) * 1000L
        val yesterdayMillis = currentTime - 3600_000L

        // Global carryover enabled
        userSettingsRepository.saveSettings(
            UserSettings(
                id = "default",
                defaultTimezone = "UTC",
                globalCarryOverEnabled = true,
                globalCarryOverExpirationHours = 48,
                createdAt = yesterdayMillis,
                updatedAt = yesterdayMillis,
            )
        )

        // Template 1: Inherit global (enabled)
        val tpl1 = insertTemplate(id = "tpl_carry_1", carryOverOverride = CarryOverOverride.INHERIT_GLOBAL)
        insertOccurrence(id = "occ_carry_1", templateId = tpl1.id, scheduledDate = "2026-03-09", status = OccurrenceStatus.PENDING, measurementValue = 2.0, createdAt = yesterdayMillis)

        // Template 2: Explicitly DISABLED
        val tpl2 = insertTemplate(id = "tpl_carry_2", carryOverOverride = CarryOverOverride.DISABLED)
        insertOccurrence(id = "occ_carry_2", templateId = tpl2.id, scheduledDate = "2026-03-09", status = OccurrenceStatus.PENDING, createdAt = yesterdayMillis)

        val carriedCount = processCarryOverUseCase()
        assertEquals(1, carriedCount)

        // Occ 1 was carried over
        val occ1Updated = taskRepository.getOccurrenceById("occ_carry_1")
        assertEquals(OccurrenceStatus.CARRIED_OVER, occ1Updated?.status)

        val tpl1Occurrences = taskRepository.getOccurrencesForTemplate(tpl1.id)
        val carriedItem = tpl1Occurrences.firstOrNull { it.isCarryOver }
        assertNotNull(carriedItem)
        assertEquals("2026-03-10", carriedItem?.scheduledDate)
        assertEquals("occ_carry_1", carriedItem?.originalOccurrenceId)
        assertEquals(2.0, carriedItem?.measurementValue ?: 0.0, 0.001) // partial progress preserved!

        // Occ 2 remained PENDING (disabled)
        val occ2Updated = taskRepository.getOccurrenceById("occ_carry_2")
        assertEquals(OccurrenceStatus.PENDING, occ2Updated?.status)

        // Repeated run generates 0 duplicates
        val secondRunCount = processCarryOverUseCase()
        assertEquals(0, secondRunCount)
    }

    @Test
    fun `progress rejects zero and execution rejects CANCELLED and CARRIED_OVER states`() = runTest {
        insertTemplate()
        insertOccurrence(id = "occ_zero", scheduledDate = "2026-03-10")
        assertTrue(recordTaskProgressUseCase("occ_zero", 0.0) is DomainResult.ValidationError)

        insertOccurrence(id = "occ_cancelled", scheduledDate = "2026-03-11", status = OccurrenceStatus.CANCELLED)
        assertTrue(startTaskOccurrenceUseCase("occ_cancelled") is DomainResult.ValidationError)
        assertTrue(recordTaskProgressUseCase("occ_cancelled", 1.0) is DomainResult.ValidationError)
        assertTrue(completeTaskOccurrenceUseCase("occ_cancelled") is DomainResult.ValidationError)

        insertOccurrence(id = "occ_carried", scheduledDate = "2026-03-12", status = OccurrenceStatus.CARRIED_OVER)
        assertTrue(startTaskOccurrenceUseCase("occ_carried") is DomainResult.ValidationError)
        assertTrue(recordTaskProgressUseCase("occ_carried", 1.0) is DomainResult.ValidationError)
        assertTrue(completeTaskOccurrenceUseCase("occ_carried") is DomainResult.ValidationError)
    }

    @Test
    fun `proportional partial completion records CompletionStatus PARTIAL and supports undo then re-complete`() = runTest {
        insertTemplate(id = "tpl_prop_status", target = 10.0, policy = CompletionPolicy.PROPORTIONAL)
        insertOccurrence(
            id = "occ_prop_status",
            templateId = "tpl_prop_status",
            target = 10.0,
            policy = CompletionPolicy.PROPORTIONAL,
            measurementValue = 4.0,
            status = OccurrenceStatus.PARTIAL,
        )

        val completeRes = completeTaskOccurrenceUseCase("occ_prop_status")
        assertTrue(completeRes is DomainResult.Success)
        val completion = taskRepository.getCompletionForOccurrence("occ_prop_status")
        assertNotNull(completion)
        assertEquals(com.example.domain.models.CompletionStatus.PARTIAL, completion?.completionStatus)
        assertEquals(4.0, completion?.measurementValue ?: 0.0, 0.001)

        // Undo then log more progress to full target and re-complete without constraint error
        assertTrue(undoTaskCompletionUseCase("occ_prop_status") is DomainResult.Success)
        assertNull(taskRepository.getCompletionForOccurrence("occ_prop_status"))

        val fullRes = recordTaskProgressUseCase("occ_prop_status", 6.0)
        assertTrue(fullRes is DomainResult.Success)
        val fullCompletion = taskRepository.getCompletionForOccurrence("occ_prop_status")
        assertNotNull(fullCompletion)
        assertEquals(com.example.domain.models.CompletionStatus.COMPLETED_SAME_DAY, fullCompletion?.completionStatus)
        assertEquals(10.0, fullCompletion?.measurementValue ?: 0.0, 0.001)
    }

    @Test
    fun `progress logs and partial occurrence measurement survive database close and reopen`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "m4_progress_persistence_check.db"
        val dbFile = context.getDatabasePath(dbName)
        if (dbFile.exists()) dbFile.delete()

        val persistentDb1 = androidx.room.Room.databaseBuilder(context, TaskOsDatabase::class.java, dbName)
            .addMigrations(*com.example.data.local.db.TaskOsDatabaseMigrations.ALL_MIGRATIONS)
            .addCallback(TaskOsDatabase.immutabilityCallback())
            .allowMainThreadQueries()
            .build()
        val repo1 = LocalTaskRepository(persistentDb1, persistentDb1.taskDao(), persistentDb1.ledgerDao(), dispatchers, timeProvider)
        persistentDb1.openHelper.writableDatabase.execSQL(
            "INSERT INTO categories (id, name, description, color, icon, createdAt, updatedAt) VALUES ('cat_p', 'Fitness', '', 123, 'run', 100, 100)"
        )
        repo1.createTemplate(
            TaskTemplate(
                id = "tpl_p",
                categoryId = "cat_p",
                title = "Drink Water",
                measurementType = MeasurementType.QUANTITY,
                measurementTarget = 8.0,
                measurementUnit = "glass",
                completionPolicy = CompletionPolicy.PROPORTIONAL,
                timezoneId = "UTC",
                recurrenceType = RecurrenceType.DAILY,
                recurrenceConfiguration = RecurrenceConfiguration(startDate = "2026-03-10"),
                createdAt = 1000L,
                updatedAt = 1000L,
            )
        )
        repo1.createOccurrence(
            TaskOccurrence(
                id = "occ_p",
                taskTemplateId = "tpl_p",
                categoryId = "cat_p",
                templateTitleSnapshot = "Drink Water",
                measurementTypeSnapshot = MeasurementType.QUANTITY,
                measurementTargetSnapshot = 8.0,
                measurementUnitSnapshot = "glass",
                completionPolicySnapshot = CompletionPolicy.PROPORTIONAL,
                scheduledDate = "2026-03-10",
                timezoneId = "UTC",
                status = OccurrenceStatus.PENDING,
                createdAt = 1000L,
                updatedAt = 1000L,
            )
        )
        val progressUseCase1 = RecordTaskProgressUseCase(repo1, timeProvider)
        currentTime = 2000L
        assertTrue(progressUseCase1("occ_p", 2.0) is DomainResult.Success)
        currentTime = 3000L
        assertTrue(progressUseCase1("occ_p", 3.0) is DomainResult.Success)
        persistentDb1.close()

        val persistentDb2 = androidx.room.Room.databaseBuilder(context, TaskOsDatabase::class.java, dbName)
            .addMigrations(*com.example.data.local.db.TaskOsDatabaseMigrations.ALL_MIGRATIONS)
            .addCallback(TaskOsDatabase.immutabilityCallback())
            .allowMainThreadQueries()
            .build()
        val repo2 = LocalTaskRepository(persistentDb2, persistentDb2.taskDao(), persistentDb2.ledgerDao(), dispatchers, timeProvider)
        val reloadedOcc = repo2.getOccurrenceById("occ_p")
        val reloadedLogs = repo2.getProgressLogsForOccurrence("occ_p")

        assertEquals(OccurrenceStatus.PARTIAL, reloadedOcc?.status)
        assertEquals(5.0, reloadedOcc?.measurementValue ?: 0.0, 0.001)
        assertEquals(2, reloadedLogs.size)
        assertEquals(2.0, reloadedLogs[0].measurementValue, 0.001)
        assertEquals(3.0, reloadedLogs[1].measurementValue, 0.001)

        persistentDb2.close()
        java.io.File(dbFile.path).delete()
    }

    @Test
    fun `M4 execution does not create M5 point transactions, streaks, ranks, or achievements`() = runTest {
        insertTemplate(id = "tpl_m5_guard", type = MeasurementType.YES_NO, target = null)
        insertOccurrence(id = "occ_m5_guard", templateId = "tpl_m5_guard", type = MeasurementType.YES_NO, target = null)

        assertTrue(startTaskOccurrenceUseCase("occ_m5_guard") is DomainResult.Success)
        assertTrue(completeTaskOccurrenceUseCase("occ_m5_guard") is DomainResult.Success)
        assertTrue(undoTaskCompletionUseCase("occ_m5_guard") is DomainResult.Success)

        assertEquals(0L, ledgerRepository.getTotalPoints())
        val sqlite = database.openHelper.readableDatabase
        listOf("point_transactions", "streak_records", "rank_progress", "achievements").forEach { table ->
            sqlite.query("SELECT COUNT(*) FROM $table").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals("Expected $table to remain empty during M4", 0L, cursor.getLong(0))
            }
        }
    }

    @Test
    fun `settings repository and SettingsViewModel validate and persist global carry-over settings`() = kotlinx.coroutines.runBlocking {
        val vm = com.example.features.settings.SettingsViewModel(userSettingsRepository, timeProvider)
        suspend fun awaitCondition(predicate: suspend () -> Boolean) {
            repeat(40) {
                org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
                if (predicate()) return
                kotlinx.coroutines.delay(25)
            }
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        }

        awaitCondition { !vm.uiState.value.isLoading }

        vm.setGlobalCarryOverEnabled(false)
        awaitCondition { !userSettingsRepository.getOrCreateDefaultSettings().globalCarryOverEnabled }
        assertEquals(false, userSettingsRepository.getOrCreateDefaultSettings().globalCarryOverEnabled)

        vm.onExpirationHoursInputChange("0")
        vm.saveExpirationHours()
        assertNotNull(vm.uiState.value.expirationHoursError)
        assertEquals(24, userSettingsRepository.getOrCreateDefaultSettings().globalCarryOverExpirationHours)

        vm.onExpirationHoursInputChange("36")
        vm.saveExpirationHours()
        awaitCondition { userSettingsRepository.getOrCreateDefaultSettings().globalCarryOverExpirationHours == 36 }
        assertNull(vm.uiState.value.expirationHoursError)
        assertEquals(36, userSettingsRepository.getOrCreateDefaultSettings().globalCarryOverExpirationHours)

        vm.setGlobalCarryOverDestinationPolicy(com.example.domain.models.CarryOverDestinationPolicy.NEXT_AVAILABLE_DAY)
        awaitCondition {
            userSettingsRepository.getOrCreateDefaultSettings().globalCarryOverDestinationPolicy ==
                com.example.domain.models.CarryOverDestinationPolicy.NEXT_AVAILABLE_DAY
        }
        assertEquals(
            com.example.domain.models.CarryOverDestinationPolicy.NEXT_AVAILABLE_DAY,
            userSettingsRepository.getOrCreateDefaultSettings().globalCarryOverDestinationPolicy,
        )
    }

    @Test
    fun `completion history preserves COMPLETED and UNDONE events across multiple cycles with strict idempotency`() = runTest {
        insertTemplate(id = "tpl_hist", type = MeasurementType.QUANTITY, target = 10.0, policy = CompletionPolicy.PROPORTIONAL)
        insertOccurrence(id = "occ_hist", templateId = "tpl_hist", type = MeasurementType.QUANTITY, target = 10.0, policy = CompletionPolicy.PROPORTIONAL)

        // Log partial progress then complete (partial completion)
        currentTime = 10_000L
        assertTrue(recordTaskProgressUseCase("occ_hist", 4.0) is DomainResult.Success)
        currentTime = 20_000L
        assertTrue(completeTaskOccurrenceUseCase("occ_hist") is DomainResult.Success)

        val firstCompletion = taskRepository.getCompletionForOccurrence("occ_hist")
        assertNotNull(firstCompletion)
        val eventsAfterFirstComplete = taskRepository.getCompletionEventsForOccurrence("occ_hist")
        assertEquals(1, eventsAfterFirstComplete.size)
        assertEquals(com.example.domain.models.CompletionEventType.COMPLETED, eventsAfterFirstComplete[0].eventType)
        assertEquals(firstCompletion?.id, eventsAfterFirstComplete[0].completionId)
        assertEquals(com.example.domain.models.CompletionStatus.PARTIAL, eventsAfterFirstComplete[0].completionStatus)
        assertEquals(4.0, eventsAfterFirstComplete[0].measurementValue ?: 0.0, 0.001)
        assertEquals(20_000L, eventsAfterFirstComplete[0].recordedAt)

        // Duplicate complete call on already-COMPLETED occurrence must NOT emit a duplicate event
        currentTime = 25_000L
        assertTrue(completeTaskOccurrenceUseCase("occ_hist") is DomainResult.Success)
        assertEquals(1, taskRepository.getCompletionEventsForOccurrence("occ_hist").size)

        // Undo completion -> active projection deleted, UNDONE event appended preserving original completion snapshot
        currentTime = 30_000L
        val undo1 = undoTaskCompletionUseCase("occ_hist")
        assertTrue(undo1 is DomainResult.Success)
        assertNull(taskRepository.getCompletionForOccurrence("occ_hist"))

        val eventsAfterUndo1 = taskRepository.getCompletionEventsForOccurrence("occ_hist")
        assertEquals(2, eventsAfterUndo1.size)
        assertEquals(com.example.domain.models.CompletionEventType.UNDONE, eventsAfterUndo1[1].eventType)
        assertEquals(firstCompletion?.id, eventsAfterUndo1[1].completionId)
        assertEquals(com.example.domain.models.CompletionStatus.PARTIAL, eventsAfterUndo1[1].completionStatus)
        assertEquals(4.0, eventsAfterUndo1[1].measurementValue ?: 0.0, 0.001)
        assertEquals(30_000L, eventsAfterUndo1[1].recordedAt)

        // Repeated undo on restored PARTIAL occurrence must be rejected and emit 0 duplicate events
        currentTime = 35_000L
        val repeatedUndo = undoTaskCompletionUseCase("occ_hist")
        assertTrue(repeatedUndo is DomainResult.ValidationError)
        assertEquals(2, taskRepository.getCompletionEventsForOccurrence("occ_hist").size)

        // Log remaining 6.0 -> auto-completes (2nd completion)
        currentTime = 40_000L
        assertTrue(recordTaskProgressUseCase("occ_hist", 6.0) is DomainResult.Success)
        val secondCompletion = taskRepository.getCompletionForOccurrence("occ_hist")
        assertNotNull(secondCompletion)
        assertTrue(secondCompletion?.id != firstCompletion?.id)

        // Undo 2nd completion and re-complete manually (3rd completion)
        currentTime = 50_000L
        assertTrue(undoTaskCompletionUseCase("occ_hist") is DomainResult.Success)
        currentTime = 60_000L
        assertTrue(completeTaskOccurrenceUseCase("occ_hist") is DomainResult.Success)

        val finalEvents = taskRepository.getCompletionEventsForOccurrence("occ_hist")
        assertEquals(
            listOf(
                com.example.domain.models.CompletionEventType.COMPLETED,
                com.example.domain.models.CompletionEventType.UNDONE,
                com.example.domain.models.CompletionEventType.COMPLETED,
                com.example.domain.models.CompletionEventType.UNDONE,
                com.example.domain.models.CompletionEventType.COMPLETED,
            ),
            finalEvents.map { it.eventType },
        )

        // Progress logs survived all undo/re-complete cycles
        val logs = taskRepository.getProgressLogsForOccurrence("occ_hist")
        assertEquals(2, logs.size)
        assertEquals(10.0, logs.sumOf { it.measurementValue }, 0.001)

        // Active completion projection remains strictly 1:1
        assertNotNull(taskRepository.getCompletionForOccurrence("occ_hist"))
        assertEquals(0L, ledgerRepository.getTotalPoints())
    }

    @Test
    fun `completion history and progress logs survive persistent database close and reopen`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "m4_completion_history_reopen.db"
        val dbFile = context.getDatabasePath(dbName)
        if (dbFile.exists()) dbFile.delete()

        val db1 = androidx.room.Room.databaseBuilder(context, TaskOsDatabase::class.java, dbName)
            .addMigrations(*com.example.data.local.db.TaskOsDatabaseMigrations.ALL_MIGRATIONS)
            .addCallback(TaskOsDatabase.immutabilityCallback())
            .allowMainThreadQueries()
            .build()
        val repo1 = LocalTaskRepository(db1, db1.taskDao(), db1.ledgerDao(), dispatchers, timeProvider)
        db1.openHelper.writableDatabase.execSQL(
            "INSERT INTO categories (id, name, description, color, icon, createdAt, updatedAt) VALUES ('cat_ch', 'Focus', '', 123, 'star', 100, 100)",
        )
        repo1.createTemplate(
            TaskTemplate(
                id = "tpl_ch",
                categoryId = "cat_ch",
                title = "Read",
                measurementType = MeasurementType.YES_NO,
                timezoneId = "UTC",
                recurrenceType = RecurrenceType.NONE,
                recurrenceConfiguration = RecurrenceConfiguration(startDate = "2026-03-10"),
                createdAt = 1000L,
                updatedAt = 1000L,
            ),
        )
        repo1.createOccurrence(
            TaskOccurrence(
                id = "occ_ch",
                taskTemplateId = "tpl_ch",
                categoryId = "cat_ch",
                templateTitleSnapshot = "Read",
                measurementTypeSnapshot = MeasurementType.YES_NO,
                scheduledDate = "2026-03-10",
                timezoneId = "UTC",
                status = OccurrenceStatus.PENDING,
                createdAt = 1000L,
                updatedAt = 1000L,
            ),
        )
        val completeUc = CompleteTaskOccurrenceUseCase(repo1, timeProvider)
        val undoUc = UndoTaskCompletionUseCase(repo1, timeProvider)
        currentTime = 2000L
        assertTrue(completeUc("occ_ch") is DomainResult.Success)
        currentTime = 3000L
        assertTrue(undoUc("occ_ch") is DomainResult.Success)
        // Repeated undo must fail cleanly
        assertTrue(undoUc("occ_ch") is DomainResult.ValidationError)
        db1.close()

        val db2 = androidx.room.Room.databaseBuilder(context, TaskOsDatabase::class.java, dbName)
            .addMigrations(*com.example.data.local.db.TaskOsDatabaseMigrations.ALL_MIGRATIONS)
            .addCallback(TaskOsDatabase.immutabilityCallback())
            .allowMainThreadQueries()
            .build()
        val repo2 = LocalTaskRepository(db2, db2.taskDao(), db2.ledgerDao(), dispatchers, timeProvider)
        val events = repo2.getCompletionEventsForOccurrence("occ_ch")
        assertEquals(
            listOf(
                com.example.domain.models.CompletionEventType.COMPLETED,
                com.example.domain.models.CompletionEventType.UNDONE,
            ),
            events.map { it.eventType },
        )
        assertNull(repo2.getCompletionForOccurrence("occ_ch"))
        db2.close()
        java.io.File(dbFile.path).delete()
    }
}

