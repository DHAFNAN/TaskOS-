# TaskOS — Milestone 4: Completion, Measurement & Carry-over Engine

## Overview
Milestone 4 introduces the task execution workflow, real-time measurement progress logging, strict vs proportional completion policies, safe undo completion, and automated idempotent carry-over processing.

## Core Features
1. **Task Execution Workflow**:
   - Start task (`PENDING` -> `IN_PROGRESS`, preserving initial `actualStartedAt`).
   - Yes/No completion and incremental Quantity progress logging (`task_progress_logs` table in Room v3).
2. **Completion Policies**:
   - **Strict**: Quantity tasks require reaching or exceeding the target value before completion is accepted.
   - **Proportional**: Incremental progress transitions status to `PARTIAL` (or `COMPLETED` once target is reached); manual completion below target records `CompletionStatus.PARTIAL`.
3. **Safe Undo Completion**:
   - Reverts `COMPLETED` or `PARTIAL` status back to `PARTIAL`, `IN_PROGRESS`, or `PENDING` and removes the 1:1 `task_completions` row (allowing re-completion without violating `UNIQUE(occurrenceId)`) while preserving `task_progress_logs` and never mutating `point_transactions`.
4. **Carry-Over Engine (`DefaultCarryOverEngine`)**:
   - Respects global `UserSettings` (`SettingsScreen`) and per-task `CarryOverOverride` (`ENABLED`, `DISABLED`, `INHERIT_GLOBAL`).
   - Carries eligible unfinished prior occurrences (`PENDING`, `IN_PROGRESS`, `PARTIAL`) within their expiration window forward to `todayInTaskZone` using idempotent slot keys (`CARRYOVER_<originalId>`) and unique index `(taskTemplateId, scheduledDate, occurrenceSlotKey)`.
5. **Database Schema v3**:
   - Adds `task_progress_logs` non-destructively via `MIGRATION_2_3`.

