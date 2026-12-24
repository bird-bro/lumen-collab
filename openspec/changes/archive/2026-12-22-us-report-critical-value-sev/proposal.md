# Proposal

## Why

The `/us/report` 危急值 action is a frontend-only toggle. There is no persisted critical value,
reporter/time, or clinical confirmation, so the report cannot support the closed-loop workflow.

## What Changes

- Add a live per-report critical-value event with `REPORTED` / `CONFIRMED` states and audit
  pairs.
- Add report reporting and confirmation under the existing `/api/v1/us/reports/**` surface.
- Accept the doctor-entered critical description as free text and persist it as the
  print/history snapshot.
- Return the live event on `ReportInstanceView` and resolve the print `critical` mark from it.
- Add explicit CANCELLED revocation for REPORTED and CONFIRMED events.
- Record REPORT, REPLACE, CONFIRM, and CANCEL operations in the existing append-only operation
  log.

## Capabilities

### New Capabilities

- none

### Modified Capabilities

- `exam-report`: add the critical-value reporting and confirmation lifecycle to the report
  surface, including the instance and print projections.
- `report-print-pipeline`: source the print critical marker from the live critical-value event
  snapshot instead of the current null placeholder.

## Impact

- `lumen-us` report controller/service/DTOs and print data assembly.
- `lumen-core` report persistence for the consumer-owned critical-value event.
- `lumen-system` migration cleanup for the superseded draft dictionary catalog.
- New us-schema table; no existing public API shape is removed.
