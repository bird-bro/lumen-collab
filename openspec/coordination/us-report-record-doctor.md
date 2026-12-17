# Coordination: us-report-record-doctor

## Problem

The report workbench's sign strip is static. 记录医生 has no editable source of truth, and the
print payload always renders a blank record doctor. The doctor needs an explicit, auditable
record-doctor selection that follows the report lifecycle.

## Shared Design

- `us_report` gains additive `record_by` (uid only). Display names resolve server-side; no
  snapshot name column.
- A report's selected record doctor persists immediately through
  `PUT /api/v1/us/reports/{orderId}/record-doctor` while the report is IN_DIAGNOSIS and the
  caller owns the lock. The update appends a dedicated operation-log row.
- The doctor picker reads `GET /api/v1/us/reports/record-doctor-options`; the web never calls
  the console user-management surface. Options are enabled users permitted as record doctors
  for the US report workbench.
- If no record doctor was picked, submit falls back to the submitting operator, so every signed
  report has a record doctor. Abandon clears the choice; reopen preserves it.
- `ReportInstanceView` carries `recordBy`, `recordByName`, and `signedByName` so the page does
  not infer signed identities from the session profile.
- Print data fills `recordDoctor`/`recordDoctorSig` from the selected user. A missing signature
  image degrades to the name text.
- The workbench's sign strip shows a searchable Select while editable and read-only values
  after signing.

## Cross-domain Ban

Backend owns SQL, service, endpoints, operation logging, print resolution, and tests. Web owns
API clients, sign-strip UI, page tests, and real-backend integration. No stack edits the other.

## Change Registry

| Change | Stack | Scope | Status |
|:--|:--|:--|:--|
| `us-report-record-doctor-sev` | `lumen-sev` | schema, options/update endpoints, lifecycle, operation log, print payload | planned |
| `us-report-record-doctor-web` | `lumen-web` | options client, record-doctor update, sign strip display/tests | planned |

## Decisions

- 2026-12-17: Prefer an immediate explicit selection endpoint over piggybacking on the draft
  PUT; record doctor is lifecycle metadata, not report content.
- 2026-12-17: Do not cache the picker default in localStorage. Unsigned reports default to the
  current operator; submit stamps that operator when no explicit selection exists.
