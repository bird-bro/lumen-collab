# Proposal: department-code-binding

## Why

Station bindings currently use database-generated department IDs. Renames are safe, but a
department row rebuilt during migration or hospital data setup gets a new ID and leaves the
station bound to stale data, while the `us`/`endo` codes are the stable integration identity.

## What Changes

- Add `lumen.<station>.department-code` as the canonical binding for US and ENDO stations.
- Resolve the configured code to the current enabled `org_dep.id` through a guarded system
  internal read; both room scope and create-time room validation use the resolved ID.
- Keep `department-id` / `station-dept-id` only as a compatibility fallback when no code is
  configured; code wins when both are present.
- Fail closed when the code is absent, disabled, deleted, or resolves ambiguously.

## Capabilities

### New Capabilities

- None.

### Modified Capabilities

- `station-kernel`: change the descriptor contract from an ID-only binding to a stable-code
  binding with ID compatibility fallback.
- `us-station`: change the US room directory binding from department ID to department code.
- `api`: add the guarded internal department-by-code read used by station hosts.

## Impact

- **Code**: `lumen-core` station descriptor/resolution, `lumen-feign` system department
  contract, `lumen-system` internal department read, and US/ENDO station properties/config.
- **API**: new internal endpoint `GET /api/v1/system/internal/org-deps/by-code/{code}`;
  existing console and room APIs are unchanged.
- **Data**: no schema or migration changes; `org_dep.code` remains the stable key.
- **Compatibility**: existing ID-only configs continue to work; code-only or ID-only is valid,
  and code wins if both are present.
