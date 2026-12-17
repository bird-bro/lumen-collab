# Proposal: us-same-name-date-query

## Why

The same-name drawer auto-queries ALL same-name reports on page entry (pure name match) and the rail button shows a red dot fed by that prefetch. Same-name patients are plentiful, so the dot carries no signal, and the unconditional full-list fetch is wasted load. The doctor needs a bounded, on-demand read: pick a date window, then query.

## What Changes

- Same-name rail button loses its red-dot badge (历史检查 keeps its dot); the page-entry same-name prefetch (`name` query) is removed.
- The same-name drawer opens empty and gains a day-granularity date range control plus a manual 查询 button; requests fire only on explicit query, filtering by 检查时间 `booking_time` (inclusive day bounds).
- Same-name list rows display 检查时间 (`bookingTime`) — the filter anchor — replacing the 诊断时刻 display; the history drawer keeps 诊断时刻.
- `GET /api/v1/us/reports/history` gains optional `bookingStart`/`bookingEnd` query params (yyyy-MM-dd, inclusive); absent params keep current behavior (history mode unaffected). Response rows gain an additive `bookingTime` field.
- Patient switch resets the same-name drawer to the unqueried state (results, dates, picks cleared).

## Capabilities

### New Capabilities

(none)

### Modified Capabilities

- `exam-report`: Cross-Order History Read — optional booking-time window params on the history read (both modes) and `bookingTime` in the returned rows.
- `web-us-station`: History Compare Side Rail — same-name button without red dot; same-name panel becomes a pick-and-go date-range query (default empty state, house preset family).
- `web-system-console`: Uniform Date Query Controls — the log page's date control joins the house preset family and fires on completion/clear (pick-and-go).

## Impact

- Backend: `lumen-us` report domain — history controller/service/mapper (additive params + `bookingTime` column read; service overload per never-modify rule), history API tests.
- Frontend: `lumen-web` US report page — `HistorySideRail.tsx` (badge, prefetch, same-name drawer query form, row time column), `src/api/us-report.ts` param types, page tests.
- Wire compatibility: additive optional params + additive response field; no breaking change.
