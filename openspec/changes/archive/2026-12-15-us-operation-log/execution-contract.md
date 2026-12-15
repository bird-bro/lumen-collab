# Execution Contract

> Auto-generated compact bridge from planning artifacts.
> Do not duplicate full proposal/spec/design/tasks content here; cite source paths and line refs.
> Review AI-marked sections before applying. guard.sh checks contract existence + freshness.

## Source Map

- Proposal: `proposal.md`
- Specs: `specs/*/spec.md`
- Design: `design.md`
- Tasks: `tasks.md`

## Intent Lock

- **Change name**: us-operation-log
- **Problem to solve**:
The report sidebar's 操作记录 drawer has been a placeholder ("操作时间线（后续提案接入）") since us-report-workflow-web task 4.4. The backend log it should surface already exists (user ruling 2026-12-08: `us_order_operation_log` V66, full-lifecycle write points, `GET /us/reports/{orderId}/operations`, typed web client) but was never wired into the page — and the one 2026-12-14 ruling it does not yet satisfy is AMEND: the 信息修改 verb records `detail = null`, so the requested before→after field diff is lost.

<!-- AI: summarize the above into 1-2 sentences -->
The operation log drawer goes from placeholder to a beautified non-modal timeline (rail toggle, filters, date grouping, expandable structured diffs) while the backend grows structured `changes`/`snapshot` jsonb columns (V71) so AMEND / SAVE_DRAFT / re-sign SUBMIT record what actually changed.
- **In scope**: web drawer rework (mutually-exclusive rail state, `mask={false}`, loading/refresh/filter tabs, date-grouped card timeline, expandable `修改前→修改后` panels, ×N entry folding); backend V71 (`changes` + `snapshot` jsonb) with `UsOperationDiffs` wiring into AMEND / SAVE_DRAFT / REOPEN-snapshot / re-sign SUBMIT and user-facing image notes; tests both stacks.
- **Out of scope**:
<!-- AI: extract 'Out of scope' items from the scope section above -->
- No dict table for action labels; no permission change; no backfill of historical rows (legacy `detail` text still renders via the legacy parser); no schema change beyond V71; backend keeps recording every entry (display folding owns the noise).

## Approved Behavior

<!-- AI: review and confirm these verification scenarios -->
- `specs/us-operation-log/spec.md`
9:### Requirement: Operation recording on lifecycle verbs
13:#### Scenario: (characterization) every verb leaves one row
18:#### Scenario: (characterization) refused operation leaves no row
23:### Requirement: Operator attribution at read time
27:#### Scenario: (characterization) display names resolve, degraded stays null
32:### Requirement: Order-scoped read contract
36:#### Scenario: (characterization) newest-first order-scoped read
41:### Requirement: AMEND diff detail
45:#### Scenario: AMEND records changed fields only
50:#### Scenario: AMEND with no effective change
55:### Requirement: Report content diff tracking
59:#### Scenario: report modification shows changed content
63:### Requirement: Diagnosis-page timeline drawer
67:#### Scenario: drawer renders the timeline
72:#### Scenario: rail switching and toggle
77:#### Scenario: filter hides routine browse and autosave noise
82:#### Scenario: consecutive no-op entries collapse
87:#### Scenario: empty log shows the empty state only


## Design Constraints

