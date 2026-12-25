# Proposal: workstation-station-kernel-sev

## Why

The US workstation currently owns the registration station application logic that the planned
ENDO station must repeat. Copying that logic would fork registration, slot, room, snapshot, and
patient-adapter rules. Stage A of the endo-workstation project moves it into the shared exam
kernel while preserving every US contract.

## What Changes

- Move the US station registration application domain into `lumen-core` under
  `org.birdbro.lumen.core.station`: registration order service, slot configuration service,
  station room service, patient snapshot poller, registration DTOs, and the patient/number Feign
  adapters that implement the kernel ports.
- Introduce a department descriptor supplied by each executable host, including its station code,
  department id, and declared modality token. Missing department binding continues to fail closed.
- Introduce the host-owned extension seam needed by the existing US pregnancy/HIS extension table.
  `lumen-core` does not learn US, pregnancy, or ENDO-specific fields.
- Reduce `lumen-us` to its service shell, HTTP controllers, permission surface, US extension
  entity/hook/view enrichment, configuration, and adapters that remain host responsibilities.
- Move transport-independent station tests to `lumen-core`; keep US HTTP/permission/menu-seed
  tests in `lumen-us`.

This is a behavior-preserving refactor. It adds no endpoint, schema, migration, permission, or
external contract.

## Capabilities

### New Capabilities

- `station-kernel`: the department-neutral registration-station kernel owned by `lumen-core` and
  reused by department executables.

### Modified Capabilities

- `us-station`: the US host consumes the shared station kernel instead of owning a duplicate copy
  of the registration domain; all US-facing behavior remains unchanged.

## Impact

- **Code**: `lumen-sev/lumen-core/src/main/java/org/birdbro/lumen/core/station/**`; corresponding
  thinning of `lumen-sev/lumen-us/src/main/java/org/birdbro/lumen/us/station/**`; the descriptor
  and extension seams; `lumen-core` may gain the existing `lumen-feign` dependency for the moved
  Feign adapters.
- **API**: none. All `/api/v1/us/**` paths, request/response shapes, error messages, permissions,
  status transitions, and slot/room rules stay the same.
- **Data**: none. No migration or table change. `us_registration_ext` remains US-owned.
- **Tests**: transport-independent registration/slot/room/poller tests move to `lumen-core`; US
  integration tests remain in `lumen-us` and verify real endpoint parity.

## Affected Stacks

- single-stack: lumen-sev

## Depends-On

- `endo-workstation` coordination
- coordinates with `workstation-shell-shared-web`; no implementation dependency on the frontend

## Scope

- In scope: the registration-domain move, descriptor/extension seams, package/test reorganization,
  and behavior-parity verification.
- Out of scope: report-domain sinking or table renames, `lumen-endo`, ENDO APIs/seeds, the
  report-workbench extraction, 1033 changes, queue/call, two-level review, and any US behavior
  change.

## Success Criteria

- The shared registration domain exists once, in `lumen-core`; no US station service copy remains
  in `lumen-us`.
- `lumen-core` has no controller or executable entry point and no direct `us.station` import.
- The full US registration surface passes its existing behavior scenarios with the shared kernel.
- `cd lumen-sev && ./mvnw test -q` exits 0.

## Constraints

- Keep `lumen-core` non-executable and controller-free.
- Preserve public method semantics; use overloading where an extension seam requires a new variant.
- The department descriptor must fail closed when its department binding is absent.
- Host-specific extension schema and wording stay in the host; the kernel receives only
  department-neutral DTOs or an explicitly defined extension seam.

## Risks

- Subtle behavior drift during the move → preserve the existing tests, move tests deliberately,
  and run the complete backend suite.
- Over-coupling `lumen-core` to transport details → move only the existing Feign port adapters,
  not HTTP controllers; keep Feign activation in department executables.
- Accidental duplicate implementations during the move → add architecture checks and remove the
  old service implementations; no copy-and-keep.
