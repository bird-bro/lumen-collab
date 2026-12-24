# Report — us-operation-log · Batch 2 (web, tasks 2.1–2.3)

Status: DONE

## What I implemented

- `HistorySideRail` takes `orderId?: number`; the 操作记录 drawer (shell untouched: 320 wide, closable end, maskClosable false) fetches `listReportOperations(orderId)` per open with an alive-flag guard and no cache (design decision 4; catch → empty payload, mirroring the history buckets' idiom; non-finite orderId → `[]`).
- `OPERATION_ACTION_LABELS` module constant in `HistorySideRail.tsx` — the 14 tokens from design decision 3; unknown tokens fall back to the raw token.
- Timeline row: action display name (13px/600) + operator · time line (12px tertiary, `dayjs` `YYYY-MM-DD HH:mm`) + detail note as a secondary gray line only when truthy. Unresolved `operatorName: null` renders a blank slot — never a dash/placeholder (no-data-no-display).
- Empty payload → `<Empty description="暂无操作记录">` and nothing else; in-flight fetch renders no rows.
- `index.tsx` passes `orderId={orderIdNum}` (1-line change).
- Tests: the placeholder test was rewritten into the timeline scenario test; two tests added (empty payload, unknown-token fallback). A `listReportOperations → []` default was added to `beforeEach` (only log-drawer tests override it).

## TDD evidence

- RED: `cd lumen-web && pnpm vitest run src/test/us-report-page.test.tsx` — exit 1, `3 failed | 35 passed (38)` (exactly the three new/rewritten tests; log /tmp/b2-red.log).
- GREEN: same command — exit 0, `38 passed (38)` (log /tmp/b2-green2.log). One intermediate fix: the unknown-token test asserted `getByText('李医生')` but the operator rides an inline text node inside the operator·time line — switched to row-textContent assertions (DOM was correct; test-side only).
- Verify: vitest 38/38 (exit 0, /tmp/b2-final.log) + `pnpm build` exit 0 (type-check clean; pre-existing chunk-size warning only, /tmp/b2-build2.log).

## Files changed (commit c4d7ec2)

- lumen-web/src/pages/us/report/HistorySideRail.tsx
- lumen-web/src/pages/us/report/index.tsx
- lumen-web/src/test/us-report-page.test.tsx

## Self-review

- Spec scenarios: timeline-newest-first (AMEND row precedes ENTER via compareDocumentPosition; detail-bearing vs detail-less rows) and empty-state-only both pinned; unknown-token fallback (decision 3) pinned.
- Count accounting: 36 existing = 35 untouched + 1 rewritten placeholder test; 38 total green.
- Commit note: HEAD (b3d68a4) predated batch 0, so the uncommitted drawer-shell conversion (popovers → drawers, same two files) rode along in this commit — verified hunk-by-hunk that every changed line is drawer/timeline work (HistorySideRail 154 lines, test file 89 lines; index.tsx exactly 1). No foreign content; `.agents/`, `openspec/sdd/progress.md` untouched.
- No overbuild: no new component file, no store, no re-sorting of the server's newest-first payload, drawer shell unchanged.

## Concerns

None blocking. The drawer shows the empty state while the fetch is in flight is avoided by rendering nothing until rows resolve (fast local read; no spinner per YAGNI).
