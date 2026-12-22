# exam-report Delta

## ADDED Requirements

### Requirement: Critical-Value Reporting

The US report surface SHALL report one live critical-value event per report at
`POST /api/v1/us/reports/{orderId}/critical-value`, carrying a doctor-entered critical
description. The server SHALL trim the text, refuse blank input, cap it at 255 characters, and
store it verbatim as the display/history snapshot. A CANCELLED order, missing/dead report, live
report lock held by another operator, or already-CONFIRMED event SHALL refuse the report. A new
report SHALL supersede a live REPORTED or CANCELLED event.

#### Scenario: The operator reports a critical value

- **WHEN** an authorized operator reports a non-blank description for an actionable report
- **THEN** the service stores one live REPORTED event with that description and reporter/time,
  returns the instance view carrying the event, and appends a REPORT operation

#### Scenario: A reported description can be corrected before confirmation

- **WHEN** the same actionable report already has a live REPORTED event and the operator
  reports another non-blank description
- **THEN** the prior event is soft-deleted, the new event becomes live REPORTED, and both the
  supersede and report actions remain auditable through the operation log

#### Scenario: A confirmed event requires explicit revocation first

- **WHEN** an operator reports a description while the report already has a live CONFIRMED
  event
- **THEN** the service refuses direct replacement without creating or replacing the event

#### Scenario: Blank input is refused

- **WHEN** the request omits the description or trims to blank
- **THEN** the service refuses and stores no event

### Requirement: Critical-Value Confirmation

The US report surface SHALL confirm the live REPORTED event at
`POST /api/v1/us/reports/{orderId}/critical-value/confirm`. Confirmation SHALL stamp the
confirmer and confirmation time and transition the live event to CONFIRMED. A CANCELLED order,
missing/dead report, or absent REPORTED event SHALL refuse.

#### Scenario: Clinical receipt is confirmed

- **WHEN** an authorized operator confirms a live REPORTED event
- **THEN** the event becomes CONFIRMED with confirmer/time, the response carries the instance
  view, and a CONFIRM operation is appended

#### Scenario: Confirming without a live report refuses

- **WHEN** the report has no live event or its live event is already CONFIRMED
- **THEN** the service refuses without mutating the event

### Requirement: Critical-Value Revocation

The US report surface SHALL revoke a live REPORTED or CONFIRMED event at
`POST /api/v1/us/reports/{orderId}/critical-value/cancel`. Revocation SHALL set the live event
to CANCELLED and stamp the canceller/time without erasing the description or the prior
report/confirm audit pairs. A CANCELLED event SHALL allow a later new live report. A missing
live event, another live CANCELLED event, CANCELLED order, missing/dead report, or another
operator's report lock SHALL refuse.

#### Scenario: A reported event is revoked

- **WHEN** an authorized operator cancels a live REPORTED event
- **THEN** the event becomes CANCELLED with canceller/time, the response carries the instance
  view, and a CANCEL operation is appended

#### Scenario: A confirmed event is revoked

- **WHEN** an authorized operator cancels a live CONFIRMED event
- **THEN** the event becomes CANCELLED while retaining its confirmation audit pair, and a
  CANCEL operation is appended

#### Scenario: A cancelled event permits a new report

- **WHEN** an operator reports a new description after the live event is CANCELLED
- **THEN** the cancelled event is soft-deleted, the new event becomes live REPORTED, and the
  operation log retains both actions

#### Scenario: Nothing cancellable refuses

- **WHEN** the report has no live event or its live event is already CANCELLED
- **THEN** the service refuses without mutating the event

### Requirement: Critical-Value Instance Projection

Every report instance view SHALL carry `criticalValue` as the live event projection or null.
The projection SHALL include id, description snapshot, state, reporter/time, and, when confirmed or cancelled, the corresponding confirmer/canceller
pair.

#### Scenario: A report without a critical value projects null

- **WHEN** an instance view is built for a report with no live event
- **THEN** `criticalValue` is null

#### Scenario: The live event projects audit metadata

- **WHEN** an instance view is built for a REPORTED or CONFIRMED event
- **THEN** the projection carries the event state and the REPORTED/CONFIRMED/CANCELLED audit pair
