# TaskOS Database Architecture

## 1. Engine & Configuration

- **Storage Engine**: Room (`2.7.0`) + SQLite (`taskos.db`), processed via KSP (`room.schemaLocation` exported to `app/schemas/`).
- **Schema Version**: `4` (`DatabaseContract.CURRENT_SCHEMA_VERSION`, upgraded non-destructively from `INITIAL_SCHEMA_VERSION = 1` via v2, v3, and v4).
- **Offline-First**: All entities, ledger transactions, completion events, streaks, ranks, settings, and backup metadata reside locally on-device with zero remote database dependencies.

## 2. Schema Summary (15 Tables)

| Table | Purpose | Key Constraints & Indexes |
| :--- | :--- | :--- |
| `categories` | Task grouping subjects | PK `id`; indexes on `name`, `archivedAt` |
| `sections` | Sub-groups inside a category | PK `id`; FK `categoryId -> categories(id)` (`RESTRICT`); unique `(categoryId, name)` |
| `category_scoring_configs` | Optional per-category scoring overrides | PK/FK `categoryId -> categories(id)` (`CASCADE`) |
| `measurement_units` | Built-in and user-defined measurement units | PK `id`; unique `name` |
| `task_templates` | Reusable task definitions, recurrence, carry-over (`carryOverOverride`, `carryOverDestinationOverride` added in v4), scoring & reminder overrides (`customReminderPreferences` added in v2) | PK `id`; FKs `categoryId` (`RESTRICT`), `sectionId` (`SET_NULL`), `measurementUnitId` (`SET_NULL`) |
| `task_occurrences` | Individual scheduled/carried-over instances | PK `id`; FKs `taskTemplateId` (`RESTRICT`), `categoryId` (`RESTRICT`), `originalOccurrenceId` (`SET_NULL`); **unique** `(taskTemplateId, scheduledDate, occurrenceSlotKey)` |
| `task_completions` | Active 1:1 completion projection per occurrence | PK `id`; FK `occurrenceId` (`RESTRICT`); **unique** `occurrenceId` |
| `task_completion_events` | Immutable append-only `COMPLETED` / `UNDONE` audit history ledger (added in v4) | PK `id`; FK `occurrenceId -> task_occurrences(id)` (`RESTRICT`); **unique** `idempotencyKey`; indexes on `occurrenceId`, `recordedAt` |
| `task_progress_logs` | Granular timestamped quantity progress entries (added in v3) | PK `id`; FK `occurrenceId` (`RESTRICT`); indexes on `occurrenceId`, `loggedAt` |
| `point_transactions` | Immutable append-only points ledger | PK `id`; FK `occurrenceId` (`RESTRICT`); **unique** `idempotencyKey` |
| `user_settings` | Theme, timezone, carry-over (`globalCarryOverDestinationPolicy` added in v4), reminder & backup preferences | PK `id` (singleton `"default"`) |
| `streak_records` | Task, category, and global streak state | PK `id`; **unique** `(scopeType, scopeId)` |
| `rank_progress` | Task, category, and global point ranks | PK `id`; **unique** `(scopeType, scopeId)` |
| `achievements` | Achievement targets, progress, and unlock timestamps | PK `id`; **unique** `code` |
| `backup_metadata` | Manual & automatic backup audit records | PK `id`; indexes on `createdAt`, `status`, `destinationType` |

## 3. Data Integrity & Deletion Rules

- **No Destructive Cascades on History**: `task_occurrences`, `task_completions`, `task_completion_events`, `task_progress_logs`, and `point_transactions` all use `ForeignKey.RESTRICT`. Deleting or archiving a template or category never silently erases completion projections, completion history events, progress logs, or earned/deducted points.
- **Soft Deletion / Archival**: Categories, sections, and task templates support `archivedAt` timestamps and `isActive` flags instead of physical row deletion.
- **Template-to-Occurrence Snapshotting**: `task_occurrences` captures `templateTitleSnapshot`, `measurementTypeSnapshot`, `measurementTargetSnapshot`, `measurementUnitSnapshot`, and `completionPolicySnapshot` at generation time so editing a template never mutates historical records.
- **Duplicate Occurrence Prevention**: `occurrenceSlotKey` equals `"PRIMARY"` for regular scheduled occurrences and `"CARRYOVER_<originalOccurrenceId>"` for carried-over occurrences. Combined with the unique index on `(taskTemplateId, scheduledDate, occurrenceSlotKey)`, deterministic UUID generation (`RecurrenceEngine.deterministicOccurrenceId`), and `TaskDao.insertOccurrencesIgnore` (`OnConflictStrategy.IGNORE`), SQLite prevents duplicate primary occurrences and duplicate carry-over occurrences while still allowing a carried-over item and today's primary item on the same date.
- **Immutable Points Ledger (Application + SQLite Trigger Enforcement)**:
  - *DAO Layer*: `LedgerDao` exposes only `insertTransaction` (`OnConflictStrategy.ABORT`) and read queries—no `@Update` or `@Delete`.
  - *Database Layer*: `TaskOsDatabase.ensureLedgerImmutabilityTriggers()` installs `BEFORE UPDATE` (`prevent_point_transactions_update`) and `BEFORE DELETE` (`prevent_point_transactions_delete`) SQLite triggers on `point_transactions` during both `onCreate` and `onOpen`, executing `RAISE(ABORT, ...)` so even direct SQL `UPDATE` or `DELETE` statements are rejected at the SQLite engine level while `INSERT` and `idempotencyKey` uniqueness remain active.
  - *Verification*: Verified by `TaskOsDatabaseTest` (`direct SQL UPDATE and DELETE on point_transactions are rejected by SQLite triggers while INSERT remains supported`, `persistent database attaches immutability triggers on open without breaking atomic transactions`, and `transaction rollback restores occurrence and completion if ledger insert fails`) and `TaskOsDatabaseMigrationTest`.
