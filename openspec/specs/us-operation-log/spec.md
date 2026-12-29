# us-operation-log Specification

## Purpose
The order aggregate's full-lifecycle operation timeline: every verb across registration, report writing, imaging and printing stamps an append-only record (who did what, when, with what result note), the diagnosis page reads it back newest-first in the 操作记录 drawer, and the 信息修改 verb preserves what actually changed.

## Requirements

### Requirement: Operation recording on lifecycle verbs

Every lifecycle verb SHALL stamp exactly one append-only row on the order's operation log with an action token, optional `detail` summary, and optional structured `changes` list (`[{field, before, after}]`): REGISTER (detail WALK_IN or PRE_REGISTERED), CANCEL (detail = cancellation reason), AMEND (detail + structured changes for changed dialog fields), ENTER, REOPEN (detail = the prior status in Chinese: 已诊断 or 已打印, plus internal snapshot of pre-reopen report content), SAVE_DRAFT (detail summary + structured changes of findings/impression/measures vs prior draft), SUBMIT (on re-sign after REOPEN/prior SUBMIT, net diff summary + structured changes vs prior signed snapshot; on initial sign, concise summary when content exists), ABANDON, PASTE (user-facing image sequence note, no internal IDs), UNPIN (user-facing sequence note, no internal IDs), REORDER (image count note, no internal IDs), PRINT, PATHOLOGY_BACKFILL (post-sign result-section backfill: detail = the pathology number when present, structured changes of the result-section fields 病理号/病理所见/病理诊断 before→after; no internal row ids) — internal row ids never reach the UI. The log MUST have no UPDATE path; a refused operation MUST roll back with its transaction and never leave a row. The CAPTURE and DELETE_CAPTURE staging verbs record NOTHING (user ruling 2026-12-29: 采集影像不记录操作记录 — the staging pool stays out of the operation timeline; existing rows from before this ruling remain in place, the log is append-only).

#### Scenario: (characterization) every verb leaves one row

- **WHEN** any of the listed verbs executes successfully for an order
- **THEN** exactly one append-only operation row with that verb's action token lands on the order's log before the verb's response returns

#### Scenario: (characterization) refused operation leaves no row

- **WHEN** a lifecycle verb is refused (guard, state conflict, validation)
- **THEN** no operation row is written for the refused attempt

#### Scenario: Staging captures leave no operation row

- **WHEN** a capture file is created in the staging pool and later deleted from it
- **THEN** no operation row with action CAPTURE or DELETE_CAPTURE exists for that order,
  and the rows stamped by the recorded verbs are untouched

#### Scenario: Backfill stamps one structured row

- **WHEN** a post-sign pathology backfill succeeds
- **THEN** exactly one PATHOLOGY_BACKFILL row lands with the operator attribution and the
  structured before/after of the changed result-section fields (unchanged fields ride no
  changes entry)

#### Scenario: Timeline drawer renders the backfill entry

- **WHEN** the operation timeline is read for an order with a backfill
- **THEN** the PATHOLOGY_BACKFILL entry renders with its operator, time and human-readable
  detail — no internal ids surface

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

### Requirement: Report content diff tracking

`SAVE_DRAFT` SHALL compare the submitted `ReportContent` against the prior stored `ReportContent` and record changed fields (`影像学所见`, `影像学意见`, and changed measurement values by label) in `changes` (`[{field, before, after}]`) and a compact summary in `detail`. `REOPEN` SHALL preserve an internal pre-reopen snapshot of `ReportContent`, and the subsequent `SUBMIT` SHALL record the net `before → after` diff across the edit session in `changes` and `detail` so reviewers can inspect what changed during report modification even when intermediate drafts are filtered out.

#### Scenario: report modification shows changed content
- **WHEN** a signed report is reopened via 修改报告 (`REOPEN`), edited (`SAVE_DRAFT`), and re-signed (`SUBMIT`)
- **THEN** both the draft save and the re-sign `SUBMIT` row carry structured `changes` naming the modified report fields with their before and after values

### Requirement: Diagnosis-page timeline drawer

The right-edge icon rail (`历史检查` / `同名检查` / `操作记录`) SHALL maintain one mutually-exclusive active panel state with active button highlight, toggle-to-close on re-click, and non-modal drawers (`mask={false}`) so the report workbench remains visible while inspecting logs. The 操作记录 drawer SHALL fetch on open and when `orderId` changes while open, retain prior rows without flashing blank on close, provide a loading indicator, manual refresh, and filter tabs (`全部` / `关键节点` / `内容变更`), group items by date newest-first with only the most recent day expanded by default (older dates collapsible), and render a card-style vertical timeline showing `HH:mm` inside each card with semantic colored action tags, operator (blank when unresolved), detail summary, and expandable `修改前 → 修改后` diff panels for structured `changes`. Consecutive 进入诊断 items by the same operator with no other action between collapse into one item carrying ×N and the most recent time; different operators never merge. An empty log shows 「暂无操作记录」 only.

#### Scenario: drawer renders the timeline

- **WHEN** the user opens 操作记录 on an order with logged operations
- **THEN** the drawer lists them newest-first as timeline items, each showing the action display name + operator + time, detail-bearing items show their note, and items with structured `changes` render field diffs with expandable before→after details

#### Scenario: rail switching and toggle

- **WHEN** the user clicks 操作记录 while closed, clicks 历史检查 while 操作记录 is open, or clicks 操作记录 again while open
- **THEN** the drawer opens on the first click, switches directly to 历史检查 on the second, and collapses cleanly when clicking the active icon again

#### Scenario: filter hides routine browse and autosave noise

- **WHEN** the user switches the drawer filter to 关键节点 or 内容变更
- **THEN** only matching operations remain visible without re-fetching from the server

#### Scenario: consecutive no-op entries collapse

- **WHEN** consecutive 进入诊断 rows share one operator with no other action between them
- **THEN** the drawer shows a single 进入诊断 item carrying ×N and the most recent entry time, while a neighboring operator's 进入诊断 stays its own item

#### Scenario: empty log shows the empty state only

- **WHEN** the user opens 操作记录 on an order with no logged operations
- **THEN** the drawer shows 「暂无操作记录」 and no fabricated rows
