<!--
  Written by the verify step. This is the archive credential. Archive parses `overall`.
  Do not hand-edit; re-run verify to refresh. Keep it compact: no raw logs or source excerpts.
-->
---
verify:
  change: us-same-name-date-query
  date: 2026-12-17
  overall: PASS
  stacks:
    backend:
      L1: SKIP
      L2: "5/5"
      L3: SKIP
    lumen-web:
      L1: PASS
      L2: "13/13"
      L3: PASS
---

# Verification: us-same-name-date-query

Overall: **PASS**

## Stack Summary

| Stack | L1 Build | L2 Spec | L3 Tests | Log |
|:--|:--|:--|:--|:--|
| backend | SKIP | 5/5 | SKIP | — (user ruling 2026-12-03/09: agent never runs mvnw; compile + suite run in the user's IDEA — tasks 1.1/1.2 record the suite green) |
| lumen-web | PASS | 13/13 | PASS | logs/build-lumen-web.log · logs/test-lumen-web.log |

- lumen-web L1: `pnpm build` exit=0.
- lumen-web L3: `pnpm test` exit=0 — 44 files / **775 tests passed**.
- Real-backend browser pass (task 3.1): user-confirmed before this verify run.

## Scenario Alignment

### exam-report (backend — lumen-us report domain)

| Scenario | Status | Evidence |
|:--|:--|:--|
| History lists this patient's completed reports | IMPLEMENTED | UsReportHistoryServiceImpl.java:187-192 (own mode, no modality filter), :130-132 (newest first); test UsReportHistoryApiTests.java:100 |
| Same-name query returns other patients sharing the name | IMPLEMENTED | UsReportHistoryServiceImpl.java:201-209 (snapshot-name eq + `ne` selfUid); test UsReportHistoryApiTests.java:175 |
| Booking window bounds the result inclusively | IMPLEMENTED | UsReportHistoryServiceImpl.java:95-101 (`[00:00:00, 23:59:59]` expansion), :213-217 (`between` predicate, mode-agnostic); test UsReportHistoryApiTests.java:258 (W1 signed-inside/booked-outside excluded — anchors booking_time, not signed_at; 12-01 08:00 in-window) |
| Absent booking params keep current behavior | IMPLEMENTED | UsReportHistoryServiceImpl.java:76-79 (2-arg delegates nulls, never edited), :95 (both-present guard); test UsReportHistoryApiTests.java:337 |
| Rows carry the booking time | IMPLEMENTED | UsReportHistoryServiceImpl.java:143 (`.bookingTime(order.getBookingTime())`); UsReportController.java:280-288 (`@DateTimeFormat(iso=DATE)` params); test UsReportHistoryApiTests.java:301-302 |

### web-us-station (HistorySideRail.tsx)

| Scenario | Status | Evidence |
|:--|:--|:--|
| Checking history rows enables the compare drawer (carried) | IMPLEMENTED | HistorySideRail.tsx:563,611 (openCompare / 对比 button); test us-report-page.test.tsx:864 — unchanged per `--diff`, archived credential us-report-record-doctor |
| Hiding and restoring report panels (carried) | IMPLEMENTED | test us-report-page.test.tsx:944 |
| Measure sections render per panel (carried) | IMPLEMENTED | test us-report-page.test.tsx:1003 |
| 贴图 thumbnails preview per panel (carried) | IMPLEMENTED | test us-report-page.test.tsx:1055 |
| 插入 appends the picked report's prose pair (carried) | IMPLEMENTED | test us-report-page.test.tsx:1077 |
| 替换 overwrites behind confirm (carried) | IMPLEMENTED | test us-report-page.test.tsx (替换 confirm case, same suite; :1407 covers the not-editable gate) |
| Write-back hides without an editable surface (carried) | IMPLEMENTED | HistorySideRail.tsx:371,380,1044 (editable prop gate); test us-report-page.test.tsx:1407 |
| Same-name opens without querying | IMPLEMENTED | HistorySideRail.tsx:397-398,456-458 (no prefetch, no dot), :1006-1008 (Badge dot = history rows only); tests us-report-page.test.tsx:1183,1429 |
| Picking the window fires the query | IMPLEMENTED | HistorySideRail.tsx:521-530 (completed range → immediate query; clear → unqueried), :532-551 (name + bookingStart/bookingEnd yyyy-MM-dd), :637 (shared `rangePresets()`), :594-600 (rows show 检查时间 bookingTime; history keeps 诊断时刻 signedAt); tests us-report-page.test.tsx:1197,1249 |
| Same-name empty result | IMPLEMENTED | HistorySideRail.tsx:648 (「该时间段内无同名检查」); test us-report-page.test.tsx:1234 |
| Patient switch resets the same-name panel | IMPLEMENTED | HistorySideRail.tsx:496-511 (results/dates/picks cleared, token bump orphans in-flight, loading released); test us-report-page.test.tsx:1277 |

### web-system-console (system/logs)

| Scenario | Status | Evidence |
|:--|:--|:--|
| Completing the date range fires the query | IMPLEMENTED | logs/index.tsx:199 (shared `rangePresets()`), :200-210 (onChange → `runQueryWith`, no 查询 click); tests logs-page.test.tsx:162,208 (近7天 = [today-6, today]) |
| Clearing the date range re-queries without bounds | IMPLEMENTED | logs/index.tsx:205 (dateRange null branch), :209 (`runQueryWith` on clear); test logs-page.test.tsx:229 |

## Issues

None.

## Next

- PASS → `/opsx:archive us-same-name-date-query`.
