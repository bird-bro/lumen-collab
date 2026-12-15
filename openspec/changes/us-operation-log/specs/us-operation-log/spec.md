# Spec Delta

## Purpose

The order aggregate's full-lifecycle operation timeline: every verb across registration, report writing, imaging and printing stamps an append-only record (who did what, when, with what result note), the diagnosis page reads it back newest-first in the 操作记录 drawer, and the 信息修改 verb preserves what actually changed.

## ADDED Requirements

### Requirement: Operation recording on lifecycle verbs

Every lifecycle verb SHALL stamp exactly one append-only row on the order's operation log with an action token and optional free-form detail: REGISTER (detail WALK_IN or PRE_REGISTERED), CANCEL (detail = cancellation reason), AMEND, ENTER, REOPEN (detail = the prior status in Chinese: 已诊断 or 已打印), SAVE_DRAFT, SUBMIT, ABANDON, PASTE, UNPIN, REORDER, CAPTURE (detail = source filename), DELETE_CAPTURE, PRINT — PASTE, UNPIN and DELETE_CAPTURE carry no detail (internal row ids never reach the UI). The log MUST have no UPDATE path; a refused operation MUST roll back with its transaction and never leave a row.

#### Scenario: (characterization) every verb leaves one row

- **WHEN** any of the listed verbs executes successfully for an order
- **THEN** exactly one append-only operation row with that verb's action token lands on the order's log before the verb's response returns

#### Scenario: (characterization) refused operation leaves no row

- **WHEN** a lifecycle verb is refused (guard, state conflict, validation)
- **THEN** no operation row is written for the refused attempt

### Requirement: Operator attribution at read time

Each operation row SHALL carry the acting operator via the entity audit meta-fill; the read MUST resolve operator display names through the system user directory in one batched call for the row set's distinct operator ids, and degraded lookups SHALL leave the display name null rather than guessing.

#### Scenario: (characterization) display names resolve, degraded stays null

- **WHEN** the read returns rows whose operators resolve in the user directory
- **THEN** each row carries the operator's display name; a row whose operator cannot be resolved carries a null name, never a fabricated one

### Requirement: Order-scoped read contract

The read endpoint (`GET /us/reports/{orderId}/operations`) SHALL return one order's operation rows newest-first (operate_time descending, id descending as tie-break), gated by `us:report:enter`.

#### Scenario: (characterization) newest-first order-scoped read

- **WHEN** the endpoint is called for an order that has logged operations
- **THEN** only that order's rows return, operate_time descending with id descending on ties, and a caller without `us:report:enter` is refused

### Requirement: AMEND diff detail

A successful 信息修改 (AMEND) SHALL record in the row's detail a compact human-readable diff of exactly the fields whose value changed, each as "字段名: 旧值→新值" joined by "；", within the detail column's capacity; unchanged fields MUST be omitted; when no tracked field changed, the detail SHALL be null.

#### Scenario: AMEND records changed fields only

- **WHEN** 信息修改 changes 姓名 and 申请医生 and leaves the other tracked fields equal
- **THEN** the AMEND row's detail names exactly 姓名 and 申请医生 with their 旧→新 values, and no other fields appear

#### Scenario: AMEND with no effective change

- **WHEN** 信息修改 submits values identical to the stored snapshot
- **THEN** the AMEND row's detail is null

### Requirement: Diagnosis-page timeline drawer

The 操作记录 side-rail entry SHALL open a right-side drawer that reads the operation log on open and renders it newest-first as a vertical timeline: one item per operation = the action's Chinese display name, the operator (blank when unresolved) and the time, with the detail note as a secondary line. Consecutive 进入诊断 items by the same operator with no other action between collapse into one item carrying ×N and the most recent time; different operators never merge. An empty log shows 「暂无操作记录」 only.

#### Scenario: drawer renders the timeline

- **WHEN** the user opens 操作记录 on an order with logged operations
- **THEN** the drawer lists them newest-first as timeline items, each showing the action display name + operator + time, and detail-bearing items show their note as a secondary line

#### Scenario: consecutive no-op entries collapse

- **WHEN** consecutive 进入诊断 rows share one operator with no other action between them
- **THEN** the drawer shows a single 进入诊断 item carrying ×N and the most recent entry time, while a neighboring operator's 进入诊断 stays its own item

#### Scenario: empty log shows the empty state only

- **WHEN** the user opens 操作记录 on an order with no logged operations
- **THEN** the drawer shows 「暂无操作记录」 and no fabricated rows
