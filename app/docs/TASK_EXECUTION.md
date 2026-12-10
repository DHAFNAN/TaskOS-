# TaskOS — Milestone 4: Completion, Measurement & Carry-over Engine

## Overview
Milestone 4 introduces the task execution workflow, real-time measurement progress logging, strict vs proportional completion policies, safe undo completion, and automated idempotent carry-over processing.

## Core Features
1. **Task Execution Workflow**:
   - Start task (`PENDING` -> `IN_PROGRESS`, recording `actualStartedAt`).
   - Yes/No and Quantity progress logging (`task_progress_logs` table).
2. **Completion Policies**:
   - **Strict**: Quantity tasks require reaching or exceeding the target value before completion is accepted.
   - **Proportional**: Quantity progress updates dynamic status (`IN_PROGRESS`, `PARTIAL`, `COMPLETED`).
3. **Safe Undo Completion**:
   - Reverts `COMPLETED` or `PARTIAL` status back to `IN_PROGRESS` or `PENDING` while safely removing the completion record without breaking historical point ledger immutability constraints.
4. **Carry-Over Engine (`DefaultCarryOverEngine`)**:
   - Respects global `UserSettings` and per-task `CarryOverOverride` (`ENABLED`, `DISABLED`, `INHERIT_GLOBAL`).
   - Automatically carries unfinished tasks forward idempotently using unique slot keys (`CARRYOVER_<originalId>`) and unique constraints (`(taskTemplateId, scheduledDate, occurrenceSlotKey)`).
5. **Database Schema v3**:
   - Adds `task_progress_logs` non-destructively via `MIGRATION_2_3`.
