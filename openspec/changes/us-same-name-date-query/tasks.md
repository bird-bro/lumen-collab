# Tasks

## 1. Backend — history read booking window (lumen-us)

- [x] 1.1 `GET /us/reports/history` gains optional `bookingStart`/`bookingEnd` (`yyyy-MM-dd`): controller handler optional params, service NEW overload `listHistory(patUid, name, bookingStart, bookingEnd)` (2-arg delegates with nulls, never edited), mapper window predicate `booking_time BETWEEN [start 00:00:00, end 23:59:59]` applied mode-agnostically. Tests in `UsReportHistoryApiTests`: window bounds inclusive (first/last day hit, day-before/day-after excluded), absent-params regression. Verify: suite green from IDEA (mvnw never run by agent; tests never block progress).
- [x] 1.2 `ReportHistoryItem` (backend DTO) gains `bookingTime`; the history query selects the order's `booking_time`. Test asserts returned rows carry bookingTime in both modes. Verify: same suite green from IDEA.

## 2. Frontend — same-name manual query (lumen-web)

- [x] 2.1 `src/api/us-report.ts`: `listReportHistory` query type gains `bookingStart?`/`bookingEnd?`; `ReportHistoryItem` gains `bookingTime: string | null`. Verify: `pnpm build` (tsc) exits 0.
- [x] 2.2 `HistorySideRail.tsx`: delete the same-name `Badge dot` + the page-entry name prefetch (history prefetch/dot stay); same-name drawer renders the unqueried empty state (hint + day-granularity RangePicker + 查询 disabled until both days picked); 查询 fetches `listReportHistory({ name, bookingStart, bookingEnd })`; empty result shows 「该时间段内无同名检查」; patient switch resets results/dates/picks to unqueried; same-name rows' time column shows `bookingTime` labeled 检查时间, history rows keep `signedAt` labeled 诊断时刻. Tests in `us-report-page.test.tsx`: no same-name dot / open fires no request / manual query carries the picked window params / empty-result message / patient-switch reset. Verify: vitest green.
- [x] 2.3 Regression: `pnpm build` + full `pnpm test` exit 0.
- [x] 2.4 Same-name picker quick presets (今天/昨天/最近7天, 最近7天 = 7 days including today) filling the control without firing a request; query strip styled as a filled toolbar band (design tokens); same-name drawer body padding 6px (历史 drawer untouched). Verify: preset RED→GREEN case in `us-report-page.test.tsx`; file 64/64; `pnpm build` exit 0.

## 3. Cross-stack verification

- [ ] 3.1 Real-backend pass (pnpm dev proxy, no mock layer): open 同名检查 → empty state, no auto request; query a window → rows fall inside it and show 检查时间; 历史 drawer unchanged. Verify: user confirms in browser.
