# TaskOS Recurrence & Scheduling Engine (Milestone 3)

## 1. Overview

The **TaskOS Recurrence & Scheduling Engine** deterministically translates `TaskTemplate` recurrence and window rules into concrete `TaskOccurrence` rows completely offline using `java.time` (enabled on `minSdk = 24` via core library desugaring).

Primary components:
- `RecurrenceEngine` / `DefaultRecurrenceEngine` (`domain/engines/RecurrenceEngine.kt`)
- `ScheduleDateHelper` (`core/common/ScheduleDateHelper.kt`)
- `GenerateMissingOccurrencesUseCase`, `ReconcileTemplateOccurrencesUseCase`, `PreviewRecurrenceDatesUseCase` (`domain/usecases/RecurrenceUseCases.kt`)
- `SaveTaskUseCase`, `ArchiveTaskUseCase`, `RestoreTaskUseCase`, `TaskValidation` (`domain/usecases/TaskUseCases.kt`)

---

## 2. Supported Recurrence Types & Configuration

`RecurrenceType` supports five modes, configured via `RecurrenceConfiguration`:

| Type | Rule Semantics | Key `RecurrenceConfiguration` Fields |
| :--- | :--- | :--- |
| `NONE` | One-time task. Generates 0 occurrences if no `startDate` is set, or 1 occurrence on `startDate`. | `startDate`, `endDate` |
| `DAILY` | Repeats every `interval` days starting from `anchorStartDate`. | `interval`, `startDate`, `endDate`, `maxOccurrences` |
| `WEEKLY` | Repeats every `interval` ISO weeks (`Monday`–`Sunday`) on selected `daysOfWeek` (ISO values `1..7`; falls back to `anchorStartDate.dayOfWeek` if empty), never emitting dates before `anchorStartDate`. | `interval`, `daysOfWeek`, `startDate`, `endDate`, `maxOccurrences` |
| `MONTHLY` | Repeats every `interval` months on `dayOfMonth` or the last day of each month (`lastDayOfMonth`). | `interval`, `dayOfMonth`, `lastDayOfMonth`, `missingDayPolicy`, `startDate`, `endDate`, `maxOccurrences` |
| `YEARLY` | Repeats every `interval` years on `monthOfYear` + `dayOfMonth`. | `interval`, `monthOfYear`, `dayOfMonth`, `yearlyLeapDayPolicy`, `startDate`, `endDate`, `maxOccurrences` |

### Edge-Case Policies
- **Monthly Missing Day (`MonthlyMissingDayPolicy`)**:
  - `CLAMP_TO_LAST_DAY` (default): E.g. day `31` resolves to `2026-02-28`, `2024-02-29` (leap year), `2026-04-30`.
  - `SKIP_MONTH`: Months shorter than `dayOfMonth` are skipped entirely (e.g. day `31` emits `Jan 31` -> `Mar 31`).
- **Yearly Feb 29 Leap-Year Policy (`YearlyLeapDayPolicy`)**:
  - `FEBRUARY_28` (default): Emits Feb 28 in non-leap years and Feb 29 in leap years.
  - `MARCH_1`: Emits Mar 1 in non-leap years and Feb 29 in leap years.
  - `SKIP_YEAR`: Emits only in leap years (e.g. `2024` -> `2028` -> `2032`).
- **`maxOccurrences` Counting**:
  - Counted globally from `anchorStartDate` (not merely within a sub-window), so windowed generation and horizon extension remain deterministic across calls.

---

## 3. Timezone Independence, Overnight Windows & DST Safety

All date-time math uses `java.time` (`ZoneId`, `LocalDate`, `LocalTime`, `ZonedDateTime`, `Instant`, strict `DateTimeFormatter`):

