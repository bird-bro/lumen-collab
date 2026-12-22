# Tasks

## 1. Compare candidate contract and query

- [x] 1.1 Add failing API/service tests for paged compare candidates: only `COMPLETED`/`PRINTED`, signed-time ordering, cross-patient scope, and response list fields
- [x] 1.2 Add failing tests for keyword OR-match, exam-item contains match, and inclusive/one-sided booking window behavior
- [x] 1.3 Add the candidate query DTO/page DTO, paged join mapper query, and `UsReportCompareService.search` implementation
- [x] 1.4 Add controller `GET /api/v1/us/reports/compare/candidates` behind `us:report:history`; verify candidate API tests green

## 2. Compare detail contract

- [x] 2.1 Add failing API/service tests for compare detail of `COMPLETED` and `PRINTED`, including image ordering and lock-free read assertions
- [x] 2.2 Add failing tests that missing/unsigned reports refuse the not-found shape and leave status/lock unchanged
- [x] 2.3 Implement `UsReportCompareService.readDetail` and controller `GET /api/v1/us/reports/compare/{reportId}` behind `us:report:history`
- [x] 2.4 Verify the existing history detail tests still pass unchanged

## 3. Backend regression and verification

- [x] 3.1 Run the affected US report test classes and the lumen-us module suite; redirect output to a log and record exit code + counts
- [x] 3.2 Run `./mvnw test -q` from `lumen-sev`; record exit code + counts + log path
- [x] 3.3 Update the coordination registry status/verify links after backend verification

## Workflow follow-up

- Wait for frontend verify PASS before batch archive.
