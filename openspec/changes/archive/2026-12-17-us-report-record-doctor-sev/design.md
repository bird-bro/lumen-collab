# Design: us-report-record-doctor-sev

## Goals

Make the report's 记录医生 a lifecycle-owned operator fact, not UI state. Selection is immediate,
auditable, server-validated, and print-resolved.

## Decisions

### D1 — `record_by` is report metadata

`us_report` gains `record_by integer NULL`. The content document does not change, so history
compare snapshots and template apply remain byte-equal. No `record_by_name` column: names resolve
through the existing system user-directory Feign seam, avoiding stale snapshots and avoiding
frontend-supplied display names.

### D2 — dedicated options + update endpoints

- `GET /api/v1/us/reports/record-doctor-options` is gated by `us:report:enter`.
- `PUT /api/v1/us/reports/{orderId}/record-doctor` is gated by `us:report:draft` (the same
  editable report surface), guarded by owner + IN_DIAGNOSIS, and returns the refreshed view.
- The provider side adds the slim enabled-user read to the internal system user directory;
  the Feign client adds a new method (existing methods stay untouched).

The options list is v1 enabled live users. A narrower role/department policy can be introduced
later without changing the wire shape.

### D3 — conditional SQL, not updateById

The update and lifecycle writes use owner/stage-pinned mapper SQL:

- selection: `record_by = :uid`, `lock_owner_uid = :me`, `status = 'IN_DIAGNOSIS'`
- submit: `record_by = COALESCE(record_by, :operatorUid)`
- abandon: `record_by = NULL`

A zero-row conditional update is the same lock-conflict signal as draft/submit/abandon.

### D4 — view names resolve server-side

`ReportInstanceView` adds `recordBy`, `recordByName`, and `signedByName`. `UsReportViews`
gains a resolver-aware overload (the existing three-argument assembly stays and delegates), and
both lifecycle/image call sites use the resolver-aware form. Missing/degraded directory reads
return null names rather than guesses.

### D5 — operation logging is dedicated

`SET_RECORD_DOCTOR` logs structured `记录医生` before/after display names where resolvable and
uid-bearing detail. Same-selection updates no-op without a log row. The update joins the caller's
transaction.

### D6 — print uses the selected user

`UsReportPrintData.signing` resolves `record_by` through the user directory and fills
`recordDoctor`/`recordDoctorSig`. No signature path renders name-only.

## Tests

Run from IDEA in `lumen-us`:

- `UsReportRecordDoctorApiTests` (new suite)
- Regression: `UsReportLifecycleApiTests`, `UsReportImageApiTests`, `UsReportPrintApiTests`,
  `UsReportPrintSchemaTests`, `UsReportSchemaTests`
