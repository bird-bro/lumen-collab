# Spec Delta — api (us-order-type-body-projection)

## ADDED Requirements

### Requirement: Internal Exam-Item Catalog Read

The system service SHALL expose ONE machine-facing exam-item catalog read behind the
internal surface: `GET /api/v1/setting/internal/exam-items/list?ids={id,id,…}` — the
internal user-directory read family precedent (X-Internal-Key guarded, NO JWT, outside
the permission family). It answers the slim `{id, modality, bodyName}` rows for the
EXISTING, live item ids (missing/logically-deleted ids are OMITTED — the unresolvable
item degrades to a null projection downstream, never a failed page); each row's
`bodyName` is display-resolved through the item's body-part binding by the setting side
(a dangling body binding degrades to a null `bodyName`); payloads ride the unified
envelope. The consumer (us-station) resolves a page's DISTINCT itemId set in ONE call.
The console exam-item endpoints stay JWT + permission gated and are NOT this contract.

#### Scenario: The internal list answers live items with resolved body names

- **WHEN** the internal exam-item list receives an id set covering live, missing, and
  logically-deleted item ids with the correct internal key
- **THEN** it answers 200 carrying ONLY the live ids' `{id, modality, bodyName}` rows
  (the omitted ids degrade downstream; a live item whose body binding dangles carries
  a null `bodyName`), and a keyless call is refused before the controller body runs

#### Scenario: The internal family stays machine-facing

- **WHEN** any caller hits the internal exam-items endpoints
- **THEN** the endpoints sit outside the JWT permission gates (the internal-surface
  precedent), behind the shared internal-key check, and the console exam-item family
  is untouched
