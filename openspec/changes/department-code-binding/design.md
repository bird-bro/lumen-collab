# Design: department-code-binding

## Decisions

- D1: `org_dep.code` is the canonical integration key because it is immutable after creation;
  the database ID is a deployment-local surrogate.
- D2: The station descriptor keeps the legacy ID getter for compatibility, but adds
  `getDepartmentCode()`. Code wins when both are configured.
- D3: `lumen-core` resolves the code through one guarded system read each time it needs a
  department scope. No long-lived cache means a rebuilt department row is followed without a
  service restart.
- D4: The internal by-code read answers no data for zero or ambiguous enabled matches.
  Multi-campus code ambiguity is never silently resolved.
- D5: Resolution failure is fail-closed: room directories return empty and room validation
  refuses creation; the legacy ID fallback only applies when no code is configured.

## Wire Contract

`GET /api/v1/system/internal/org-deps/by-code/{code}` returns
`{id, orgId, code, name, status}` under the existing `X-Internal-Key` guard.
