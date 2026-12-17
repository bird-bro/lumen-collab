# Report: us-same-name-date-query — Frontend batch (2.1 + 2.2 + 2.3)

## Implemented

- **2.1** `lumen-web/src/api/us-report.ts`: `listReportHistory` query type gained
  `bookingStart?`/`bookingEnd?` (`yyyy-MM-dd`, inclusive); `ReportHistoryItem` gained
  `bookingTime: string | null` (comment anchors the never-null booking-time ruling).
- **2.2** `lumen-web/src/pages/us/report/HistorySideRail.tsx` (D6 state machine):
  - Deleted the 同名检查 `Badge dot` (plain icon; 历史检查 dot stays) and the page-entry
    name prefetch (history prefetch kept, deps narrowed to `[patientUid]`).
  - 同名 drawer body: `unqueried` renders hint 「选择检查时间范围后查询同名检查」 +
    day-granularity `RangePicker` (`YYYY-MM-DD`) + 查询 disabled until both days picked;
    no request fires on open. 查询 → `listReportHistory({ name, bookingStart, bookingEnd })`
    with button `loading`; token ref orphans a late response after patient switch.
  - Queried-empty renders exactly 「该时间段内无同名检查」 (plain text div — no `Empty`,
    no compare button); queried-with-rows renders rows + untouched 对比（n） button.
  - Patient-scope reset effect extended: results/dates/picks clear back to unqueried.
  - Shared row renderer grew the per-panel time column: sameName → `bookingTime` labeled
    检查时间, history → `signedAt` labeled 诊断时刻; null time renders no segment.
    The segment is wrapped in its own span (label + monospace value) — keeps
    testing-library exact-text matching intact.
  - Untouched: 540-width drawers, whole-row checkboxes, per-panel 对比（n） counting,
    compare modal mechanics, 操作记录.
- **2.3** Regression: `pnpm build` exit 0 (tsc --noEmit incl. the now-required
  `bookingTime`); full `pnpm test` — see evidence.

## TDD evidence

- RED: `pnpm vitest run src/test/us-report-page.test.tsx` → exit 1, **6 failed / 56 passed
  (62)** — exactly the intended set: no-dot/no-prefetch, open-fires-no-request,
  manual-query-params, empty-result message, patient-switch reset, independent-picks
  (updated to ride the manual query first). Log `/tmp/us-web-red.log`.
- GREEN: same command → exit 0, **62 passed (62)**. One interim failure
  (`getByText('检查时间')` — loose text node shared with the `·` separator, getNodeText
  joins siblings) fixed by wrapping the time segment in its own span. Log
  `/tmp/us-web-green2.log`.
- 2.3: `pnpm build` → exit 0 (`/tmp/us-web-build.log`). `pnpm test` → 1 failed / 767
  passed — the known worker-race flake (`us-registration-page` birth-date backfill,
  unrelated file); credential protocol applied: single-file rerun 123/123 exit 0, then
  `pnpm vitest run --no-file-parallelism` → **768/768, 44 files, exit 0**
  (`/tmp/us-web-full-test.log`, `/tmp/us-web-reg-single.log`, `/tmp/us-web-full-serial.log`).

## Files changed (all committed in aa04547)

- `lumen-web/src/api/us-report.ts`
- `lumen-web/src/pages/us/report/HistorySideRail.tsx`
- `lumen-web/src/test/us-report-page.test.tsx` (updated dot test + independent-picks
  preamble, new `openSameNameDrawer`/`pickSameNameWindow` helpers + 4 new cases)

## Self-review findings

- Acceptance scenarios: all 4 NEW scenarios covered by tests (open-no-query, picked-window
  request + 检查时间 rows, empty message, patient-switch reset); history 诊断时刻 label
  asserted in the manual-query test. 7 carried scenarios green (compare/selection
  mechanics untouched — ReportCompareDrawer and pick logic unmodified).
- no-data-no-display: hint + empty result are bare text divs (no `Empty` component, no
  compare button when nothing to pick); null time renders no segment.
- Shared worktree: a parallel session's uncommitted dock feature (`report/index.tsx` +
  35 test-file lines) was NOT mine. Commit staged selectively: the other session's two
  test hunks were temporarily reverted, staged, and restored after `git add` — verified
  the committed test file contains only my hunks (no `innerWidth` pin) and the remaining
  working diff is exactly their 35 lines for that session to commit.
- Both drawers' bodies re-render with panel-derived closures while hidden (pre-existing
  `listBody` pattern, unchanged hazard profile); correctness holds at open time and every
  test scopes to the open drawer.

## Pending

- Task 3.1 (real-backend browser pass) belongs to the user gate — not started here.
