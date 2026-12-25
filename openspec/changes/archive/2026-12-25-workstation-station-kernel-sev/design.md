# Design

## Context

The current US station domain already separates kernel entities/services from US host wiring, but
the application layer still lives under `lumen-us`. The US extension is threaded through a
thread-local holder and a US hook, and the Feign adapters live beside it. The proposal requires a
single reusable application domain without changing the US wire behavior.

## Goals / Non-Goals

**Goals:**
- Establish `org.birdbro.lumen.core.station` as the reusable registration application layer.
- Give hosts a typed deployment descriptor instead of US-named properties.
- Keep US-only extension persistence and view enrichment outside `lumen-core`.
- Reorganize tests by ownership without losing behavior coverage.

**Non-Goals:**
- No report-domain move, table rename, or schema migration.
- No new HTTP contract or endpoint.
- No ENDO module or permission seed.
- No redesign of the US pregnancy extension model.

## Decisions

- **D1 — Package ownership**: the application services, DTOs, Feign port adapters, room/slot
  logic, and snapshot poller move to `org.birdbro.lumen.core.station`. Controllers stay in the
  executable department module. This preserves the existing shared-library rule while making the
  station logic reusable.
  - Alternative rejected: keep services in each department and share only entities. That would
    still duplicate registration orchestration.

- **D2 — Descriptor**: `lumen-core` consumes a host-supplied `StationRegistrationDescriptor`
  with `stationCode`, `departmentId`, and `modality`. `departmentId` replaces the current
  US-named property in room scope/validation. `modality` identifies the station but does not
  override item-level modality tokens already used for accession rule selection. A null department
  continues to fail closed.
  - Alternative rejected: use Spring property keys such as `lumen.us.*` in core. That would leak
    department identity into the shared library.

- **D3 — Extension seam**: the generic core DTOs expose department-neutral payloads or extension
  hooks, while the US request/view subclasses continue to serialize the existing `ext` shape. The
  US extension mapper/entity/hook and view enrichment remain in `lumen-us`. A host may omit the
  extension implementation.
  - Alternative rejected: put `UsRegistrationExt` fields on a generic DTO. That would make the
    kernel department-specific.

- **D4 — Transport**: move the patient/number Feign adapters with the kernel and add the existing
  `lumen-feign` dependency to `lumen-core`. Department applications continue to enable the exact
  Feign clients they use. Controllers and permission annotations remain host-owned.
  - Alternative rejected: recreate adapter wrappers in every department. The adapter behavior and
    fallback semantics would diverge.

- **D5 — Test ownership**: transport-independent service/domain tests move to `lumen-core`.
  HTTP integration, permission, menu-seed, and extension-through-API tests remain in `lumen-us`.
  The existing suite is the parity authority.

## Risks / Trade-offs

- Moving many files can hide a behavioral edit → perform the move mechanically, keep commits
  reviewable, and run the full backend suite.
- A compile dependency from core to `lumen-feign` slightly broadens the shared-library surface →
  it carries only existing client contracts and does not start HTTP listeners or Feign clients
  itself.
- Generic extension hooks can become over-abstracted → start from the exact US seam and defer new
  extension capabilities until a second department requires them.

## Migration Plan

1. Add the descriptor/extension seams and core architecture tests.
2. Move application logic and DTOs; leave US wrappers compiling without the old implementations.
3. Move transport-independent tests; retain US endpoint tests.
4. Run the complete backend suite.
5. Deploy backend as one artifact set (`lumen-core` plus `lumen-us`); no data migration.
6. Roll back by reverting the stage-A backend commits and redeploying the previous binaries.