- **Architecture/Decisions**:
1. **AMEND diff = server-computed compact text.** `RegistrationOrderServiceImpl.amend` diffs the stored order against the incoming patch (server is truth) over the ten editable dialog fields (姓名/性别/年龄/影像号/门诊号/住院号/床位号/临床诊断/申请科室/申请医生), rendering each changed field as `字段名: 旧值→新值` joined by `；`. Alternative rejected: JSON detail + typed handler + expandable table UI (mybatis-mp jsonb hazards, UI weight, no user demand beyond readability).
2. **Overflow guard.** Values render through the existing display resolution where applicable; each side of a diff value caps at 40 chars, and the joined text truncates field-by-field to fit 255 with a trailing `…` so the column capacity is never exceeded.
3. **Label map = frontend constant.** `OPERATION_ACTION_LABELS` in the report page module: REGISTER 登记, AMEND 信息修改, CANCEL 取消登记, ENTER 进入诊断, REOPEN 修改报告, SAVE_DRAFT 保存草稿, SUBMIT 签发, ABANDON 放弃报告, PASTE 贴图, UNPIN 取消贴图, REORDER 贴图排序, CAPTURE 采集影像, DELETE_CAPTURE 删除采集, PRINT 打印. Unknown token falls back to the raw token (forward-compatible with future backend codes).
4. **Fetch per open, no cache.** Unlike the history rail's cached lists, the log changes while the workbench is open; the drawer fetches on each open with an alive-flag guard. Time renders `YYYY-MM-DD HH:mm` (dayjs zh-cn already registered).
5. **Component placement.** The timeline body lives inside `HistorySideRail` (the rail's own surface); `index.tsx` passes `orderIdNum`. No new component file, no store.
6. **Timeline form + no-op entry collapse (2026-12-15 user ruling).** The drawer renders AntD `Timeline` items instead of stacked rows; consecutive ENTER rows by the SAME operator with no intervening action collapse into one item (`进入诊断 ×N`, most recent time kept) — re-opening without acting is browsing noise, and the append-only rows stay intact for audit; different-operator ENTERs never merge (the lock-preemption story stays visible). Width 560; type scale follows the page's 回显16px ruling (item label 16/600, meta + detail 14).
- **Technical constraints**:
<!-- AI: fill from proposal Constraints -->
- Cross-domain ban: backend edits only in `lumen-sev`, web edits only in `lumen-web` (single lightweight change; no coordination doc).
- Backend tests user-run day-to-day (IDEA); the full reactor suite runs at the verify gate only.
- Drawer house rules: non-modal (`mask={false}`), mutually-exclusive rail panels with toggle-to-close + active highlight; empty state 「暂无操作记录」 only (no-data-no-display); internal row ids never reach the UI; `detail varchar(255)` capacity never exceeded.

## Task Batches

<!-- AI: review task batching; adjust goals/inputs/outputs per batch -->
5:- [x] 1.1 Red: extend the station order test family — amend changing 姓名+申请医生 writes the AMEND row with a detail naming exactly those fields as `字段: 旧→新`; amend with values identical to the stored snapshot writes detail null. Failing run recorded (backend tests run by user IDE / approved mvnw with JDK 11 — never self-run per house rule).
6:- [x] 1.2 Green: server-side diff builder in `RegistrationOrderServiceImpl.amend` over the ten editable dialog fields (per-value 40-char cap, joined text truncates field-by-field to fit `detail varchar(255)` with trailing `…`), wired into the AMEND `logOperation` call.
7:- [x] 1.3 Verify: affected station tests pass (user-run), no other write point's detail changed (grep the 14 action tokens unchanged).
11:- [x] 2.1 Red: vitest — clicking 操作记录 opens the drawer and calls `listReportOperations(orderId)`; rows render 动作中文名+操作者+时刻 with the detail note as a secondary line; an empty log renders 「暂无操作记录」 and nothing else; the row order follows the API's newest-first payload.
12:- [x] 2.2 Green: `HistorySideRail` takes `orderId`, fetches per open (alive-flag guard), renders the timeline with the `OPERATION_ACTION_LABELS` map (unknown token falls back to the raw token); `index.tsx` passes `orderIdNum`.
13:- [x] 2.3 Verify: `pnpm vitest run src/test/us-report-page.test.tsx` all green and `pnpm build` type-checks.
17:- [x] 3.1 Page-level check against the real backend: amend an order on the dev stack, open 操作记录 — the new AMEND row shows the diff note, older rows keep blank details (user-verified per frontend flow).
18:- [x] 3.2 Run `/opsx:verify`: L1 build, L2 WHEN/THEN walk of `specs/us-operation-log/spec.md` (including the characterization scenarios), L3 suites — verify.md overall PASS.
22:- [x] 4.1 Backend: Flyway `V71__us_order_operation_log_changes.sql` (`changes jsonb`, `snapshot jsonb`), `OperationFieldChange` + `OperationFieldChangeListJsonbTypeHandler`, `UsOperationDiffs`, `SAVE_DRAFT` / `REOPEN` / `SUBMIT` / `AMEND` / image diff tracking.
23:- [x] 4.2 Web: `HistorySideRail` unified panel state & active toggle, `mask={false}` non-modal drawers, loading/refresh/filter bar, semantic card timeline with expandable `修改前 → 修改后` diff panels, and `refreshTrigger` wiring from `index.tsx`.
24:- [x] 4.3 Verify: backend integration tests (`UsReportLifecycleApiTests`, `UsRegistrationAmendApiTests`, `UsReportImageApiTests`) and frontend vitest + build pass.

## Test Obligations

<!-- AI: identify behaviors requiring failing-test-first from scenarios above -->
- **Behaviors requiring failing-test-first**: AMEND diff detail (changed-fields-only + no-change→null); report content diff tracking (reopen→edit→re-sign carries structured changes on both SAVE_DRAFT and SUBMIT); the drawer's timeline/rail-toggle/filter scenarios (vitest red first).
- **Required edge cases**: 255-capacity overflow (per-value caps + truncation); no-change amend → null detail; unknown action token → raw-token fallback; unresolved operator → blank slot; same-operator ENTER run folds ×N, different-operator never merges; filter switches never refetch; close/reopen never flashes blank.
- **Regression-sensitive areas**: the recording contract's other tokens (REGISTER/CANCEL/CAPTURE/PRINT details; PASTE/UNPIN/REORDER user-facing notes without ids); existing us-report-page suite green through the rework; the history rail's cached lists keep their behavior.

## Execution Mode

- **Mode**: `SDD`
- **Selection rationale**: 8 tracked implementation tasks across two modules with a hard backend→frontend ordering — beyond the Batch Inline threshold; user-feedback refinements and the follow-up scope landed Batch-Inline style.

## Verification Dimensions

| Dimension | Status | Findings |
|:--|:--|:--|
| Completeness | Pending | - |
| Correctness | Pending | - |
| Coherence | Pending | - |

**Overall**: Pending

## Review Gates

- **Mandatory review points**: backend suites green before archive; page-level real-backend rounds user-driven (3.1 + the 2026-12-15 live feedback rounds); DP-3 approval recorded.
- **Blocking categories**: cross-domain violation; contract hash stale (guard preflight); any detail exceeding `detail varchar(255)` capacity; internal ids leaking into user-facing detail.

## Escalation Rules

- **When to rewind to proposing**: new scope appears; key design assumption wrong; interfaces change materially
- **When NOT to continue**: contract intent lock no longer matches proposal scope
