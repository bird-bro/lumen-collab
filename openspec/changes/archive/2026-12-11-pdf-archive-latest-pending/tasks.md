# Tasks

## 1. Backend (lumen-us)

- [x] 1.1 TDD red: `UsReportPrintArchiveTests` — latest-read scenarios for the new face:
      PENDING newest (older ARCHIVED exists) answers version/PENDING/null url; FAILED newest
      answers version/FAILED/null url; ARCHIVED newest answers the url; no rows answers null.
- [x] 1.2 `UsReportPdfArchiveServiceImpl.latestVersion`: drop the ARCHIVED status filter —
      select the newest row by `version` desc of any status; return the row's own fields.
- [x] 1.3 `ReportPdfVersionLatest`: `pdfUrl` nullable by contract; javadoc states the
      newest-row face rule (no older-version fallback).
- [x] 1.4 Green: run the affected suite from IDEA/`mvnw -pl lumen-us -am test`; all scenarios
      pass; no other suite touches the old contract.
