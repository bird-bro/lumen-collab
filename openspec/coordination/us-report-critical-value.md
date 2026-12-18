# Coordination: US Report Critical Value

> Cross-stack parent for the `/us/report` 危急值 button's empty local toggle. EIS models the
> value as a report boolean; RCP models a closed loop but mixes infectious reporting into the
> same field names. Lumen adopts the closed-loop intent without RCP's naming baggage.

## Why

The diagnosis workbench's 危急值 tile currently mutates only frontend state. It cannot answer
what critical value was reported, who reported it, when it was reported, or whether clinical
staff confirmed receipt. A critical-value report is an auditable clinical event, not a UI flag.

## Shared Design

- The US report surface owns the report-facing contract:
  - `POST /api/v1/us/reports/{orderId}/critical-value` reports the current value.
  - `POST /api/v1/us/reports/{orderId}/critical-value/confirm` confirms the live value.
  - `POST /api/v1/us/reports/{orderId}/critical-value/cancel` revokes the live value.
  - `ReportInstanceView.criticalValue` returns the live event; null means none.
- The event is one live row per report. Superseded REPORTED/CANCELLED rows are soft-deleted;
  the operation log retains the audit trail. CONFIRMED refuses direct re-report and must be
  explicitly revoked first.
- The body carries `criticalText`. The doctor hand-enters the critical description from the
  actual examination; the server trims it, validates it as non-blank, and stores it verbatim as
  the print/history snapshot.
- Lifecycle states: `REPORTED`, `CONFIRMED`, and `CANCELLED`. Reporting stamps reporter/time;
  confirmation stamps confirmer/time; cancellation stamps canceller/time. No frontend toggle
  participates in state.
- Reporting is refused only on a missing/dead report, CANCELLED order, a locked report held by
  another operator, blank or over-long free text, or an already-confirmed event.
- Confirmation is refused on missing/dead report, CANCELLED order, or no live REPORTED event.
- Cancellation is allowed for live REPORTED or CONFIRMED and refused otherwise.
- There is no critical-value dictionary: the wording varies with the finding, so the report
  input is a required free-text field.
- The print `critical` field resolves from the live event's snapshot plus confirmation state;
  CANCELLED prints null.

## Decisions

- 2026-12-17: Follow the RCP closed-loop model, not the EIS boolean; keep infectious reporting
  out of scope.
- 2026-12-18: Use free-text critical description, superseding the draft dictionary-selection
  idea; clinical wording varies and cannot be pre-enumerated reliably.
- 2026-12-17: Store a per-report event rather than adding booleans to the report row; the event
  carries an explicit state and audit pairs.
- 2026-12-18: Persist the doctor-entered description verbatim; print/history uses that
  snapshot, never a lookup label.
- 2026-12-18: Allow revocation of REPORTED and CONFIRMED; keep the prior audit pairs on the
  cancelled event and append a CANCEL operation.
- 2026-12-17: Do not build an HIS push in this change; integration can later subscribe to the
  report event.

## Change Registry

| Stack | Change | Status | Verify |
|:--|:--|:--|:--|
| backend | `us-report-critical-value-sev` | verified | `openspec/changes/us-report-critical-value-sev/verify.md` |
| frontend | `us-report-critical-value-web` | verified | `openspec/changes/us-report-critical-value-web/verify.md` |

## Gate

Verify each stack independently. Batch-archive only after both verify.md results are overall
PASS. Backend implementation lands before the frontend builds against the real API.
