# Design

## UI

The 危急值 tile opens an AntD modal with a required free-text input. The modal shows the live
event when present. Submitting replaces a pending REPORTED description or reports a new one; a
CONFIRMED event is display-only and refuses re-report.

## State

`ReportInstanceView.criticalValue` is the only source of truth. The page removes the local
`criticalReported` boolean. On submit success it patches `instance`, `rows`, and closes the
modal.

## Degradation

Blank or over-length input keeps submit disabled; a backend refusal keeps the modal open and
surfaces the unified API error.

## Contract

The client uses the backend contract in `openspec/coordination/us-report-critical-value.md`.
No mock data or fabricated confirmation state.
