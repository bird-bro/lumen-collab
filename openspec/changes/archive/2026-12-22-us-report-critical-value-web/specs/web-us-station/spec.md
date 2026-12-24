# web-us-station Delta

## ADDED Requirements

### Requirement: Diagnosis Critical-Value Action

The diagnosis action bar SHALL replace the critical-value local toggle with a backend-backed
action. Clicking the action SHALL open a critical-value dialog with a required doctor-entered
description; submitting the dialog SHALL call the backend critical-value endpoint and patch the
page from the returned instance view. The narrow-viewport 更多操作 item SHALL use the same
action.

#### Scenario: The operator reports a critical value

- **WHEN** the operator enters a non-blank description and confirms the dialog
- **THEN** the client submits that text to the backend and updates the tile from the returned
  `criticalValue` state

#### Scenario: Blank input cannot submit

- **WHEN** the description is absent or trims to blank
- **THEN** the dialog keeps submit disabled rather than sending an empty event

### Requirement: Critical-Value State Rendering

The action SHALL render NONE, REPORTED, CONFIRMED, and CANCELLED distinctly from the returned
event. A REPORTED state SHALL identify the description and pending confirmation; a CONFIRMED
state SHALL identify the description, confirmation time, and revocation affordance; a CANCELLED
state SHALL identify the revoked description and cancellation time. The action SHALL never
maintain a local reported flag as the source of truth.

#### Scenario: A reported value remains visible after remount

- **WHEN** the report page remounts with a live REPORTED event
- **THEN** the action renders the reported state from the backend instance, not a fresh local
  false

#### Scenario: A confirmed value can be revoked

- **WHEN** the returned event is CONFIRMED and the operator chooses revocation
- **THEN** the client calls the backend cancellation endpoint and updates the tile from the
  returned CANCELLED event

#### Scenario: A cancelled value renders its revocation

- **WHEN** the returned event is CANCELLED
- **THEN** the action identifies the revoked description and cancellation time without the
  active red reported styling
