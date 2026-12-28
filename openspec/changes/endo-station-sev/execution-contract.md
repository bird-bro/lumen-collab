# Execution Contract

> Auto-generated compact bridge from planning artifacts.
> Do not duplicate full proposal/spec/design/tasks content here; cite source paths and line refs.
> Review AI-marked sections before applying. guard.sh checks contract existence + freshness.

## Source Map

- Proposal: `proposal.md`
- Specs: `specs/*/spec.md`
- Design: `design.md`
- Tasks: `tasks.md`

## Intent Lock

- **Change name**: endo-station-sev
- **Problem to solve**:
Stage B of the `endo-workstation` coordination: the endoscopy department needs its own
executable registration station. The shared kernel landed in stage A
(`workstation-station-kernel-sev`) already owns the department-neutral registration domain and
the shared web shell is extracted (`workstation-shell-shared-web`); what is missing is the ENDO
host that binds the kernel to the endoscopy department's own process, schema, API surface,
permission family, and menu seed.

A new `lumen-endo` host module (port 8084, schema `endo`) binds the shared kernel for the
endoscopy department: kernel-DDL ledger, `/api/v1/endo` station surface with `endo:order:*`,
fail-closed descriptor, cross-schema menu seed — no kernel/US source changes.
- **In scope**:
- In scope: the ENDO host module, schema + kernel-DDL ledger, menu seed, `/api/v1/endo` station
  surface, permission family, descriptor binding, deployment plumbing, and parity tests.
- **Out of scope**: report domain sinking / report-table renames (stage C), 1033 bridge changes,
  ENDO-specific content — body map/tags, pathology/infection, endoscope identity (stage D),
  drink call / queue, two-level review, anesthesia / bowel-prep / informed consent, a dedicated
  ENDO registration extension table, any US behavior change.

## Approved Behavior

<!-- AI: review and confirm these verification scenarios -->
- `specs/endo-station/spec.md`
5:### Requirement: ENDO Service Host
17:#### Scenario: Boots as an isolated department host
25:#### Scenario: Unbound department fails closed
32:### Requirement: Kernel DDL Ledger
41:#### Scenario: Fresh department schema carries kernel tables
46:### Requirement: Registration Surface
60:#### Scenario: Create a walk-in order
68:#### Scenario: Amend and cancel follow the kernel machine
76:#### Scenario: Page and status counts
83:#### Scenario: Permission denial
89:### Requirement: Slot Config Administration and Slot Options
96:#### Scenario: Slot options report unconfigured
102:### Requirement: Station Room Directory
108:#### Scenario: Room directory scoped to the ENDO department
114:### Requirement: Patient Registry Adapter and Snapshot Wiring
121:#### Scenario: Patient resolve mirrors the US lookup
127:### Requirement: Menu and Perms Seed
144:#### Scenario: Seed applies to a fresh database and re-runs as a no-op
151:### Requirement: Behavior Parity with US Station
160:#### Scenario: Mirrored parity suite passes


## Design Constraints

- **Architecture/Decisions**:
- **D1 — Module/package shape**: aggregator child `lumen-endo`; package root
  `org.birdbro.lumen.endo` with `EndoApplication` at the root (single-domain service keeps the
  OPS shape per `.claude/rules/naming.md`); station surface under
  `org.birdbro.lumen.endo.station.{controller,config}` keeping the `us.station`-aligned
  sub-package so a future `endo.report` domain slots in beside it. Depends on `lumen-core`
  (+ its `lumen-feign` pull), never copies kernel code.
- **D2 — Ledger numbering**: V1–V5 = byte-identical copies of the canonical kernel DDL
  (`db/kernel/V1..V5`); V6 = the endo menu seed. The endo ledger has no history, so no
  renumbering hazards (the Flyway target-collision trap only bites ledgers with in-flight
  versions).
- **D3 — Descriptor**: `EndoStationProperties` (`@ConfigurationProperties("lumen.endo")`):
  `departmentId` (+ stationCode `endo`, modality `ENDO` constants), exposed as the
  `StationRegistrationDescriptor` bean (full text: design.md D3).
- **Technical constraints**:
- Keep `lumen-core` untouched and controller-free; the host only binds and exposes.
- Cross-schema writes are limited to the menu seed (the ruled menu-bootstrap exception);
  application queries stay schema-local.
- Provider-side internal permit families are unchanged — ENDO is a consumer carrying the
  internal API key, not a new provider surface.
- Versions come 1:1 from `lumen-bom`; no dependency bumps.

## Task Batches

