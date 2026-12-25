# Execution Contract

> LoopForge workflow bridge. No implementation without an approved contract.
> guard.sh enforces this: proposing->applying transition checks contract existence + freshness.

## Intent Lock

- **Change name**: workstation-station-kernel-sev (Stage A backend of endo-workstation)
- **Problem to solve**: US workstation owns the registration station application logic that the
  ENDO station must repeat; copying would fork registration/slot/room/snapshot/patient-adapter
  rules. Move it once into `lumen-core`.
- **In scope**: move registration order/slot/room services, snapshot poller, registration DTOs,
  and patient/number Feign port adapters into `org.birdbro.lumen.core.station`; add
  `StationRegistrationDescriptor` (stationCode/departmentId/modality, fail-closed) and extension
  seam; thin `lumen-us` to shell/controllers/permissions/US-extension/config; reorganize tests by
  ownership; behavior-parity verification.
- **Out of scope**: report-domain sinking or table renames, `lumen-endo` module/schema/seeds,
  ENDO APIs, report-workbench extraction, 1033 changes, queue/call, two-level review, any US
  behavior change, any schema/migration/endpoint/permission change.

## Approved Behavior

- **Approved requirements summary**: see `specs/station-kernel/spec.md` (ADDED: shared kernel
  ownership, department descriptor, extension boundary, behavior parity) and
  `specs/us-station/spec.md` (MODIFIED: US host consumes kernel, no duplicate copy).
- **Key scenarios**: station logic has one owner; kernel boundary controller-free; descriptor
  binds the station; missing binding refuses instead of guessing (fail closed, no default
  department); US extension stays US-owned via seam; department without extensions omits the
  seam; existing US registration suite remains green.
- **Acceptance checks**: no US station service copy remains in `lumen-us`; no controller /
  application entry point / `us.station` import under `org.birdbro.lumen.core.station`; no
  `UsRegistrationExt`/`us_registration_ext` reference in core; full suite exits 0.

## Design Constraints

- **Architecture constraints**: D1 package ownership (`org.birdbro.lumen.core.station` holds
  services/DTOs/adapters; controllers stay host-owned); `lumen-core` stays non-executable,
  controller-free; host-owned extension persistence and view enrichment outside core (D3).
- **Interface constraints**: descriptor replaces US-named property for room scope/validation;
  descriptor modality does NOT override item-level modality tokens; preserve controller paths,
  permissions, request/response DTOs, error messages; existing public method semantics preserved —
  overload where a seam needs a new variant; no HTTP contract change.
- **Dependency constraints**: D4 — move Feign adapters with the kernel; `lumen-core` gains the
  existing `lumen-feign` dependency; department applications keep enabling the exact Feign clients
  (explicit clients array — registration surface, never classpath scan).
- **Data constraints**: no migration, no table change; `us_registration_ext` stays US-owned.

## Task Batches

### Batch 1 — Kernel seam preparation (tasks 1.1, 1.2)
- **Goal**: descriptor + extension-seam contracts in core; architecture test.
- **Input**: current `lumen-us` station domain shape.
- **Output**: `StationRegistrationDescriptor`, seam contracts, core architecture test.
- **Completion criteria**: null-department fail-closed unit test passes; architecture test first
  RED while logic still lives in `lumen-us`, GREEN after Batch 2.

### Batch 2 — Shared domain extraction (tasks 2.1–2.3)
- **Goal**: single owner of the registration application domain in core.
- **Input**: services/DTOs/Feign adapters/poller currently in `lumen-us`.
- **Output**: mechanical move + descriptor substitution; US extension stays put.
- **Completion criteria**: moved code compiles; seam tests pass; core import scan finds no
  `UsRegistrationExt` reference; US extension tests pass.

### Batch 3 — Host thinning and API parity (tasks 3.1, 3.2)
- **Goal**: US host is thin wiring over the kernel; no duplicate copy anywhere.
- **Input**: old US implementations.
- **Output**: thin US wiring preserving paths/permissions/DTOs/error messages; old copies removed.
- **Completion criteria**: US HTTP registration/room/slot/amendment/snapshot tests pass; source
  scan finds no registration-service copy outside `lumen-core`; reactor compiles.

### Batch 4 — Test ownership and regression (tasks 4.1, 4.2)
- **Goal**: transport-independent tests in core; US integration tests stay; full-suite record.
- **Completion criteria**: both modules run relevant suites; `./mvnw test` exit code + counts +
  log path recorded in `verify.md`.

## Test Obligations

- **Behaviors requiring failing-test-first**: core architecture test (1.2, RED before move);
  null-department fail-closed descriptor test (1.1); seam no-extension-completes test; moved
  adapter/poller tests keep fallback/retry semantics locked.
- **Required edge cases**: missing department id → room resolution empty + order creation
  refused, no default substitution; host with no extension implementation → flow completes with
  no extension row/enrichment.
- **Regression-sensitive areas**: US endpoint parity (paths, request/response shapes, error
  messages, status transitions, slot capacity, room validation, snapshot refresh); permit-all
  internal families (InternalPermitAllConfigTests pins); Feign fallback/retry semantics;
  mapper registration via `@MapperScan(org.birdbro.**.mapper)` after the move.

## Verification Budget

- **Required verification**: per-task affected tests (RED/GREEN); full backend suite at 4.2 with
  verify.md record. Backend build/test runs per house rule: user IDEA compiles; if agents run
  mvnw, explicit JDK 11 `JAVA_HOME`, output to file, report exit code + counts + log path only.
- **Optional checks**: none beyond contract — no hashes/checksums/compat wrappers.

## Execution Mode

- **Mode**: `Inline`
- **Selection rationale**: single delicate refactor needing whole-move context and backend-quirk
  memory (Feign array, test seams, mapper scan); mechanical subagent dispatch risks behavioral
  drift, which is the proposal's top risk.

## Verification Dimensions

| Dimension | Status | Findings |
|:--|:--|:--|
| Completeness | Pending | - |
| Correctness | Pending | - |
| Coherence | Pending | - |

**Overall**: Pending

## Review Gates

- **Mandatory review points**: after Batch 2 (moved-domain diff vs spec WHEN/THEN); after Batch 3
  (parity confirmation before test reorg).
- **Blocking categories**: any US-visible behavior change; core containing controllers/`us.station`
  imports; duplicate implementations left behind.

## Escalation Rules

- **When to rewind to proposing**: new scope appears; key design assumption wrong; interfaces
  change materially.
- **When NOT to continue**: contract intent lock no longer matches proposal scope.
