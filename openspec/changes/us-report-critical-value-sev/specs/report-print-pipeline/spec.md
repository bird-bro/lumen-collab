# report-print-pipeline Delta

## ADDED Requirements

### Requirement: Print Critical-Value Mark

The print report payload SHALL set `critical` from the live critical-value event. A report
without a live event SHALL leave the marker null. A REPORTED event SHALL render its display
snapshot; a CONFIRMED event SHALL render its display snapshot with the confirmation time; a
CANCELLED event SHALL leave the marker null.

#### Scenario: The print payload uses the critical-value snapshot

- **WHEN** the print view is built for a report with a live critical-value event
- **THEN** `critical` is the event's stored display snapshot, and CONFIRMED includes the
  confirmation time

#### Scenario: No active critical value prints no marker

- **WHEN** the print view is built for a report with no live event or a CANCELLED live event
- **THEN** `critical` remains null
