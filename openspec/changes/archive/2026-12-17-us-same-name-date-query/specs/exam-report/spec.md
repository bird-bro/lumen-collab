# Spec Delta: exam-report

## MODIFIED Requirements

### Requirement: Cross-Order History Read

The report surface SHALL provide the history-compare read (user ruling #7: v1 就要):
`GET /api/v1/us/reports/history?patUid=&name=` returns, for the diagnosis page's side rail,
the patient's historical 已诊断 (COMPLETED) reports (历史检查) and same-name OTHER patients'
COMPLETED reports (同名检查), each entry carrying the list-level fields the compare drawer
needs (patient identity, exam item, report doctor, diagnose moment, 检查时间, accession no)
plus a detail read for the picked reports' content/images. Reads are lock-free.

The endpoint SHALL accept two optional query parameters `bookingStart` and `bookingEnd`
(`yyyy-MM-dd`, day granularity): when both are present, results are restricted to reports
whose order's `booking_time` (检查时间锚) falls within the inclusive window
`[bookingStart 00:00:00, bookingEnd 23:59:59]`; absent parameters leave the result unbounded
by booking time (current behavior). The window applies to whichever mode the request takes
(own-mode and same-name alike); the 历史检查 drawer does not send it. Every returned entry
carries `bookingTime` — the report's order 检查时间 (additive response field).

#### Scenario: History lists this patient's completed reports

- **WHEN** history is queried with the current patient's patUid
- **THEN** every COMPLETED report of that patient returns (any modality order the patient
  owns), newest first, with the compare-drawer list fields

#### Scenario: Same-name query returns other patients sharing the name

- **WHEN** history is queried with a patient name
- **THEN** COMPLETED reports of OTHER patients with the same name return (the current
  patient's own reports excluded), newest first

#### Scenario: Booking window bounds the result inclusively

- **WHEN** same-name history is queried with `bookingStart=2026-12-01&bookingEnd=2026-12-07`
- **THEN** only COMPLETED same-name reports whose order booking_time falls within
  2026-12-01 00:00:00 through 2026-12-07 23:59:59 return (reports booked on 12-01 or
  12-07 itself included, 11-30 and 12-08 excluded), newest first

#### Scenario: Absent booking params keep current behavior

- **WHEN** history is queried without bookingStart/bookingEnd
- **THEN** results are unbounded by booking time, identical to the pre-parameter behavior
  (regression guard)

#### Scenario: Rows carry the booking time

- **WHEN** history rows return in either mode
- **THEN** each entry carries bookingTime (the order's 检查时间) alongside the existing
  list-level fields
