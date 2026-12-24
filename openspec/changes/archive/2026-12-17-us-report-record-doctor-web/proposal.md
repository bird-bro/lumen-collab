# Proposal: us-report-record-doctor-web

## Why

The workbench's 记录医生 slot is a non-interactive placeholder and the signed report has no
backend-provided identity display, so doctors cannot see or correct the recording operator.

## What Changes

- Add typed clients for the record-doctor options read and the record-doctor update.
- Replace the static 记录医生 slot with a searchable Select while the report is editable;
  a successful selection refreshes the instance identity; failures keep the prior value.
- Show backend-resolved 记录医生 / 诊断医生 names and 诊断时间 once the report is signed;
  unsigned reports show the current operator as the default picker value and the existing
  submit placeholders.
- Keep the picker read-only after signing.

## Capabilities

### New Capabilities

(none)

### Modified Capabilities

- `web-us-station`: Report Workbench sign strip gains the live record-doctor picker and
  signed-identity display.

## Impact

- Frontend: `src/api/us-report.ts`, `src/pages/us/report/index.tsx`, and report page tests.
- Backend dependency: `us-report-record-doctor-sev` contract; built against the real backend
  with no mock layer.
