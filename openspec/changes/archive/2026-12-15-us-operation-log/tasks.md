# Tasks

## 1. Backend — AMEND diff detail (lumen-sev, TDD)

- [x] 1.1 Red: extend the station order test family — amend changing 姓名+申请医生 writes the AMEND row with a detail naming exactly those fields as `字段: 旧→新`; amend with values identical to the stored snapshot writes detail null. Failing run recorded (backend tests run by user IDE / approved mvnw with JDK 11 — never self-run per house rule).
- [x] 1.2 Green: server-side diff builder in `RegistrationOrderServiceImpl.amend` over the ten editable dialog fields (per-value 40-char cap, joined text truncates field-by-field to fit `detail varchar(255)` with trailing `…`), wired into the AMEND `logOperation` call.
- [x] 1.3 Verify: affected station tests pass (user-run), no other write point's detail changed (grep the 14 action tokens unchanged).

## 2. Web — timeline drawer (lumen-web, TDD)

- [x] 2.1 Red: vitest — clicking 操作记录 opens the drawer and calls `listReportOperations(orderId)`; rows render 动作中文名+操作者+时刻 with the detail note as a secondary line; an empty log renders 「暂无操作记录」 and nothing else; the row order follows the API's newest-first payload.
- [x] 2.2 Green: `HistorySideRail` takes `orderId`, fetches per open (alive-flag guard), renders the timeline with the `OPERATION_ACTION_LABELS` map (unknown token falls back to the raw token); `index.tsx` passes `orderIdNum`.
- [x] 2.3 Verify: `pnpm vitest run src/test/us-report-page.test.tsx` all green and `pnpm build` type-checks.

## 3. Integration & verify

- [x] 3.1 Page-level check against the real backend: amend an order on the dev stack, open 操作记录 — the new AMEND row shows the diff note, older rows keep blank details (user-verified per frontend flow).
- [x] 3.2 Run `/opsx:verify`: L1 build, L2 WHEN/THEN walk of `specs/us-operation-log/spec.md` (including the characterization scenarios), L3 suites — verify.md overall PASS.

## 4. Beautification, non-modal rail UX & report content diffs (2026-12-15 follow-up)

- [x] 4.1 Backend: Flyway `V71__us_order_operation_log_changes.sql` (`changes jsonb`, `snapshot jsonb`), `OperationFieldChange` + `OperationFieldChangeListJsonbTypeHandler`, `UsOperationDiffs`, `SAVE_DRAFT` / `REOPEN` / `SUBMIT` / `AMEND` / image diff tracking.
- [x] 4.2 Web: `HistorySideRail` unified panel state & active toggle, `mask={false}` non-modal drawers, loading/refresh/filter bar, semantic card timeline with expandable `修改前 → 修改后` diff panels, and `refreshTrigger` wiring from `index.tsx`.
- [x] 4.3 Verify: backend integration tests (`UsReportLifecycleApiTests`, `UsRegistrationAmendApiTests`, `UsReportImageApiTests`) and frontend vitest + build pass.

## Workflow follow-up

- Archive via `/opsx:archive` (auto-commit after archive per house flow).
