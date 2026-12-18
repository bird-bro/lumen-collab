# Design

## Goals

Give the report surface one auditable critical-value event with a REPORTED → CONFIRMED → CANCELLED
lifecycle, while keeping the existing report lifecycle and print payload additive.

## Data

### `us_report_critical_value` (us schema)

- `id serial PK`
- `order_id integer NOT NULL`
- `report_id integer NOT NULL`
- `critical_text varchar(255) NOT NULL`
- `status varchar(32) NOT NULL` — `REPORTED` / `CONFIRMED` / `CANCELLED`
- `reported_by integer`, `reported_at timestamp NOT NULL`
- `confirmed_by integer`, `confirmed_at timestamp`
- `cancelled_by integer`, `cancelled_at timestamp`
- standard `EntityBase` audit block.
- Live-row partial unique index: `(report_id) WHERE deleted = 0`.

The entity lives in `lumen-core/report` beside the report aggregate and maps to the
consumer-owned us table (the `ReportInstance`/`OrderOperationLog` vendored-DDL pattern).
Superseded REPORTED/CANCELLED events are soft-deleted; CONFIRMED requires explicit
cancellation before it can be replaced.

## API

- `POST /api/v1/us/reports/{orderId}/critical-value`
  - Body: `{ criticalText: string }`.
  - Returns `ReportInstanceView` with `criticalValue`.
- `POST /api/v1/us/reports/{orderId}/critical-value/confirm`
  - Returns `ReportInstanceView` with `criticalValue`.
- `POST /api/v1/us/reports/{orderId}/critical-value/cancel`
  - Revokes REPORTED or CONFIRMED to CANCELLED.
  - Returns `ReportInstanceView` with `criticalValue`.

## Server Rules

- The order must be live and not CANCELLED.
- A live lock on the report must belong to the caller; signed states have no lock.
- The critical description is doctor-entered free text: non-blank after trimming and at most
  255 characters.
- Only REPORTED events may be confirmed; REPORTED/CANCELLED events may be replaced; only
  REPORTED/CONFIRMED events may be cancelled.
- Reporter/confirmed identity comes from the JWT uid; the request never supplies identities.
- REPORT, REPLACE, CONFIRM, and CANCEL append to the existing operation log.

## Migration Note

The draft dictionary experiment was applied as system V69. System V70 removes that catalog;
the report-facing contract now takes free text. US V76 drops the no-longer-used
`critical_code` column. US V77 adds the first-class cancellation pair.

## Print

Build `critical` from the stored `criticalText`; when CONFIRMED, append the confirmation time
in `yyyy-MM-dd HH:mm:ss`. No event continues to produce null.

## Test Strategy

- Failing-first service tests for report, replacement, confirmation, revocation from both
  REPORTED and CONFIRMED, blank refusal, and projection.
- Print tests for live/null critical text.
- API tests for free-text report, pending replacement, confirmation immutability, and blank
  refusal.

## Decisions

1. One live event table rather than report-row booleans — the state and audit pairs are
   explicit and can later gain downstream subscribers.
2. Text is doctor-entered and stored verbatim — historical print output preserves the actual
   finding.
3. No HIS push in this change — the closed loop is local and downstream integration can
   subscribe to the event.
