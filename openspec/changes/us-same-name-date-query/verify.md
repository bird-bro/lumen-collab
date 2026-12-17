---
verify:
  change: us-same-name-date-query
  date: 2026-12-17
  overall: FAIL
  stacks:
    backend:
      L1: PASS
      L2: "5/5"
      L3: FAIL
    lumen-web:
      L1: PASS
      L2: "13/13"
      L3: PASS
---

# Verification: us-same-name-date-query

## L1 Build

| Stack | Command | Exit | Log |
|:--|:--|:--|:--|
| backend | `./mvnw compile -q` (JDK 11) | 0 | logs/build-backend.log |
| lumen-web | `pnpm build` | 0 | logs/build-lumen-web.log |

## L2 Spec alignment — 18/18 IMPLEMENTED

### exam-report (backend)

| Scenario | Status | Evidence |
|:--|:--|:--|
| History lists this patient's completed reports | IMPLEMENTED | UsReportHistoryServiceImpl.java:191 (own wrapper) + ownModeWindowAppliesModeAgnostically |
| Same-name query returns other patients sharing the name | IMPLEMENTED | UsReportHistoryServiceImpl.java:208 (same-name wrapper, `patient_snapshot->>'name' = ? AND patient_uid <> ?`) |
| Booking window bounds the result inclusively | IMPLEMENTED | UsReportHistoryServiceImpl.java:96-100 (exact `[00:00:00, 23:59:59]` via `.toInstant()`) + :213 `applyBookingWindow`; sameNameWindowBoundsInclusively (W1 anchor-discrimination fixture: signed_at in-window vs booking_time out) |
| Absent booking params keep current behavior | IMPLEMENTED | UsReportHistoryServiceImpl.java:95 (both-present guard, lone param = unbounded); absentOrLoneBookingParamsKeepTheResultUnbounded |
| Rows carry the booking time | IMPLEMENTED | ReportHistoryItem.java:64 + UsReportHistoryServiceImpl.java:143; exact `yyyy-MM-dd HH:mm:ss` assertions in both modes |

### web-us-station (frontend)

| Scenario | Status | Evidence |
|:--|:--|:--|
| Checking history rows enables the compare drawer | IMPLEMENTED | HistorySideRail.tsx:563-570,611 (carried; displayed-row pick counting) |
| Hiding and restoring report panels | IMPLEMENTED | ReportCompareDrawer.tsx:121,128,202 (carried) |
| Measure sections render per panel | IMPLEMENTED | ReportCompareDrawer.tsx:244-257 (carried) |
| 贴图 thumbnails preview per panel | IMPLEMENTED | ReportCompareDrawer.tsx:283 (carried) |
| 插入 appends the picked report's prose pair | IMPLEMENTED | ReportCompareDrawer.tsx:216 (carried) |
| 替换 overwrites behind confirm | IMPLEMENTED | ReportCompareDrawer.tsx:210 (carried) |
| Write-back hides without an editable surface | IMPLEMENTED | ReportCompareDrawer.tsx:204 (`editable && hasWritePair`) |
| Same-name opens without querying | IMPLEMENTED | HistorySideRail.tsx:462 (patUid-only prefetch; no name call), :1006 (only 历史 carries a Badge; 同名 dotless), :644 (unqueried hint) |
| Picking the window fires the query | IMPLEMENTED | HistorySideRail.tsx:522-533 (`handleSameNameRange` fires on completed range — pick-and-go, no 查询 click) + :534; presets ride the shared `utils/date-presets.ts:9-16` family |
| Same-name empty result | IMPLEMENTED | HistorySideRail.tsx:648 (bare 「该时间段内无同名检查」) |
| Patient switch resets the same-name panel | IMPLEMENTED | HistorySideRail.tsx:503 (token bump + loading release + results/dates/picks clear) |

### web-system-console (frontend)

| Scenario | Status | Evidence |
|:--|:--|:--|
| Completing the date range fires the query | IMPLEMENTED | logs/index.tsx:98,209 (`runQueryWith(next)` on the picker onChange — pick-and-go) |
| Clearing the date range re-queries without bounds | IMPLEMENTED | logs/index.tsx:203-209 (cleared pair → re-query without bounds) |

## L3 Tests

| Stack | Command | Exit | Detail |
|:--|:--|:--|:--|
| backend | `./mvnw test -q` (full reactor) | **1** | 830 tests: the ONLY failing class is `UsReportRecordDoctorApiTests` (5 run / 3 failures) — an UNTRACKED test class belonging to the parallel session's in-flight record-doctor work (untracked `RecordDoctorOption.java`/`UpdateRecordDoctorRequest.java` + modified lifecycle/controller in the working tree; its owner-selection case hits a 500 from the half-wired implementation). Every COMMITTED class is green — `UsReportHistoryApiTests` 13/13; the 3 failures never intersect this change's surface. |
| lumen-web | `pnpm test` | 1 → **0** | First parallel run: 769/770 — the known worker-race pollution flake family (us-registration-page birthdate case, isolated rerun 123/123 green); serial rerun `pnpm test -- --no-file-parallelism` = **770/770 exit 0** (batch-7 credential protocol). |

## Issues

1. **L3 backend FAIL is foreign-WIP attribution, not this change.** The failing test class is untracked (not part of any commit of this change) and exercises a record-doctor surface this change never touches. Resolution paths: (a) wait for the parallel session to commit its WIP, re-verify, archive clean; or (b) exclude the foreign class from the credential run and archive with a scoped commit — both need the user's call, since the shared worktree also carries their uncommitted backend edits.
2. **Parallel-session sweep incident (history, not blocking):** commit `1fb9a6c` (unification) swept the parallel session's then-uncommitted dock-feature hunks in `lumen-web/src/pages/us/report/index.tsx` + `us-report-page.test.tsx` into this change's commit. Content compiles and is covered by the green suite; attribution is mixed.
3. Frontend first-run flake isolated-green per protocol; serial credential 770/770.
