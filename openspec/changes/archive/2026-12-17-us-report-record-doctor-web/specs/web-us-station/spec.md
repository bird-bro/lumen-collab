# Spec Delta: web-us-station

## ADDED Requirements

### Requirement: Report Sign Strip

The report paper's sign strip SHALL show 记录医生 / 诊断医生 / 诊断时间 as live report
lifecycle state, not static placeholders. While the report is editable (IN_DIAGNOSIS), 记录
医生 SHALL be a searchable Select backed by the report-domain record-doctor options; the
current operator is the visual default only when the instance has no explicit selection. A
successful picker change SHALL put the selected uid to the report-domain record-doctor endpoint
and use the refreshed instance identity; a failed update SHALL keep the previous selection. While
unsigned, 诊断医生 SHALL preview the current operator as the expected signer and 诊断时间 SHALL
show 未签署; neither value is persisted until submit.

After the report is signed, the strip SHALL render backend-resolved `recordByName`,
`signedByName`, and `signedAt`, and the 记录医生 Select SHALL be read-only. The page SHALL NOT
use the console user-management endpoint for picker options and SHALL NOT infer signed doctor
identity from the current session.

#### Scenario: The editable sign strip exposes the picker

- **WHEN** an editable report's sign strip renders and the instance has no explicit record
  doctor
- **THEN** 记录医生 shows the current operator as the default value in a searchable Select
  whose options come from the record-doctor options endpoint

#### Scenario: The unsigned strip previews the expected signer without a fake time

- **WHEN** an editable report's sign strip renders
- **THEN** 诊断医生 shows the current operator as the expected signer and 诊断时间 shows
  未签署; after submit, the strip replaces both with the backend-signed identity and moment

#### Scenario: Picking a record doctor persists immediately

- **WHEN** the operator picks another doctor
- **THEN** the page calls the record-doctor update endpoint with that uid and, on success,
  renders the backend-resolved refreshed record doctor name

#### Scenario: A failed picker update keeps the prior value

- **WHEN** the record-doctor update is refused
- **THEN** the picker keeps the prior instance selection and surfaces the backend refusal
  without optimistically adopting the failed value

#### Scenario: The signed strip shows persisted identities

- **WHEN** a COMPLETED or PRINTED report renders
- **THEN** the strip shows the instance's backend-resolved record doctor, signed doctor, and
  signed time, and 记录医生 is not editable