- **Task Timezone Isolation**: Each template stores its own IANA `timezoneId` (e.g., `"America/New_York"`, `"Asia/Tokyo"`, `"UTC"`). `todayLocalDate` and scheduled windows are evaluated in `template.timezoneId`, independent of the device's system timezone.
- **Overnight Schedules**: When `scheduledEndTime < scheduledStartTime` (e.g., `22:00`–`06:00`), `scheduledStartAt` resolves on `scheduledDate` and `scheduledEndAt` resolves on `scheduledDate.plusDays(1)` in `template.timezoneId`.
- **DST Transition Semantics (`ScheduleDateHelper.resolveZonedDateTime`)**:
  - *Spring-forward gap* (nonexistent local wall time, e.g., `02:30` in `America/New_York` on spring-forward Sunday): `java.time` shifts forward deterministically by the gap duration (`03:30 EDT`).
  - *Fall-back overlap* (ambiguous local wall time, e.g., `01:30` occurring twice): `.withEarlierOffsetAtOverlap()` deterministically selects the earlier offset.
  - *Same-day gap safeguard*: If a rare gap transition causes `endInstant < startInstant`, `resolveWindowEpochMillis` preserves wall duration from `startZoned`.

---

## 4. Rolling Horizon & Automatic Generation

- **Default Horizon**: `RecurrenceEngine.DEFAULT_HORIZON_DAYS = 30` days (`todayInTaskZone` through `todayInTaskZone.plusDays(29)`).
- **On Task Creation (`SaveTaskUseCase`)**:
  - Recurring templates (`DAILY`, `WEEKLY`, `MONTHLY`, `YEARLY`) immediately generate occurrences across the 30-day rolling horizon inside a single Room `withTransaction`.
  - One-time (`NONE`) templates generate 1 `PENDING` occurrence if `scheduledDate` is provided, or 0 occurrences if template-only.
- **On App Startup (`TaskOsApplication.onCreate`)**:
  - Executes `GenerateMissingOccurrencesUseCase()` asynchronously on `dispatchers.io`, scanning active recurring templates and filling any newly entered dates up to the 30-day rolling horizon.
- **Live Editor Preview (`PreviewRecurrenceDatesUseCase`)**:
  - `TaskEditorViewModel` runs `PreviewRecurrenceDatesUseCase` reactively against current form state using `RecurrenceEngine.previewOccurrenceDates` (default 6 upcoming dates) so the UI preview matches exact engine output, including leap-year and `maxOccurrences` edge cases.

---

## 5. Duplicate Prevention & Idempotency

Duplicate primary occurrences are prevented at **three** layers:
1. **Deterministic Primary Keys**: `RecurrenceEngine.deterministicOccurrenceId(taskTemplateId, scheduledDate, "PRIMARY")` computes a deterministic UUID (`UUID.nameUUIDFromBytes`) per template + date + `"PRIMARY"` slot.
2. **SQLite Unique Index**: `task_occurrences` enforces `UNIQUE(taskTemplateId, scheduledDate, occurrenceSlotKey)` while preserving separate `"CARRYOVER_<originalId>"` slots.
3. **Idempotent DAO Inserts**: `TaskDao.insertOccurrencesIgnore` uses `OnConflictStrategy.IGNORE`, so repeated calls to `GenerateMissingOccurrencesUseCase` insert missing dates and safely skip existing rows without overwriting state.

---

## 6. Historical Protection & Template Reconciliation

When an existing template is edited, archived, or restored, `DefaultRecurrenceEngine.reconcileOccurrences` enforces strict history preservation:

- **Never Modified or Cancelled**:
  - Past occurrences (`scheduledDate < todayInTaskZone`).
  - Same-day untimed `PENDING` occurrences (`scheduledDate == todayInTaskZone && scheduledStartAt == null && status == PENDING`), preserving active snapshots.
  - Same-day occurrences whose `scheduledStartAt <= nowMillis`.
  - Any occurrence already started or finished (`actualStartedAt != null`, `completedAt != null`), or in terminal/active states (`COMPLETED`, `PARTIAL`, `IN_PROGRESS`, `MISSED`, `SKIPPED`, `CARRIED_OVER`).
  - Any carry-over occurrence (`isCarryOver == true`).
