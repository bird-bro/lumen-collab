---
verify:
  change: pdf-archive-latest-pending
  date: 2026-12-11
  overall: PASS
  stacks:
    backend:
      L1: PASS
      L2: "6/6"
      L3: PASS
---

# Verification: pdf-archive-latest-pending

## Stack: backend

| Layer | Status | Detail |
|:---|:---|:---|
| L1 build | PASS | `./mvnw compile -q` (JDK 11); exit=0; logs/build-backend.log |
| L2 spec | 6/6 | all scenarios IMPLEMENTED |
| L3 tests | PASS | `./mvnw test -q` full reactor suite; exit=0, 0 failures; logs/test-backend.log |

## Scenario alignment (specs/exam-report delta — Versioned PDF Archive)

| Scenario | Status | Evidence |
|:---|:---|:---|
| Re-completion appends a new version and keeps history | IMPLEMENTED | UsReportLifecycleServiceImpl.java:270-296 (prior.version+1 insert, afterCommit archive); test `reSignAfterReopenAppendsANewVersionAndKeepsHistory` (v1 url untouched) |
| Latest archive read answers the newest archived version | IMPLEMENTED | UsReportPdfArchiveServiceImpl.java:121-143 (newest row by version desc, row's own fields); test asserts version+ARCHIVED+url+generatedTime |
| A pending newest row answers a null url and never an older url | IMPLEMENTED | impl drops the ARCHIVED filter — the PENDING row's null pdf_url returns verbatim; test inserts PENDING over ARCHIVED v1 → version 2 + PENDING + null url |
| A failed newest row answers a null url with no fallback | IMPLEMENTED | same impl face; test updates the row to FAILED over ARCHIVED v1 → FAILED + null url |
| Nothing archived answers null | IMPLEMENTED | impl: no instance / no version rows → null carrier; test asserts the never-signed null carrier |
| Version rows are per instance and ordered | IMPLEMENTED | UsReportLifecycleServiceImpl.java:277-285 (1-based per instance, trigger_source/generated_by/generated_time); V69 DDL; tests assert SUBMIT / COMPOUND_PRINT triggers |

## Notes

- The verify round surfaced three PRE-EXISTING test-source defects (none touched by this
  change's production diff); fixed in the same batch per the test-debt ruling:
  1. `UsIntegrationTestBase` `@MockBean Executor` was type-ambiguous against framework
     ThreadPoolConfig's trio + `pdfArchiveExecutor` — the archive suite could not load since
     da22ef9; pinned `name = "pdfArchiveExecutor"`.
  2. `UsReportPrintApiTests.compoundPrintOnBlankFindingsRefusesBeforeAnyStateChange` counted
     `us_report_print_log`/`us_report_pdf_version` GLOBALLY expecting 0 — cross-session orphan
     rows on the shared test server (7) broke it even in isolation; counts now scope to the
     seeded order's report_id.
  3. `UsRegistrationApiTests` walk-in anchor asserted a 1s `booking_time`↔`create_time`
     window — full-suite JVM load exceeded it (passes in isolation); widened to 5s, still
     catching a wrong/missing anchor.
- Targeted class run: `UsReportPrintArchiveTests` 7/7 green (logs/test-backend.log covers the
  final full-suite state).

Overall: PASS
