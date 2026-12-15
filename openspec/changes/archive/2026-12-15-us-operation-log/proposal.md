# Proposal

## Why

The report sidebar's 操作记录 drawer has been a placeholder ("操作时间线（后续提案接入）") since us-report-workflow-web task 4.4. The backend log it should surface already exists (user ruling 2026-12-08: `us_order_operation_log` V66, full-lifecycle write points, `GET /us/reports/{orderId}/operations`, typed web client) but was never wired into the page — and the one 2026-12-14 ruling it does not yet satisfy is AMEND: the 信息修改 verb records `detail = null`, so the requested before→after field diff is lost.

## What Changes

- Web (`lumen-web`): the 操作记录 drawer calls `GET /us/reports/{orderId}/operations` on open and on `orderId` change, renders a card-style vertical timeline with semantic action badges, filter pills (全部 / 关键节点 / 内容变更), manual refresh, loading state, and expandable before→after field diff blocks (`changes`) when present; empty state 「暂无操作记录」 (no-data-no-display). The right-edge icon rail uses unified mutually-exclusive panel state with toggle-to-close, active highlight, and non-modal drawers (`mask={false}`) so the report workbench stays visible alongside the log. `HistorySideRail` receives `orderId` from the report page. Action-code→Chinese-label mapping is a frontend constant map (system action tokens, not dict rows).
- Backend (`lumen-sev`): add nullable `changes` (`jsonb`) and internal `snapshot` (`jsonb`) columns to `us_order_operation_log` (Flyway `V71`). `AMEND`, `SAVE_DRAFT`, and re-sign `SUBMIT` record structured `[{field, before, after}]` diffs in `changes` alongside concise summaries in `detail`; `REOPEN` captures the pre-reopen content snapshot so re-sign `SUBMIT` computes the net edit diff across the entire reopen→edit→sign cycle; `PASTE` / `UNPIN` / `REORDER` record user-facing image sequence/count notes without internal IDs.

## Capabilities

### New Capabilities

- `us-operation-log`: the order aggregate's full-lifecycle operation timeline as one cohesive behavior — the append-only write-point contract (which verbs stamp which action tokens), the order-scoped read contract (ordering, operator name resolution, permission gate), and the diagnosis-page timeline drawer that presents it. Includes characterization scenarios for the already-landed backend behavior and new scenarios for the AMEND diff detail and the web drawer.

### Modified Capabilities

<!-- none — no existing main-spec capability covers the operation log; the active
     us-report-workflow-web change carries no specs/ dir -->

## Impact

- `lumen-web`: `src/pages/us/report/HistorySideRail.tsx` (drawer timeline + label map + `orderId` prop), `src/pages/us/report/index.tsx` (pass `orderIdNum`), `src/test/us-report-page.test.tsx` (drawer opens → timeline rows / empty state). `src/api/us-report.ts` already types the read — no API client change.
- `lumen-sev`: `lumen-us` `RegistrationOrderServiceImpl` (AMEND diff detail) + its test; no Flyway migration, no new endpoint, no contract change.
- Cross-stack ban unchanged: backend edits stay in `lumen-sev`, web edits stay in `lumen-web`.
