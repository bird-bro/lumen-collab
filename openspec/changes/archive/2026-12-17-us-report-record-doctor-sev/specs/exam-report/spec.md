# Spec Delta: exam-report

## ADDED Requirements

### Requirement: Record Doctor Selection and Identity

The report surface SHALL carry an explicit 记录医生 (record doctor) as report-instance
operator metadata, separate from the report content document. The selection rides the user uid
only; display names are resolved server-side.

`GET /api/v1/us/reports/record-doctor-options` SHALL return the enabled users eligible to be
selected as a report workbench record doctor. `PUT
/api/v1/us/reports/{orderId}/record-doctor` SHALL accept a selected uid and persist it only
when the report is IN_DIAGNOSIS and the caller owns the report lock; the update SHALL append a
dedicated operation-log row carrying the old and new identities. The instance view SHALL
expose `recordBy`, `recordByName`, and `signedByName`.

While a report is unsigned and no explicit selection exists, the picker SHALL treat the current
operator as the default. Submit SHALL stamp the explicit selection when present and SHALL fall
back to the submitting operator when absent, so every signed report carries a record doctor.
Abandon SHALL clear an explicit selection; reopening a signed report SHALL preserve it. Report
print data SHALL resolve `recordDoctor` and the record doctor's signature image; an absent
signature image degrades to the name text.

#### Scenario: The doctor picker reads workbench-eligible users

- **WHEN** a doctor opens the report workbench and requests record-doctor options
- **THEN** the endpoint returns enabled eligible users without requiring
  user-management-list permission

#### Scenario: The lock owner selects a record doctor

- **WHEN** the lock owner puts a selected record-doctor uid on an IN_DIAGNOSIS report
- **THEN** the instance stores that uid, returns backend-resolved `recordByName`, and the
  operation log gains a record-doctor change row

#### Scenario: A non-owner cannot change the record doctor

- **WHEN** a doctor who is not the lock owner puts a record-doctor uid
- **THEN** the update is refused with the lock-conflict shape and the report is unchanged

#### Scenario: A signed report cannot change its record doctor

- **WHEN** a record-doctor update is put on a COMPLETED or PRINTED report
- **THEN** the update is refused and the persisted record doctor is unchanged

#### Scenario: Submit keeps the explicit record doctor

- **WHEN** the lock owner submits a report whose `recordBy` was explicitly selected
- **THEN** the signed report keeps that selected record doctor and its backend-resolved name

#### Scenario: Submit falls back to the submitting operator

- **WHEN** the lock owner submits a report without an explicit record-doctor selection
- **THEN** the signed report records the submitting operator as the record doctor

#### Scenario: Abandon clears the record doctor

- **WHEN** the lock owner abandons an IN_DIAGNOSIS report with an explicit record doctor
- **THEN** `recordBy` returns to null and the report content, staging pool, and images survive

#### Scenario: Reopen preserves the record doctor

- **WHEN** a signed report is reopened for correction
- **THEN** the previously selected record doctor remains editable on the recalled report

#### Scenario: Print fills the record doctor slot

- **WHEN** print data is assembled for a report with a record doctor
- **THEN** the signing map carries `recordDoctor` as the backend-resolved name and
  `recordDoctorSig` as that user's signature path when present
