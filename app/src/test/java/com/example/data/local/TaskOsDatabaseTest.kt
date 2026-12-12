package com.example.data.local

import android.content.Context
import android.database.sqlite.SQLiteConstraintException
import android.database.sqlite.SQLiteException
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.common.AppDispatchers
import com.example.core.common.TimeProvider
import com.example.core.di.DefaultAppContainer
import com.example.core.theme.ThemeMode
import com.example.data.local.db.TaskOsDatabase
import com.example.data.repository.LocalBackupMetadataRepository
import com.example.data.repository.LocalCategoryRepository
import com.example.data.repository.LocalGamificationRepository
import com.example.data.repository.LocalLedgerRepository
import com.example.data.repository.LocalTaskRepository
import com.example.data.repository.LocalUserSettingsRepository
import com.example.domain.models.Achievement
import com.example.domain.models.BackupDestinationType
import com.example.domain.models.BackupMetadata
import com.example.domain.models.BackupStatus
import com.example.domain.models.BackupType
import com.example.domain.models.Category
import com.example.domain.models.CategoryScoringConfig
import com.example.domain.models.CompletionPolicy
import com.example.domain.models.CompletionSource
import com.example.domain.models.CompletionStatus
import com.example.domain.models.DEFAULT_LOCAL_PROFILE_ID
import com.example.domain.models.GLOBAL_GAMIFICATION_SCOPE_ID
import com.example.domain.models.GamificationScopeType
import com.example.domain.models.MeasurementType
import com.example.domain.models.MeasurementUnit
import com.example.domain.models.OccurrenceStatus
import com.example.domain.models.PointTransaction
import com.example.domain.models.PointTransactionType
import com.example.domain.models.RankProgress
import com.example.domain.models.RecurrenceConfiguration
import com.example.domain.models.RecurrenceType
import com.example.domain.models.ScoringConfiguration
import com.example.domain.models.Section
import com.example.domain.models.StreakRecord
import com.example.domain.models.TaskCompletion
import com.example.domain.models.TaskOccurrence
import com.example.domain.models.TaskPriority
import com.example.domain.models.TaskTemplate
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class TaskOsDatabaseTest {

    private lateinit var context: Context
    private lateinit var db: TaskOsDatabase
    private lateinit var categoryRepo: LocalCategoryRepository
    private lateinit var taskRepo: LocalTaskRepository
    private lateinit var ledgerRepo: LocalLedgerRepository
    private lateinit var gamificationRepo: LocalGamificationRepository
    private lateinit var settingsRepo: LocalUserSettingsRepository
    private lateinit var backupRepo: LocalBackupMetadataRepository

    private var fakeNow = 1_765_000_000_000L
    private val testTimeProvider = object : TimeProvider {
        override fun currentTimeMillis(): Long = fakeNow
        override fun currentTimeZoneId(): String = "America/Los_Angeles"
    }

    private val testDispatchers = object : AppDispatchers {
        override val io: CoroutineDispatcher = Dispatchers.Unconfined
        override val default: CoroutineDispatcher = Dispatchers.Unconfined
        override val main: CoroutineDispatcher = Dispatchers.Unconfined
    }

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = TaskOsDatabase.buildInMemory(context, allowMainThreadQueries = true)
        categoryRepo = LocalCategoryRepository(db.categoryDao(), testDispatchers, testTimeProvider)
        taskRepo = LocalTaskRepository(db, db.taskDao(), db.ledgerDao(), testDispatchers, testTimeProvider)
        ledgerRepo = LocalLedgerRepository(db.ledgerDao(), testDispatchers)
        gamificationRepo = LocalGamificationRepository(db.gamificationDao(), testDispatchers)
        settingsRepo = LocalUserSettingsRepository(db.userSettingsDao(), testDispatchers, testTimeProvider)
        backupRepo = LocalBackupMetadataRepository(db.backupMetadataDao(), testDispatchers)
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `database creation seeds built-in units and default settings`() = runTest {
        taskRepo.ensureBuiltInMeasurementUnits()
        val units = taskRepo.observeMeasurementUnits().first()
        assertEquals(6, units.size)
        assertTrue(units.any { it.name == "Litre" && it.symbol == "L" && it.isBuiltIn })

        val settings = settingsRepo.getOrCreateDefaultSettings()
        assertEquals(ThemeMode.SYSTEM, settings.themePreference)
        assertEquals("America/Los_Angeles", settings.defaultTimezone)
        assertTrue(settings.automaticBackupPreferences.autoLocalBackupEnabled)
        assertEquals(7, settings.automaticBackupPreferences.retentionCount)
    }

    @Test
    fun `category section and multiple task templates persist and relate cleanly`() = runTest {
        val health = sampleCategory(id = "cat_health", name = "Health & Fitness")
        categoryRepo.createCategory(health)

        val morningSection = Section(
            id = "sec_morning",
            categoryId = health.id,
            name = "Morning Routine",
            sortOrder = 1,
            createdAt = fakeNow,
            updatedAt = fakeNow,
        )
        categoryRepo.createSection(morningSection)

        val scoringOverride = CategoryScoringConfig(
            categoryId = health.id,
            scoringConfiguration = ScoringConfiguration(onTimePoints = 150, lateCompletionPoints = 90),
            updatedAt = fakeNow,
        )
        categoryRepo.upsertCategoryScoringConfig(scoringOverride)

        val waterTask = sampleTemplate(
            id = "tpl_water",
            categoryId = health.id,
            sectionId = morningSection.id,
            title = "Drink 5 litres of water",
            measurementType = MeasurementType.QUANTITY,
            measurementTarget = 5.0,
            measurementUnit = "L",
            completionPolicy = CompletionPolicy.PROPORTIONAL,
        )
        val runTask = sampleTemplate(
            id = "tpl_run",
            categoryId = health.id,
            sectionId = morningSection.id,
            title = "Run 2 kilometres",
            measurementType = MeasurementType.QUANTITY,
            measurementTarget = 2.0,
            measurementUnit = "km",
            completionPolicy = CompletionPolicy.STRICT,
        )

        taskRepo.createTemplate(waterTask)
        taskRepo.createTemplate(runTask)

        val templates = taskRepo.observeActiveTemplatesByCategory(health.id).first()
        assertEquals(2, templates.size)
        assertEquals(150, categoryRepo.getCategoryScoringConfig(health.id)?.scoringConfiguration?.onTimePoints)
        assertEquals(1, categoryRepo.observeActiveSections(health.id).first().size)
    }

    @Test
    fun `foreign key constraint rejects task template with missing category`() = runTest {
        val orphanTemplate = sampleTemplate(id = "tpl_orphan", categoryId = "missing_category")
        try {
            taskRepo.createTemplate(orphanTemplate)
            fail("Expected SQLiteConstraintException for missing categoryId FK")
        } catch (expected: SQLiteConstraintException) {
            assertNotNull(expected.message)
        }
    }

    @Test
    fun `unique occurrence constraint blocks duplicate primary slots while allowing carry-over slot`() = runTest {
        val cat = sampleCategory("cat_study", "Study")
        categoryRepo.createCategory(cat)
        val tpl = sampleTemplate("tpl_read", cat.id, title = "Read 20 pages")
        taskRepo.createTemplate(tpl)

        val day1Occ = sampleOccurrence(
            id = "occ_day1",
            template = tpl,
            scheduledDate = "2026-12-10",
        )
        taskRepo.createOccurrence(day1Occ)

        val duplicatePrimary = sampleOccurrence(
            id = "occ_day1_dup",
            template = tpl,
            scheduledDate = "2026-12-10",
        )
        try {
            taskRepo.createOccurrence(duplicatePrimary)
            fail("Expected SQLiteConstraintException on duplicate primary occurrence")
        } catch (expected: SQLiteConstraintException) {
            assertNotNull(expected.message)
        }

        // Today's primary occurrence + yesterday's carried-over occurrence can coexist on 2026-12-11
        val day2Primary = sampleOccurrence(
            id = "occ_day2",
            template = tpl,
            scheduledDate = "2026-12-11",
        )
        val carriedOverFromDay1 = sampleOccurrence(
            id = "occ_day1_carry",
            template = tpl,
            scheduledDate = "2026-12-11",
            isCarryOver = true,
            originalOccurrenceId = day1Occ.id,
        )
        taskRepo.createOccurrence(day2Primary)
        taskRepo.createOccurrence(carriedOverFromDay1)

        // Duplicate carry-over for the same originalOccurrenceId on the same date must fail
        val duplicateCarryOver = sampleOccurrence(
            id = "occ_day1_carry_dup",
            template = tpl,
            scheduledDate = "2026-12-11",
            isCarryOver = true,
            originalOccurrenceId = day1Occ.id,
        )
        try {
            taskRepo.createOccurrence(duplicateCarryOver)
            fail("Expected SQLiteConstraintException on duplicate carry-over slot")
        } catch (expected: SQLiteConstraintException) {
            assertNotNull(expected.message)
        }

        assertEquals(3, taskRepo.getOccurrencesForTemplate(tpl.id).size)
    }

    @Test
    fun `duplicate completion and duplicate idempotencyKey point transactions are rejected`() = runTest {
        val cat = sampleCategory("cat_work", "Deep Work")
        categoryRepo.createCategory(cat)
        val tpl = sampleTemplate("tpl_focus", cat.id, title = "Focus block")
        taskRepo.createTemplate(tpl)
        val occ = sampleOccurrence("occ_focus_1", tpl, "2026-12-10")
        taskRepo.createOccurrence(occ)

        val completion = TaskCompletion(
            id = "comp_1",
            occurrenceId = occ.id,
            completionStatus = CompletionStatus.COMPLETED_ON_TIME,
            actualStartedAt = fakeNow,
            completedAt = fakeNow + 60_000L,
            measurementValue = 1.0,
            completionSource = CompletionSource.USER_MANUAL,
            createdAt = fakeNow + 60_000L,
        )
        val tx = PointTransaction(
            id = "tx_1",
            localProfileId = DEFAULT_LOCAL_PROFILE_ID,
            occurrenceId = occ.id,
            transactionType = PointTransactionType.TASK_COMPLETION,
            points = 100,
            reason = "Completed within window",
            idempotencyKey = "completion:${occ.id}",
            createdAt = fakeNow + 60_000L,
        )

        taskRepo.recordCompletionAndLedgerAtomic(
            updatedOccurrence = occ.copy(status = OccurrenceStatus.COMPLETED, completedAt = fakeNow + 60_000L),
            completion = completion,
            pointTransaction = tx,
        )

        // Duplicate completion for same occurrenceId must fail
        try {
            db.taskDao().insertCompletion(
                com.example.data.local.entity.TaskCompletionEntity(
                    id = "comp_2",
                    occurrenceId = occ.id,
                    completionStatus = CompletionStatus.COMPLETED_ON_TIME,
                    actualStartedAt = fakeNow,
                    completedAt = fakeNow + 70_000L,
                    measurementValue = 1.0,
                    completionSource = CompletionSource.QUICK_ACTION,
                    createdAt = fakeNow + 70_000L,
                ),
            )
            fail("Expected SQLiteConstraintException for duplicate occurrence completion")
        } catch (expected: SQLiteConstraintException) {
            assertNotNull(expected.message)
        }

        // Duplicate point transaction with same idempotencyKey must fail
        try {
            ledgerRepo.appendTransaction(
                tx.copy(id = "tx_2", points = 200),
            )
            fail("Expected SQLiteConstraintException for duplicate idempotencyKey")
        } catch (expected: SQLiteConstraintException) {
            assertNotNull(expected.message)
        }

        assertEquals(100L, ledgerRepo.getTotalPoints())
    }

    @Test
    fun `historical occurrences and points survive template edits and archival`() = runTest {
        val cat = sampleCategory("cat_habit", "Habits")
        categoryRepo.createCategory(cat)
        val tpl = sampleTemplate("tpl_meditate", cat.id, title = "Meditate 10 min")
        taskRepo.createTemplate(tpl)

        val occ = sampleOccurrence("occ_med_1", tpl, "2026-12-09")
        taskRepo.createOccurrence(occ)

        taskRepo.recordCompletionAndLedgerAtomic(
            updatedOccurrence = occ.copy(status = OccurrenceStatus.COMPLETED, completedAt = fakeNow),
            completion = TaskCompletion(
                id = "comp_med_1",
                occurrenceId = occ.id,
                completionStatus = CompletionStatus.COMPLETED_ON_TIME,
                completedAt = fakeNow,
                measurementValue = 1.0,
                createdAt = fakeNow,
            ),
            pointTransaction = PointTransaction(
                id = "tx_med_1",
                occurrenceId = occ.id,
                transactionType = PointTransactionType.TASK_COMPLETION,
                points = 100,
                reason = "Completed meditation",
                idempotencyKey = "completion:${occ.id}",
                createdAt = fakeNow,
            ),
        )

        // Edit template title & archive it
        taskRepo.updateTemplate(tpl.copy(title = "Meditate 20 min", updatedAt = fakeNow + 10_000L))
        taskRepo.archiveTemplate(tpl.id)
        categoryRepo.archiveCategory(cat.id)

        // Active queries exclude archived items
        assertTrue(taskRepo.observeActiveTemplates().first().isEmpty())
        assertTrue(categoryRepo.observeActiveCategories().first().isEmpty())

        // Historical occurrence snapshot, completion, and points remain intact
        val preservedOcc = taskRepo.getOccurrenceById(occ.id)
        assertEquals("Meditate 10 min", preservedOcc?.templateTitleSnapshot)
        assertNotNull(taskRepo.getCompletionForOccurrence(occ.id))
        assertEquals(100L, ledgerRepo.getTotalPoints())

        // Hard-deleting a template with historical occurrences is blocked by RESTRICT
        try {
            db.taskDao().deleteTemplateById(tpl.id)
            fail("Expected SQLiteConstraintException preventing cascade deletion of history")
        } catch (expected: SQLiteConstraintException) {
            assertNotNull(expected.message)
        }
    }

    @Test
    fun `transaction rollback restores occurrence and completion if ledger insert fails`() = runTest {
        val cat = sampleCategory("cat_ops", "Ops")
        categoryRepo.createCategory(cat)
        val tpl = sampleTemplate("tpl_ops", cat.id, title = "Nightly check")
        taskRepo.createTemplate(tpl)

        val occ1 = sampleOccurrence("occ_1", tpl, "2026-12-09")
        val occ2 = sampleOccurrence("occ_2", tpl, "2026-12-10")
        taskRepo.createOccurrence(occ1)
        taskRepo.createOccurrence(occ2)

        val sharedIdempotencyKey = "duplicate_key_test"
        ledgerRepo.appendTransaction(
            PointTransaction(
                id = "tx_existing",
                occurrenceId = occ1.id,
                transactionType = PointTransactionType.TASK_COMPLETION,
                points = 50,
                reason = "Initial tx",
                idempotencyKey = sharedIdempotencyKey,
                createdAt = fakeNow,
            ),
        )

        // Attempt atomic update on occ2 with conflicting idempotencyKey
        try {
            taskRepo.recordCompletionAndLedgerAtomic(
                updatedOccurrence = occ2.copy(
                    status = OccurrenceStatus.COMPLETED,
                    completedAt = fakeNow + 1000L,
                ),
                completion = TaskCompletion(
                    id = "comp_occ2",
                    occurrenceId = occ2.id,
                    completionStatus = CompletionStatus.COMPLETED_ON_TIME,
                    completedAt = fakeNow + 1000L,
                    measurementValue = 1.0,
                    createdAt = fakeNow + 1000L,
                ),
                pointTransaction = PointTransaction(
                    id = "tx_conflicting",
                    occurrenceId = occ2.id,
                    transactionType = PointTransactionType.TASK_COMPLETION,
                    points = 100,
                    reason = "Should rollback",
                    idempotencyKey = sharedIdempotencyKey,
                    createdAt = fakeNow + 1000L,
                ),
            )
            fail("Expected SQLiteConstraintException to trigger rollback")
        } catch (expected: SQLiteConstraintException) {
            assertNotNull(expected.message)
        }

        // Verify occ2 was rolled back to PENDING and completion was NOT inserted
        assertEquals(OccurrenceStatus.PENDING, taskRepo.getOccurrenceById(occ2.id)?.status)
        assertNull(taskRepo.getCompletionForOccurrence(occ2.id))
        assertEquals(50L, ledgerRepo.getTotalPoints())
    }

    @Test
    fun `direct SQL UPDATE and DELETE on point_transactions are rejected by SQLite triggers while INSERT remains supported`() = runTest {
        val cat = sampleCategory("cat_ledger", "Ledger Audit")
        categoryRepo.createCategory(cat)
        val tpl = sampleTemplate("tpl_ledger", cat.id, title = "Audit Task")
        taskRepo.createTemplate(tpl)
        val occ = sampleOccurrence("occ_ledger_1", tpl, "2026-12-10")
        taskRepo.createOccurrence(occ)

        // INSERT via repository and direct SQL must succeed
        ledgerRepo.appendTransaction(
            PointTransaction(
                id = "tx_audit_1",
                occurrenceId = occ.id,
                transactionType = PointTransactionType.TASK_COMPLETION,
                points = 100,
                reason = "Completed on time",
                idempotencyKey = "audit:1",
                createdAt = fakeNow,
            ),
        )

        val writableDb = db.openHelper.writableDatabase
        writableDb.execSQL(
            """
            INSERT INTO point_transactions (id, localProfileId, occurrenceId, transactionType, points, reason, idempotencyKey, createdAt)
            VALUES ('tx_audit_2', 'local_default', '${occ.id}', 'STREAK_BONUS', 25, 'Direct SQL insert', 'audit:2', $fakeNow)
            """.trimIndent(),
        )
        assertEquals(125L, ledgerRepo.getTotalPoints())

        // Direct SQL UPDATE must fail via trigger
        try {
            writableDb.execSQL("UPDATE point_transactions SET points = 9999 WHERE id = 'tx_audit_1'")
            fail("Expected SQLiteException when updating immutable point_transactions row")
        } catch (expected: SQLiteException) {
            assertTrue(expected.message?.contains("immutable") == true)
        }

        // Direct SQL DELETE must fail via trigger
        try {
            writableDb.execSQL("DELETE FROM point_transactions WHERE id = 'tx_audit_1'")
            fail("Expected SQLiteException when deleting immutable point_transactions row")
        } catch (expected: SQLiteException) {
            assertTrue(expected.message?.contains("immutable") == true)
        }

        // Verify original rows and total points are untouched
        assertEquals(100, db.ledgerDao().getTransactionById("tx_audit_1")?.points)
        assertEquals(125L, ledgerRepo.getTotalPoints())
    }

    @Test
    fun `direct SQL UPDATE and DELETE on task_completion_events are rejected by triggers and parent delete is blocked`() = runTest {
        val cat = sampleCategory("cat_evt", "Events")
        categoryRepo.createCategory(cat)
        val tpl = sampleTemplate("tpl_evt", cat.id, title = "Event Audit Task")
        taskRepo.createTemplate(tpl)
        val occ = sampleOccurrence("occ_evt_1", tpl, "2026-12-10")
        taskRepo.createOccurrence(occ)

        taskRepo.recordCompletionAndLedgerAtomic(
            updatedOccurrence = occ.copy(status = OccurrenceStatus.COMPLETED, completedAt = fakeNow),
            completion = TaskCompletion(
                id = "comp_evt_1",
                occurrenceId = occ.id,
                completionStatus = CompletionStatus.COMPLETED_ON_TIME,
                completedAt = fakeNow,
                measurementValue = 1.0,
                createdAt = fakeNow,
            ),
            pointTransaction = null,
        )

        val writableDb = db.openHelper.writableDatabase
        try {
            writableDb.execSQL("UPDATE task_completion_events SET eventType = 'UNDONE' WHERE occurrenceId = '${occ.id}'")
            fail("Expected SQLiteException when updating immutable task_completion_events row")
        } catch (expected: SQLiteException) {
            assertTrue(expected.message?.contains("immutable") == true)
        }

        try {
            writableDb.execSQL("DELETE FROM task_completion_events WHERE occurrenceId = '${occ.id}'")
            fail("Expected SQLiteException when deleting immutable task_completion_events row")
        } catch (expected: SQLiteException) {
            assertTrue(expected.message?.contains("immutable") == true)
        }

        // Deleting parent occurrence while completion events exist must fail via ForeignKey.RESTRICT
        try {
            db.taskDao().deleteOccurrenceById(occ.id)
            fail("Expected SQLiteConstraintException blocking occurrence deletion with completion events")
        } catch (expected: SQLiteConstraintException) {
            assertNotNull(expected.message)
        }
    }

    @Test
    fun `persistent database attaches immutability triggers on open without breaking atomic transactions`() = runTest {
        val dbFile = File(context.filesDir, "test_ledger_triggers_persistent.db")
        if (dbFile.exists()) dbFile.delete()

        val persistentDb = Room.databaseBuilder(context, TaskOsDatabase::class.java, dbFile.name)
            .addCallback(TaskOsDatabase.immutabilityCallback())
            .allowMainThreadQueries()
            .build()

        val catRepo = LocalCategoryRepository(persistentDb.categoryDao(), testDispatchers, testTimeProvider)
        val tRepo = LocalTaskRepository(persistentDb, persistentDb.taskDao(), persistentDb.ledgerDao(), testDispatchers, testTimeProvider)
        val lRepo = LocalLedgerRepository(persistentDb.ledgerDao(), testDispatchers)

        val cat = sampleCategory("cat_p", "Persistent")
        catRepo.createCategory(cat)
        val tpl = sampleTemplate("tpl_p", cat.id, title = "Persistent Task")
        tRepo.createTemplate(tpl)
        val occ = sampleOccurrence("occ_p1", tpl, "2026-12-10")
        tRepo.createOccurrence(occ)

        tRepo.recordCompletionAndLedgerAtomic(
            updatedOccurrence = occ.copy(status = OccurrenceStatus.COMPLETED, completedAt = fakeNow),
            completion = TaskCompletion(
                id = "comp_p1",
                occurrenceId = occ.id,
                completionStatus = CompletionStatus.COMPLETED_ON_TIME,
                completedAt = fakeNow,
                measurementValue = 1.0,
                createdAt = fakeNow,
            ),
            pointTransaction = PointTransaction(
                id = "tx_p1",
                occurrenceId = occ.id,
                transactionType = PointTransactionType.TASK_COMPLETION,
                points = 100,
                reason = "Atomic insert",
                idempotencyKey = "persistent:1",
                createdAt = fakeNow,
            ),
        )
        persistentDb.close()

        // Reopen existing DB and confirm onOpen ensures triggers stay enforced
        val reopenedDb = Room.databaseBuilder(context, TaskOsDatabase::class.java, dbFile.name)
            .addCallback(TaskOsDatabase.immutabilityCallback())
            .allowMainThreadQueries()
            .build()

        try {
            reopenedDb.openHelper.writableDatabase.execSQL(
                "UPDATE point_transactions SET reason = 'Tampered' WHERE id = 'tx_p1'",
            )
            fail("Expected SQLiteException on UPDATE after reopen")
        } catch (expected: SQLiteException) {
            assertTrue(expected.message?.contains("immutable") == true)
        }

        try {
            reopenedDb.openHelper.writableDatabase.execSQL(
                "DELETE FROM point_transactions",
            )
            fail("Expected SQLiteException on DELETE after reopen")
        } catch (expected: SQLiteException) {
            assertTrue(expected.message?.contains("immutable") == true)
        }

        assertEquals(100L, reopenedDb.ledgerDao().getTotalPoints(DEFAULT_LOCAL_PROFILE_ID))
        reopenedDb.close()
        dbFile.delete()
    }

    @Test
    fun `gamification records custom units and backup metadata persist offline across restart`() = runTest {
        val dbFile = File(context.filesDir, "test_offline_restart.db")
        if (dbFile.exists()) dbFile.delete()

        val diskDb1 = Room.databaseBuilder(context, TaskOsDatabase::class.java, dbFile.name)
            .allowMainThreadQueries()
            .build()
        val settings1 = LocalUserSettingsRepository(diskDb1.userSettingsDao(), testDispatchers, testTimeProvider)
        val task1 = LocalTaskRepository(diskDb1, diskDb1.taskDao(), diskDb1.ledgerDao(), testDispatchers, testTimeProvider)
        val gamification1 = LocalGamificationRepository(diskDb1.gamificationDao(), testDispatchers)
        val backup1 = LocalBackupMetadataRepository(diskDb1.backupMetadataDao(), testDispatchers)

        settings1.updateThemeMode(ThemeMode.DARK)
        task1.createMeasurementUnit(
            MeasurementUnit(
                id = "unit_custom_chapter",
                name = "Chapter",
                symbol = "ch",
                measurementType = MeasurementType.QUANTITY,
                isBuiltIn = false,
                createdAt = fakeNow,
            ),
        )
        gamification1.upsertStreakRecord(
            StreakRecord(
                id = "streak_global",
                scopeType = GamificationScopeType.OVERALL,
                scopeId = GLOBAL_GAMIFICATION_SCOPE_ID,
                currentStreak = 12,
                longestStreak = 20,
                lastEvaluatedDate = "2026-12-10",
                updatedAt = fakeNow,
            ),
        )
        gamification1.upsertRankProgress(
            RankProgress(
                id = "rank_global",
                scopeType = GamificationScopeType.OVERALL,
                scopeId = GLOBAL_GAMIFICATION_SCOPE_ID,
                totalPoints = 1450L,
                rankLevel = 4,
                rankTitle = "Architect",
                updatedAt = fakeNow,
            ),
        )
        gamification1.upsertAchievement(
            Achievement(
                id = "ach_first_streak",
                code = "STREAK_7",
                title = "7-Day Consistency",
                description = "Complete scheduled tasks for 7 occurrences",
                scopeType = GamificationScopeType.OVERALL,
                targetValue = 7,
                currentProgress = 7,
                isUnlocked = true,
                unlockedAt = fakeNow,
                createdAt = fakeNow,
                updatedAt = fakeNow,
            ),
        )
        backup1.insertMetadata(
            BackupMetadata(
                id = "bak_1",
                backupType = BackupType.AUTOMATIC,
                destinationType = BackupDestinationType.LOCAL_APP,
                fileName = "taskos_20261210.taskosbak",
                formatVersion = 1,
                sizeBytes = 24_576L,
                checksumSha256 = "abc123",
                isEncrypted = true,
                status = BackupStatus.SUCCESS,
                createdAt = fakeNow,
            ),
        )
        diskDb1.close()

        // Reopen DB from disk (simulating offline app restart)
        val diskDb2 = Room.databaseBuilder(context, TaskOsDatabase::class.java, dbFile.name)
            .allowMainThreadQueries()
            .build()
        val settings2 = LocalUserSettingsRepository(diskDb2.userSettingsDao(), testDispatchers, testTimeProvider)
        val task2 = LocalTaskRepository(diskDb2, diskDb2.taskDao(), diskDb2.ledgerDao(), testDispatchers, testTimeProvider)
        val gamification2 = LocalGamificationRepository(diskDb2.gamificationDao(), testDispatchers)
        val backup2 = LocalBackupMetadataRepository(diskDb2.backupMetadataDao(), testDispatchers)

        assertEquals(ThemeMode.DARK, settings2.getOrCreateDefaultSettings().themePreference)
        assertEquals("ch", task2.getMeasurementUnitById("unit_custom_chapter")?.symbol)
        assertEquals(12, gamification2.getStreakRecord(GamificationScopeType.OVERALL, GLOBAL_GAMIFICATION_SCOPE_ID)?.currentStreak)
        assertEquals("Architect", gamification2.getRankProgress(GamificationScopeType.OVERALL, GLOBAL_GAMIFICATION_SCOPE_ID)?.rankTitle)
        assertTrue(gamification2.getAchievementByCode("STREAK_7")?.isUnlocked == true)
        assertEquals(1, backup2.getLatestMetadata(7).size)

        diskDb2.close()
        dbFile.delete()
    }

    @Test
    fun `dependency injection container wires repositories and database cleanly`() {
        val container = DefaultAppContainer(context)
        assertNotNull(container.database)
        assertNotNull(container.categoryRepository)
        assertNotNull(container.taskRepository)
        assertNotNull(container.ledgerRepository)
        assertNotNull(container.gamificationRepository)
        assertNotNull(container.userSettingsRepository)
        assertNotNull(container.backupMetadataRepository)
        assertNotNull(container.dispatchers)
        assertNotNull(container.timeProvider)
        container.database.close()
    }

    private fun sampleCategory(id: String, name: String): Category = Category(
        id = id,
        name = name,
        description = "$name description",
        color = 0xFF2B4CE0L,
        icon = "folder",
        createdAt = fakeNow,
        updatedAt = fakeNow,
    )

    private fun sampleTemplate(
        id: String,
        categoryId: String,
        sectionId: String? = null,
        title: String = "Sample Task",
        measurementType: MeasurementType = MeasurementType.YES_NO,
        measurementTarget: Double? = null,
        measurementUnit: String? = null,
        completionPolicy: CompletionPolicy = CompletionPolicy.STRICT,
    ): TaskTemplate = TaskTemplate(
        id = id,
        categoryId = categoryId,
        sectionId = sectionId,
        title = title,
        description = "Task description",
        priority = TaskPriority.HIGH,
        measurementType = measurementType,
        measurementTarget = measurementTarget,
        measurementUnit = measurementUnit,
        completionPolicy = completionPolicy,
        scheduledStartTime = "22:00",
        scheduledEndTime = "06:00",
        timezoneId = "America/Los_Angeles",
        recurrenceType = RecurrenceType.DAILY,
        recurrenceConfiguration = RecurrenceConfiguration(interval = 1),
        createdAt = fakeNow,
        updatedAt = fakeNow,
    )

    private fun sampleOccurrence(
        id: String,
        template: TaskTemplate,
        scheduledDate: String,
        isCarryOver: Boolean = false,
        originalOccurrenceId: String? = null,
    ): TaskOccurrence = TaskOccurrence(
        id = id,
        taskTemplateId = template.id,
        categoryId = template.categoryId,
        templateTitleSnapshot = template.title,
        measurementTypeSnapshot = template.measurementType,
        measurementTargetSnapshot = template.measurementTarget,
        measurementUnitSnapshot = template.measurementUnit,
        completionPolicySnapshot = template.completionPolicy,
        scheduledDate = scheduledDate,
        scheduledStartAt = fakeNow,
        scheduledEndAt = fakeNow + 28_800_000L, // +8h overnight window
        timezoneId = template.timezoneId,
        isCarryOver = isCarryOver,
        originalOccurrenceId = originalOccurrenceId,
        createdAt = fakeNow,
        updatedAt = fakeNow,
    )
}
