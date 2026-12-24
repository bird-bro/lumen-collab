# Report: us-same-name-date-query — Backend batch (tasks 1.1 + 1.2)

Status: DONE (review minors 1+2 applied; tests pending user IDEA run)

## What was implemented

### Task 1.1 — booking window on the history read
- Controller `UsReportController.history` (L255-278): the existing handler gains two optional
  params `bookingStart`/`bookingEnd` (`@DateTimeFormat(iso = ISO.DATE) LocalDate`) in place —
  D5's documented wire-compatible exception. Javadoc + `@ApiOperation` note the window.
- Service interface `UsReportHistoryService`: NEW overload `listHistory(patUid, name,
  bookingStart, bookingEnd)` (L60-79). The existing 2-arg declaration is byte-identical.
- Impl `UsReportHistoryServiceImpl`: the 2-arg delegates to the 4-arg with nulls (L76-78, the
  brief-mandated delegation); the 4-arg (L80-147) carries the previous body and expands the
  window server-side to exactly `[start 00:00:00, end 23:59:59]` — `atTime(23,59,59)`, never
  `LocalTime.MAX`/`endOfDay` — only when BOTH days are present (D2). The predicate rides BOTH
  existing order-selection wrappers (`applyBookingWindow` helper L196-203) — mode-agnostic (D3).
- Mapper: **no mapper method or statement exists to extend** — see Finding 1. No same-named
  mapper method was created (the D5 hazard is moot).

### Task 1.2 — bookingTime on the rows
- `ReportHistoryItem` gains `private Date bookingTime` — additive, existing fields untouched.
- The impl's row builder sets `.bookingTime(order.getBookingTime())` (L143); the existing
  `ExamOrder` select already loads the column, so no query-shape change was needed.

## TDD evidence
Tests written BEFORE the implementation; per the project adaptation the user runs them from
IDEA — **pending user IDEA run** (`UsReportHistoryApiTests.java`):
- L256-315 `sameNameWindowBoundsInclusively` — first-day + AT-23:59:59 last-day hit,
  day-before/day-after bookings excluded, self exclusion rides; W1's sign moment sits INSIDE
  the window with its booking outside → the filter anchors booking_time, never signed_at
- L317-341 `ownModeWindowAppliesModeAgnostically` — D3's own-mode binding + bookingTime
- L343-372 `absentOrLoneBookingParamsKeepTheResultUnbounded` — no params + lone
  `bookingStart` = unbounded (regression)
- L374-387 `aMalformedBookingDateRefusesTheFrameworkBindingShape` — `bookingStart=not-a-date`
  answers the framework's A0421 type-mismatch envelope (review minor 2)
- L438-467 fixture overload `seedHistoryOrder(..., String bookingTime)`; the 9-arg delegates
  with null, existing call sites untouched
- bookingTime-in-both-modes assertions ride the first two tests (exact `yyyy-MM-dd HH:mm:ss`
  strings — suite idiom per `UsRegistrationApiTests:1828`; Jackson prints that shape via
  `JacksonDateUnifyConfig`).

## Files changed (all under `lumen-sev/lumen-us/src/`)
- main/.../us/report/controller/UsReportController.java
- main/.../us/report/service/UsReportHistoryService.java
- main/.../us/report/service/impl/UsReportHistoryServiceImpl.java
- main/.../us/report/dto/ReportHistoryItem.java
- test/.../us/report/UsReportHistoryApiTests.java

## Self-review findings
1. **Code-map divergence (resolved).** The brief's code map said "Mapper: the history SELECT
   (JOIN style) under `.../us/report/mapper/`" — no such mapper exists: the read composes two
   MyBatis-Plus `LambdaQueryWrapper` queries in the service impl against kernel mappers. The
   predicate rides the existing wrapper queries, honoring D2/D3 and D5's intent (one query
   path, no duplicate statement, no stale-SQL overload hazard); rewriting the working wrapper
   query into a mapper statement would have been overbuild. Revert `aed5ba4` + re-brief if a
   mapper-level implementation was wanted.
2. "Never modify existing public methods" vs the mandated delegation: the 2-arg impl's BODY
   became the delegation (`return listHistory(patUid, name, null, null)`) — signature and
   contract unchanged; the only way "it delegates to the new one" can hold.
3. No other callers of `listHistory` exist (grep-verified) — the controller is the only one
   and now calls the 4-arg overload.
4. Sweep safety: fixtures ride the `USRPT-H` accession + `USRPT患者H` name families —
   hard-deleted by the existing sweep; uid bands 7400-7404 avoid all existing bands.
5. No schema/Flyway change; no new dependency; `booking_time` already on `exam_order` (V59 total).

## Review round (coordinator, 2026-12-16) — minors applied
1. **Minor 1 (applied, commit `829f5d0`)** — W1's signed_at moved inside the window
   (12-03 10:00) while booking_time stays outside (11-30 23:00); its absence pins the anchor
   to booking_time, not signed_at. Assertion message names the discrimination.
2. **Minor 2 (applied, same commit)** — new case `aMalformedBookingDateRefusesTheFrameworkBindingShape`:
   `?bookingStart=not-a-date` (no scope params — binding fails before the controller body)
   asserts code `A0421` + msg `参数格式不匹配` (the framework `GlobalExceptionHandler` L117-125 shape).
3. **Minor 3 (record-only, inherent to D2)** — `atTime(23,59,59)` excludes a sub-second
   last-day booking_time (e.g. 23:59:59.5); accepted as D2's exact-bound contract.

## Tests to run in IDEA (lumen-us module)
1. `UsReportHistoryApiTests.sameNameWindowBoundsInclusively`
2. `UsReportHistoryApiTests.ownModeWindowAppliesModeAgnostically`
3. `UsReportHistoryApiTests.absentOrLoneBookingParamsKeepTheResultUnbounded`
4. `UsReportHistoryApiTests.aMalformedBookingDateRefusesTheFrameworkBindingShape`
5. Regression: the full `UsReportHistoryApiTests` class (all pre-existing cases stay green)

Commits: `aed5ba4` (tasks 1.1+1.2) · `829f5d0` (review minors 1+2) — branch dev-US, no push