- **Safe Future Reconciliation**:
  - Strictly future unstarted `PENDING` occurrences that no longer match the updated recurrence rule (or when archiving a template) transition to `OccurrenceStatus.CANCELLED` rather than being deleted.
  - Strictly future `PENDING` occurrences still matching the rule have their snapshots (`title`, measurement target/unit, completion policy, timezone, window timestamps) updated.
  - Previously `CANCELLED` future primary occurrences (including same-day untimed `CANCELLED` occurrences when restored/re-matched on that day) reactivate to `PENDING` if restored or re-matched by the updated schedule.
  - Newly matching dates in the 30-day horizon are inserted idempotently.
  - All template updates + occurrence updates + inserts execute atomically inside Room `withTransaction`.

---

## 7. Post-M3 Verification & Stabilization Fixes

A post-M3 code audit and regression check identified and fixed the following edge-case defects:

1. **One-Time Date Editing & Recurring-to-One-Time Switching (`TaskEditorScreen.kt`, `TaskEditorViewModel.kt`, `TaskUseCases.kt`)**:
   - *Cause*: `TaskEditorScreen` hid the `RecurrenceType.NONE` date selector when `isEditMode == true`, `TaskEditorViewModel` mirrored `NONE` start dates into `recurrenceStartDate`, and `SaveTaskUseCase` silently fell back to the previous `startDate` when cleared.
   - *Fix*: Enabled the `NONE` scheduled-date selector in edit mode, decoupled `scheduledDate` and `recurrenceStartDate` in `TaskEditorViewModel`, and honored explicit date edits/clears in `SaveTaskUseCase` so future `PENDING` occurrences reconcile cleanly while same-day/past history stays preserved.
2. **Occurrence Timezone-Aware Overdue Check (`TaskUseCases.kt`)**:
   - *Cause*: `BuildDashboardSnapshotUseCase` compared `occ.scheduledDate` against device timezone `today` instead of `occ.timezoneId`.
   - *Fix*: Evaluated untimed overdue dates using `ScheduleDateHelper.todayIsoDate(now, occ.timezoneId)`.
3. **Same-Day Untimed `CANCELLED` Reactivation (`RecurrenceEngine.kt`)**:
   - *Cause*: Restoring/re-matching a previously cancelled untimed occurrence on the day it became current left it stuck as `CANCELLED`.
   - *Fix*: Permitted `isMutableFutureOccurrence` to reactivate same-day untimed `CANCELLED` rows while continuing to leave same-day untimed `PENDING` rows untouched.
4. **Converter Null-Safety & Time-of-Day Formatting (`TaskOsConverters.kt`, `ScheduleDateHelper.kt`, `DashboardScreen.kt`)**:
   - *Cause*: `toReminderPreferences` and `toBackupPreferences` checked `json.has(...)` without `!json.isNull(...)`, and `DashboardScreen` extracted `HH:mm` via `.substringAfter("· ")`.
   - *Fix*: Added `!json.isNull(...)` guards and introduced `ScheduleDateHelper.formatTimeOfDay`.

### Verification Scope & Limitations
- Executed Gradle Kotlin compilation, full local JVM + Robolectric unit/UI test suite (`RecurrenceEngineTest`, `RecurrenceIntegrityTest`, `Milestone3RecurrenceUiTest`, `Milestone2UseCasesTest`, `Milestone2UiTest`, `TaskOsDatabaseTest`, `TaskOsDatabaseMigrationTest`, `TaskOsFoundationTest`, `ExampleRobolectricTest`, `ExampleUnitTest`), and debug APK assembly.
- **Environment Limitation**: Android emulator / `adb` / `connectedAndroidTest` instrumentation is not available in this cloud build container, so on-device instrumentation tests could not be executed.