- **Immutable Completion History Ledger (`task_completion_events`)**:
  - *DAO Layer*: `TaskDao` exposes only `insertCompletionEventIgnore` (`OnConflictStrategy.IGNORE`) and ordered read/observe queries (`recordedAt ASC, createdAt ASC, rowid ASC`)—no `@Update` or `@Delete` for `task_completion_events`.
  - *Database Layer*: `TaskOsDatabase.ensureLedgerImmutabilityTriggers()` installs `BEFORE UPDATE` (`prevent_task_completion_events_update`) and `BEFORE DELETE` (`prevent_task_completion_events_delete`) SQLite triggers executing `RAISE(ABORT, ...)` during both `onCreate` and `onOpen`.
  - *Verification*: Verified by `TaskOsDatabaseTest` (`direct SQL UPDATE and DELETE on task_completion_events are rejected by SQLite triggers and FK restricts delete`), `TaskOsDatabaseMigrationTest`, and `ExecutionUseCasesTest`.
- **Atomic Execution, Completion History & Undo Transactions**:
  - `LocalTaskRepository.recordCompletionAndLedgerAtomic` uses Room's `withTransaction` so occurrence state updates, active `task_completions` inserts, append-only `COMPLETED` `task_completion_events` inserts, and optional point ledger inserts either all commit or all roll back together, with duplicate-completion idempotency guards preventing duplicate `COMPLETED` history events.
  - `LocalTaskRepository.recordProgressAndExecutionAtomic` atomically updates `task_occurrences`, inserts the `task_progress_logs` entry, and (when target is reached) inserts the active `task_completions` row plus an append-only `COMPLETED` `task_completion_events` row.
  - `LocalTaskRepository.undoCompletionAtomic` atomically verifies an active completion exists, removes the active 1:1 `task_completions` projection row, reverts `task_occurrences` status (`PARTIAL` if progress > 0, `IN_PROGRESS` if `actualStartedAt != null`, else `PENDING`), and appends an immutable `UNDONE` `task_completion_events` row referencing the original `completionId`, `completionStatus`, `measurementValue`, and `completionSource` while preserving `task_progress_logs` and never mutating `point_transactions`.
  - `LocalTaskRepository.applyCarryOverPlan` atomically updates source occurrences to `CARRIED_OVER` and inserts carried-over `task_occurrences` using `OnConflictStrategy.IGNORE`.
- **Transactional Template & Occurrence Reconciliation**: `LocalCategoryRepository.reorderSections`, `LocalTaskRepository.createTemplateWithOccurrences`, `updateTemplateAndReconcileOccurrences`, `archiveTemplateAndReconcileOccurrences`, and `restoreTemplateAndReconcileOccurrences` all run atomically inside `database.withTransaction`, transitioning obsolete future `PENDING` occurrences to `OccurrenceStatus.CANCELLED` while leaving historical/started/completed rows untouched.

## 4. Non-Destructive Migration Strategy

- `TaskOsDatabase.buildPersistent` attaches `TaskOsDatabaseMigrations.ALL_MIGRATIONS` and **never** calls `fallbackToDestructiveMigration()`.
- **Applied Migrations**:
  - `MIGRATION_1_2` (Milestone 2): `ALTER TABLE task_templates ADD COLUMN customReminderPreferences TEXT DEFAULT NULL`. Preserves all v1 categories, sections, templates, occurrences, completions, and ledger transactions. Verified in `TaskOsDatabaseMigrationTest`.
  - `MIGRATION_2_3` (Milestone 4): Creates `task_progress_logs` (`id`, `occurrenceId`, `measurementValue`, `loggedAt`, `createdAt`, `FK -> task_occurrences(id) RESTRICT`, indexes on `occurrenceId` and `loggedAt`). Preserves all v2 categories, templates, occurrences, completions, and ledger triggers. Verified in `TaskOsDatabaseMigrationTest`.
  - `MIGRATION_3_4` (Milestone 4 Gap Closure):
    - Adds `globalCarryOverDestinationPolicy TEXT NOT NULL DEFAULT 'NEXT_DAY'` to `user_settings`.
    - Adds `carryOverDestinationOverride TEXT NOT NULL DEFAULT 'INHERIT_GLOBAL'` to `task_templates`.
    - Creates `task_completion_events` (`id`, `occurrenceId`, `completionId`, `eventType`, `completionStatus`, `measurementValue`, `completionSource`, `recordedAt`, `idempotencyKey`, `createdAt`, `FK -> task_occurrences(id) RESTRICT`, unique index on `idempotencyKey`, indexes on `occurrenceId` and `recordedAt`).
    - Backfills existing `task_completions` rows into `task_completion_events` as `COMPLETED` events with `INSERT OR IGNORE` idempotency keys (`backfill_completed_<completionId>`).
    - Verified in `TaskOsDatabaseMigrationTest` (`MIGRATION_3_4 preserves v3 user data, backfills active completions into task_completion_events, and enforces triggers`).
- Every future schema bump must:
  1. Increment `DatabaseContract.CURRENT_SCHEMA_VERSION`.
  2. Export the new JSON schema via KSP into `app/schemas/`.
  3. Add an explicit `Migration(old, new)` object to `TaskOsDatabaseMigrations.ALL_MIGRATIONS`.
  4. Add a corresponding regression test in `TaskOsDatabaseMigrationTest` verifying existing user data survives intact.