<!-- AI: review task batching; adjust goals/inputs/outputs per batch -->
5:- [ ] 1.1 Aggregator `pom.xml`: add the `lumen-endo` module entry; create `lumen-endo/pom.xml` mirroring `lumen-us/pom.xml`'s dependency set (lumen-core, framework/common starters, sentinel, feign, mybatis-plus, flyway, test kit) with versions from `lumen-bom` only
6:- [ ] 1.2 `EndoApplication` at `org.birdbro.lumen.endo` (scan `org.birdbro`, `@MapperScan org.birdbro.**.mapper`, enable the Feign clients config class); `application.yml`: port 8084, `spring.application.name=lumen-endo`, flyway schemas/default-schema `endo`, `lumen.api.{patient,system}` + `lumen.internal-api-key` + sentinel mirrors of lumen-us
7:- [ ] 1.3 Boot smoke: the context loads with zero controllers (test class asserting the shell wires and kernel station beans register)
11:- [ ] 2.1 Copy `lumen-core/src/main/resources/db/kernel/V1..V5` verbatim into `lumen-endo/src/main/resources/db/migration/` as V1–V5 (byte-identical; verify with a diff)
12:- [ ] 2.2 Ledger test: fresh-`endo` migration applies V1–V5 exactly and the table set matches the kernel DDL (no ENDO extension table)
16:- [ ] 3.1 `EndoStationProperties` (`lumen.endo.department-id`) exposed as the `StationRegistrationDescriptor` bean (stationCode `endo`, modality `ENDO`); fail-closed test: null department id → room directory empty + create refused (mirrors the kernel posture)
17:- [ ] 3.2 Feign activation config with the EXPLICIT clients array (kernel patient/number adapters + system-family clients incl. `SystemRoomApi`) + Sentinel fail-fast fallbacks mirroring lumen-us; test asserting the array is the registration surface (no scan)
21:- [ ] 4.1 `RegistrationController` (`/api/v1/endo`): POST `/patients/resolve`, POST `/orders`, GET `/orders`, GET `/orders/status-counts`, GET `/orders/slot-options`, POST `/orders/{id}/cancel`, PUT `/orders/{id}` — thin delegates to kernel services, `endo:order:*` method checks, ext-less bodies; HTTP parity tests mirroring the lumen-us station controller tests (create walk-in / pre-registered, amend, cancel, page filters, status counts, resolve envelope, slot options incl. `configured:false`)
22:- [ ] 4.2 `SlotConfigController` + `StationRoomController` (`/api/v1/endo`): slot-configs CRUD and GET `/rooms` (department-scoped via the kernel); parity tests incl. permission denial cases for every endpoint
26:- [ ] 5.1 `V6__endo_menu_seed.sql`: two C pages (登记 `endo/registration/index`, 诊断列表 `endo/worklist/index`, both `endo:order:list`) under the existing `内镜工作站` W node + F buttons `endo:order:{create,update,cancel}` under 登记, grant carry-over, admin auto-grant, setval tails, content-only anchors, explicit `system.` qualification (the V3/V58 discipline)
27:- [ ] 5.2 Seed tests: fresh apply inserts each node once; re-run is a row-count no-op; role-1 chain grant complete; anchors break loudly (no NULL W node silent success)
31:- [ ] 6.1 nginx `/api/v1/endo/**` → 8084 segment; docker compose `lumen-endo` service (env-var pattern as lumen-us)
32:- [ ] 6.2 `openspec/coordination/init-project-skeleton.md` port row (`lumen-endo | 8084`); pg-init GRANT doc gains the endo menu-seed twin block
36:- [ ] 7.1 House-rule scan: no `us:order` literal / `lumen.us` namespace / controller inside `lumen-core` (grep + archaic check)
37:- [ ] 7.2 `export JAVA_HOME=$(/usr/libexec/java_home -v 11) && cd lumen-sev && ./mvnw test -q` exits 0 across the reactor
38:- [ ] 7.3 `openspec validate endo-station-sev` passes; specs WHEN/THEN all covered by the tests above

## Test Obligations

- **Behaviors requiring failing-test-first**: permission denial on every endpoint (4.1/4.2);
  fail-closed descriptor (3.1); seed re-run no-op + anchor-breaks-loudly (5.2); Feign explicit
  array (3.2); fresh-ledger table set (2.2).
- **Required edge cases**: unbound department id (empty rooms + refused create); slot options
  `configured:false`; degraded system-room call answers empty; resolve NONE/CANDIDATES envelope.
- **Regression-sensitive areas**: byte-identity of kernel DDL copies (2.1 diff check); the
  mirrored lumen-us station parity suite is the drift authority.
- **Note**: transport-independent kernel behavior tests live in lumen-core and are NOT
  duplicated in lumen-endo (design D8).

## Execution Mode

- **Mode**: `Batch Inline`
- **Selection rationale**: 16 tasks across 7 groups, single Maven module + config files, no
  cross-module coordination, no risk indicators beyond the guarded seed discipline — batch
  inline execution by one dispatched worker fits.

## Verification Dimensions

| Dimension | Status | Findings |
|:--|:--|:--|
| Completeness | Pending | - |
| Correctness | Pending | - |
| Coherence | Pending | - |

**Overall**: Pending

## Review Gates

- **Mandatory review points**: menu seed idempotency + grant shape (5.2); mirrored parity suite
  green (7.2); house-rule scan clean (7.1); PM independent diff review + test re-run.
- **Blocking categories**: kernel/lumen-us source edits (out of scope); `us:` literals inside
  lumen-endo; seed statements without content-only anchors.

## Escalation Rules

- **When to rewind to proposing**: new scope appears; key design assumption wrong; interfaces change materially
- **When NOT to continue**: contract intent lock no longer matches proposal scope
