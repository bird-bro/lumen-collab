# Spec Delta — api

## ADDED Requirements

### Requirement: Internal User Directory Read

The system service SHALL expose ONE machine-facing user read behind the internal surface:
`GET /api/v1/system/internal/users/list?ids={id,id,…}` (the `InternalUserController`, the
internal org-rooms family precedent — X-Internal-Key guarded, NO JWT, outside the
permission family). It answers the slim `{id, name}` rows for the EXISTING, live uids
( missing/deleted ids are OMITTED — the unresolvable registrar degrades to a null name
downstream, never a failed page); payloads ride the unified envelope. The consumers
(us-station) resolve a page's DISTINCT `create_by` set in ONE call. The console user
endpoints stay JWT + permission gated and are NOT this contract.

#### Scenario: The internal list answers existing uids only

- **WHEN** the internal user list receives an id set covering live, missing, and
  logically-deleted uids with the correct internal key
- **THEN** it answers 200 carrying ONLY the live ids' `{id, name}` rows (the omitted ids
  degrade downstream), and a keyless call is refused 401 before the controller body
