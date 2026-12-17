# Proposal: us-report-record-doctor-sev

## Why

The report workbench cannot record who recorded a report: the 记录医生 slot is static, the
selected identity is not persisted, and the print sign strip is blank. A report lifecycle needs
this as auditable operator metadata.

## What Changes

- `us_report` gains an additive `record_by` uid column.
- `GET /api/v1/us/reports/record-doctor-options` returns the enabled, record-doctor-eligible
  users for the report workbench.
- `PUT /api/v1/us/reports/{orderId}/record-doctor` persists the selected uid only while the
  report is IN_DIAGNOSIS and the caller owns the lock, and logs a dedicated operation row.
- `ReportInstanceView` carries `recordBy`, `recordByName`, and `signedByName`; sign responses
  never require the browser to guess identities.
- Submit keeps an explicit record doctor or falls back to the submitting operator. Abandon
  clears `record_by`; reopen preserves it.
- Report print data fills `recordDoctor` and `recordDoctorSig` from the selected user.

## Capabilities

### New Capabilities

(none)

### Modified Capabilities

- `exam-report`: Report Instance Lifecycle gains record-doctor selection, submit fallback,
  abandon clearing, instance-view identity fields, and the doctor-options read.

## Impact

- Backend: `lumen-us` report domain plus the kernel report instance; one Flyway migration;
  lifecycle service/controller/DTO/mapper; operation log; print data assembly; API tests.
- Frontend dependency: the real endpoint contract only; no breaking change to existing report
  endpoints.
