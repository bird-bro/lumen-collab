# Tasks

## 1. Backend — history read booking window (lumen-us)

- [x] 1.1 `GET /us/reports/history` gains optional `bookingStart`/`bookingEnd` (`yyyy-MM-dd`): controller handler optional params, service NEW overload `listHistory(patUid, name, bookingStart, bookingEnd)` (2-arg delegates with nulls, never edited), mapper window predicate `booking_time BETWEEN [start 00:00:00, end 23:59:59]` applied mode-agnostically. Tests in `UsReportHistoryApiTests`: window bounds inclusive (first/last day hit, day-before/day-after excluded), absent-params regression. Verify: suite green from IDEA (mvnw never run by agent; tests never block progress).
- [x] 1.2 `ReportHistoryItem` (backend DTO) gains `bookingTime`; the history query selects the order's `booking_time`. Test asserts returned rows carry bookingTime in both modes. Verify: same suite green from IDEA.

## 2. Frontend — same-name manual query (lumen-web)

- [x] 2.1 `src/api/us-report.ts`: `listReportHistory` query type gains `bookingStart?`/`bookingEnd?`; `ReportHistoryItem` gains `bookingTime: string | null`. Verify: `pnpm build` (tsc) exits 0.
- [x] 2.2 `HistorySideRail.tsx`: delete the same-name `Badge dot` + the page-entry name prefetch (history prefetch/dot stay); same-name drawer renders the unqueried empty state (hint + day-granularity RangePicker + 查询 disabled until both days picked); 查询 fetches `listReportHistory({ name, bookingStart, bookingEnd })`; empty result shows 「该时间段内无同名检查」; patient switch resets results/dates/picks to unqueried; same-name rows' time column shows `bookingTime` labeled 检查时间, history rows keep `signedAt` labeled 诊断时刻. Tests in `us-report-page.test.tsx`: no same-name dot / open fires no request / manual query carries the picked window params / empty-result message / patient-switch reset. Verify: vitest green.
- [x] 2.3 Regression: `pnpm build` + full `pnpm test` exit 0.
- [x] 2.4 Same-name picker carries the house preset family (今天/昨天/近7天/近30天, 近N天 = N days including today) via the SHARED `src/utils/date-presets.ts` source; the four existing page-local `rangePresets` consts (registration/worklist/logs/report) re-point to it, logs converges from its 今日+本月 outlier (user ruling: all date query controls share ONE set); query strip styled as a filled toolbar band (design tokens); same-name drawer body padding 6px (历史 drawer untouched). Verify: preset RED→GREEN case; 197/197 across us-report/logs/registration suites; `pnpm build` exit 0.
- [x] 2.5 Pick-and-go: a COMPLETED range (manual or preset) fires the query immediately; 查询 button removed (loading = spinner in the query band); clearing the picker returns the panel to unqueried; patient-switch loading-release guard re-verified on the Spin marker. Verify: rewritten vitest cases; file suite green; `pnpm build` exit 0.

- [x] 2.6 Logs pick-and-go rollout: the log page's date range fires `runQueryWith` on completion AND clear (preset or manual), `runQuery` extracted; 类别/账号 keep the 查询 button; registration/worklist verified already auto-querying on `filters` (no change). Delta `specs/web-system-console/spec.md` (ADDED Uniform Date Query Controls). Verify: logs preset/clear tests without the button click (RED 2 failed → GREEN 10/10); `pnpm build` exit 0.

## 3. Cross-stack verification

- [x] 3.1 Real-backend pass (pnpm dev proxy, no mock layer): open 同名检查 → empty state, no auto request; query a window → rows fall inside it and show 检查时间; 历史 drawer unchanged. Verify: user confirms in browser.
