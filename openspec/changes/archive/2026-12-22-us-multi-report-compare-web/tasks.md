# Tasks

## 1. API client and compare source seam

- [x] 1.1 Add failing client tests/types for `listCompareCandidates` and `readReportCompareDetail`
- [x] 1.2 Implement the two API functions against the real backend paths and verify client tests green

## 2. Multi-report rail panel

- [x] 2.1 Add failing tests that the rail opens the 多人对比 panel, performs a manual 查询 request, and renders paged candidate identity/status fields
- [x] 2.2 Add failing tests for pagination, checked-state persistence across pages, and compare-button count/enablement
- [x] 2.3 Implement the multi-report drawer with query state, stale-response guard, candidate rows, checkboxes, and pagination
- [x] 2.4 Add failing tests that current-order reports are not selectable candidates and order switch resets multi picks; implement the reset/filter behavior

## 3. Compare modal integration

- [x] 3.1 Add failing tests that multi picks resolve through `readReportCompareDetail` while history/same-name picks continue using the history detail endpoint
- [x] 3.2 Add the compare drawer's optional detail-reader seam and pass it from the multi panel; keep the modal rendering/write-back behavior unchanged
- [x] 3.3 Verify write-back remains editable-gated by running the existing compare write-back tests

## 4. Frontend regression and verification

- [x] 4.1 Run `pnpm vitest run src/test/us-report-page.test.tsx`; record exit code + counts
- [x] 4.2 Run `pnpm build`; record exit code + log path
- [x] 4.3 Walk the delta scenarios against the real backend and present the result for user visual confirmation (existing-page UI edit — no prototype round) — user visual confirmation given 2026-12-22 (approved archive)
- [x] 4.4 Run the configured frontend suite during verify and update the coordination registry

## 5. Candidate card-style correction (user feedback 2026-12-17)

- [x] 5.1 Replace the custom tag row with the shared `QueueOrderCard` anatomy (status stripe, item collapse, id row, time row, dict-driven status pill) while retaining the row checkbox and compare selection; verify: `pnpm build` + `src/test/us-report-page.test.tsx` green
- [x] 5.2 Apply compare-card anatomy to 历史/同名 rows: hide patient identity, title by exam item, and show both 诊断时间 + 检查时间 with full seconds; verify: `pnpm build` + `src/test/us-report-page.test.tsx` green
- [x] 5.3 Carry 影像号 (patId) on history rows and render it beside 检查号 on 历史/同名/多人 compare cards; verify: backend history API tests + `pnpm build` + `src/test/us-report-page.test.tsx` green
- [x] 5.4 Move compare-row checkboxes to the card top-left while leaving the status pill bottom-right; verify: `pnpm build` + compare/page tests green

## Workflow follow-up

- Batch-archive only after both backend and frontend verify PASS.
