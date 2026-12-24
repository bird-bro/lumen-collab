# Proposal

## Why

The US report surface aggregates only public templates. The right panel therefore misses the
个人 scope, and the 存模板 action has no backend contract. Doctors cannot persist the current
report's section/prose work as their own reusable template.

## What Changes

- Add US-facing personal template reads and save:
  - `GET /api/v1/us/report-templates/personal/tree`
  - `GET /api/v1/us/report-templates/personal/{id}/content`
  - `POST /api/v1/us/report-templates/personal`
- Add explicit internal personal read/create endpoints in `lumen-system`; keep the existing
  public-only internal endpoints unchanged.
- Bind all personal rows to the caller's uid server-side.
- Permit personal content reads for both structured and prose template rows; prose rows
  answer an empty section skeleton plus the prose pair.
- Validate an optional parent as the same owner's personal folder and validate/save content
  through the existing template-content rules.

## Capabilities

### New Capabilities

- none

### Modified Capabilities

- `exam-report`: add the personal-scope report-template aggregation and save action.
- `exam-setting`: add machine-facing personal template reads and private create for the US
  service.

## Impact

- `lumen-us` report-template controller/service/DTOs and Feign client.
- `lumen-system` setting internal controller/service/DTOs.
- No schema migration; `rep_temp` already stores public/personal rows and structured v3
  content.
