# Spec Delta

## ADDED Requirements

### Requirement: Internal Department Read By Code

`lumen-system` SHALL expose ONE machine-facing department read behind the internal surface:
`GET /api/v1/system/internal/org-deps/by-code/{code}` (the internal org-rooms family
precedent — X-Internal-Key guarded, NO JWT, outside the permission family). It SHALL answer
the slim `{id, orgId, code, name, status}` row for exactly one ENABLED, live department with
that immutable code. The console department endpoints stay JWT + permission gated and are
NOT this contract.

#### Scenario: Stable code resolves to the current department

- **WHEN** a service consumer requests a code matching exactly one enabled live department
- **THEN** the envelope carries that department's `{id, orgId, code, name, status}` row

### Requirement: Ambiguous Department Code Fails Closed

The internal department-by-code read SHALL answer no data when the code has no enabled live
match or matches departments on multiple campuses. A station consumer SHALL NOT substitute an
implicit department or campus.

#### Scenario: Ambiguous or missing code is unresolved

- **WHEN** the code has no enabled live match or matches departments on multiple campuses
- **THEN** the envelope carries no data
- **AND** the station room scope refuses to guess
