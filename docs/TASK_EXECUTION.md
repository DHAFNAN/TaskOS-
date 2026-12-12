# TaskOS — Milestone 4: Completion, Measurement & Carry-over Engine

## Overview
Milestone 4 implements the task execution workflow, real-time measurement progress logging, strict vs proportional completion policies, safe undo completion with an immutable completion history ledger, and deterministic carry-over processing with configurable destination policies.

## Core Features

1. **Task Execution & Measurement Workflow**
   - **Start Task (`StartTaskOccurrenceUseCase`)**: Transitions `PENDING` occurrences to `IN_PROGRESS`, preserving initial `actualStartedAt`.
   - **Quantity Progress (`RecordTaskProgressUseCase`)**: Appends granular `task_progress_logs` entries (Room v3) and cumulatively updates `TaskOccurrence.measurementValue`. Rejects invalid, negative, zero, or non-finite values.
   - **Completion (`CompleteTaskOccurrenceUseCase`)**:
     - **Strict Policy**: Quantity tasks require reaching or exceeding `measurementTarget` before completion is accepted.
     - **Proportional Policy**: Partial progress transitions status to `PARTIAL`; manual completion below target marks the occurrence `COMPLETED` with `CompletionStatus.PARTIAL` on the completion record.
     - **Idempotency**: Duplicate completion requests on an already `COMPLETED` occurrence are ignored without creating duplicate history events.

2. **Active Completion Projection & Immutable Completion History (`task_completion_events`)**
   - **`task_completions`**: Maintained as the active 1:1 completion projection (`UNIQUE(occurrenceId)`).
   - **`task_completion_events` (Room v4)**: Append-only immutable history ledger protected by SQLite `BEFORE UPDATE` and `BEFORE DELETE` triggers (`prevent_task_completion_events_update`, `prevent_task_completion_events_delete`) and `ForeignKey.RESTRICT`.
   - **`UndoTaskCompletionUseCase`**: Strictly requires an occurrence in `OccurrenceStatus.COMPLETED` with an active `task_completions` row (preventing invalid or repeat undo calls). Atomically deletes the active projection row, reverts occurrence status (`PARTIAL` if progress > 0, `IN_PROGRESS` if `actualStartedAt != null`, else `PENDING`), and inserts an immutable `UNDONE` `TaskCompletionEvent` preserving the original `completionId`, `completionStatus`, `measurementValue`, and `completionSource`.
   - **Multi-Cycle Audit**: Repeated complete -> undo -> re-complete cycles append chronological `COMPLETED`, `UNDONE`, `COMPLETED` events ordered by `recordedAt ASC, createdAt ASC, rowid ASC`.

3. **Carry-Over Engine & Destination Policies (`DefaultCarryOverEngine`)**
   - **Eligibility vs Destination Separation**: `CarryOverOverride` (`INHERIT_GLOBAL`, `ENABLED`, `DISABLED`) controls whether an unfinished occurrence (`PENDING`, `IN_PROGRESS`, `PARTIAL`) is eligible to carry over. `UserSettings.globalCarryOverDestinationPolicy` (`NEXT_DAY` default, `NEXT_AVAILABLE_DAY`) and `TaskTemplate.carryOverDestinationOverride` (`INHERIT_GLOBAL` default, `NEXT_DAY`, `NEXT_AVAILABLE_DAY`) control where eligible occurrences move.
   - **`NEXT_DAY`**: Moves an eligible occurrence from `sourceDate` to `sourceDate.plusDays(1)`.
   - **`NEXT_AVAILABLE_DAY`**: Resolves the next scheduled recurrence date strictly after `sourceDate` using `RecurrenceEngine.findNextEligibleDate` (bounded horizon `1465` days to cover leap-year cycles and monthly skips). One-time (`RecurrenceType.NONE`) templates fall back safely to `sourceDate.plusDays(1)`. If a bounded recurring template has no future eligible date within horizon, the source occurrence is safely deferred without creating an orphan carry-over occurrence.
   - **Idempotency & Coexistence**: Carried-over occurrences receive deterministic slot keys (`CARRYOVER_<originalOccurrenceId>`) enforced by unique index `(taskTemplateId, scheduledDate, occurrenceSlotKey)`, allowing carried-over work to coexist alongside `PRIMARY` occurrences on the same date.

4. **Database Migrations**
   - `MIGRATION_2_3`: Adds `task_progress_logs`.
   - `MIGRATION_3_4`: Adds `user_settings.globalCarryOverDestinationPolicy`, `task_templates.carryOverDestinationOverride`, and `task_completion_events` with SQLite immutability triggers and non-destructive backfill of pre-existing active `task_completions` rows.
