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
endoscopy department: kernel-DDL ledger V1-V6 (incl. the neutral `exam_order_operation_log`),
`/api/v1/endo` station surface with `endo:order:*`, fail-closed descriptor, cross-schema menu
seed - plus the scoped D9 operation-log rename seam and the D10 us icon repair.
- **In scope**:
- In scope: the ENDO host module, schema + kernel-DDL ledger, menu seed, `/api/v1/endo` station
  surface, permission family, descriptor binding, deployment plumbing, and parity tests.
- Out of scope: report domain sinking / report-table renames (stage C), 1033 bridge changes,
  ENDO-specific content — body map/tags, pathology/infection, endoscope identity (stage D),
  drink call / queue, two-level review, anesthesia / bowel-prep / informed consent, a dedicated
  ENDO registration extension table, any US behavior change (the operation-log neutral-name
  seam listed in What Changes is the single ruled exception).
- **Out of scope**:
(covered by the in-scope block above - the ruled exceptions are the D9 rename seam and the D10 us V79 icon repair)

## Approved Behavior

<!-- AI: review and confirm these verification scenarios -->
- `specs/endo-station/spec.md`
5:### Requirement: ENDO Service Host
17:#### Scenario: Boots as an isolated department host
25:#### Scenario: Unbound department fails closed
32:### Requirement: Kernel DDL Ledger
43:#### Scenario: Fresh department schema carries kernel tables
48:### Requirement: Registration Surface
62:#### Scenario: Create a walk-in order
70:#### Scenario: Amend and cancel follow the kernel machine
78:#### Scenario: Page and status counts
85:#### Scenario: Permission denial
91:### Requirement: Slot Config Administration and Slot Options
98:#### Scenario: Slot options report unconfigured
104:### Requirement: Station Room Directory
110:#### Scenario: Room directory scoped to the ENDO department
116:### Requirement: Patient Registry Adapter and Snapshot Wiring
123:#### Scenario: Patient resolve mirrors the US lookup
129:### Requirement: Menu and Perms Seed
146:#### Scenario: Seed applies to a fresh database and re-runs as a no-op
153:### Requirement: Behavior Parity with US Station
162:#### Scenario: Mirrored parity suite passes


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
11:- [ ] 2.1 Copy `lumen-core/src/main/resources/db/kernel/V1..V6` verbatim into `lumen-endo/src/main/resources/db/migration/` as V1–V6 (byte-identical; verify with a diff)
12:- [ ] 2.2 Ledger test: fresh-`endo` migration applies V1–V6 exactly and the table set matches the kernel DDL incl. `exam_order_operation_log` (no ENDO extension table)
13:- [ ] 2.3 Kernel rename: `OrderOperationLog` entity `@TableName` → `exam_order_operation_log` (+ stale comment refs in the entity/mapper/type-handler javadoc); author canonical kernel `V6__exam_order_operation_log.sql` distilled to the CURRENT us-schema table shape (post-V73: `changes` jsonb + snapshot columns — derive from the us table definition) and pin it with a schema test
14:- [ ] 2.4 lumen-us `V78__operation_log_neutral_rename.sql`: `ALTER TABLE us_order_operation_log RENAME TO exam_order_operation_log` (rows preserved) + same-batch fixes to the us tests referencing the old name
15:- [ ] 2.5 lumen-us `V79__us_register_menu_icon_fresh_install.sql` (design D10): the 登记 icon UPDATE keyed by `component = 'us/registration/index'` (the V60 worklist twin shape — content identity, NULL-safe icon guard, guarded no-op re-run); system V58 stays untouched
19:- [ ] 3.1 `EndoStationProperties` (`lumen.endo.department-id`) exposed as the `StationRegistrationDescriptor` bean (stationCode `endo`, modality `ENDO`); fail-closed test: null department id → room directory empty + create refused (mirrors the kernel posture)
20:- [ ] 3.2 Feign activation config with the EXPLICIT clients array (kernel patient/number adapters + system-family clients incl. `SystemRoomApi`) + Sentinel fail-fast fallbacks mirroring lumen-us; test asserting the array is the registration surface (no scan)
24:- [ ] 4.1 `RegistrationController` (`/api/v1/endo`): POST `/patients/resolve`, POST `/orders`, GET `/orders`, GET `/orders/status-counts`, GET `/orders/slot-options`, POST `/orders/{id}/cancel`, PUT `/orders/{id}` — thin delegates to kernel services, `endo:order:*` method checks, ext-less bodies; HTTP parity tests mirroring the lumen-us station controller tests (create walk-in / pre-registered, amend, cancel, page filters, status counts, resolve envelope, slot options incl. `configured:false`)
25:- [ ] 4.2 `SlotConfigController` + `StationRoomController` (`/api/v1/endo`): slot-configs CRUD and GET `/rooms` (department-scoped via the kernel); parity tests incl. permission denial cases for every endpoint
29:- [ ] 5.1 `V7__endo_menu_seed.sql`: two C pages (登记 `endo/registration/index`, 诊断列表 `endo/worklist/index`, both `endo:order:list`) under the existing `内镜工作站` W node + F buttons `endo:order:{create,update,cancel}` under 登记, grant carry-over, admin auto-grant, setval tails, content-only anchors, explicit `system.` qualification (the V3/V58 discipline)
30:- [ ] 5.2 Seed tests: fresh apply inserts each node once; re-run is a row-count no-op; role-1 chain grant complete; anchors break loudly (no NULL W node silent success)
34:- [ ] 6.1 nginx `/api/v1/endo/**` → 8084 segment; docker compose `lumen-endo` service (env-var pattern as lumen-us)
35:- [ ] 6.2 `openspec/coordination/init-project-skeleton.md` port row (`lumen-endo | 8084`); pg-init GRANT doc gains the endo menu-seed twin block
39:- [ ] 7.1 House-rule scan: no `us:order` literal / `lumen.us` namespace / controller inside `lumen-core` (grep + archaic check)
40:- [ ] 7.2 `export JAVA_HOME=$(/usr/libexec/java_home -v 11) && cd lumen-sev && ./mvnw test -q` exits 0 across the reactor
41:- [ ] 7.3 `openspec validate endo-station-sev` passes; specs WHEN/THEN all covered by the tests above

## Test Obligations

- **Behaviors requiring failing-test-first**: permission denial on every endpoint (4.1/4.2);
  fail-closed descriptor (3.1); seed re-run no-op + anchor-breaks-loudly (5.2); Feign explicit
  array (3.2); fresh-ledger table set incl. `exam_order_operation_log` (2.2); canonical V6
  shape pinned by schema test (2.3); the D10 icon repair on a fresh install (2.5).
- **Required edge cases**: unbound department id (empty rooms + refused create); slot options
  `configured:false`; degraded system-room call answers empty; resolve NONE/CANDIDATES
  envelope; the us V78 rename preserves rows and verb-logging behavior.
- **Regression-sensitive areas**: byte-identity of kernel DDL copies (2.1 diff check); the
  mirrored lumen-us station parity suite is the drift authority; lumen-us tests referencing
  the old table name fix same batch (2.4).
- **Note**: transport-independent kernel behavior tests live in lumen-core and are NOT
  duplicated in lumen-endo (design D8).
- **Behaviors requiring failing-test-first**: 
- **Required edge cases**: 
- **Regression-sensitive areas**: 

## Execution Mode

- **Selection rationale**: 19 tasks across 7 groups, single Maven module + the scoped D9/D10
  seams, no cross-module coordination - batch inline execution by one dispatched worker fits.
- **Mode**: `Batch Inline`

## Verification Dimensions

| Dimension | Status | Findings |
|:--|:--|:--|
| Completeness | Pending | - |
| Correctness | Pending | - |
| Coherence | Pending | - |

**Overall**: Pending

## Review Gates

- **Mandatory review points**: menu seed idempotency + grant shape (5.2); mirrored parity suite
  green (7.2); house-rule scan clean (7.1); D9 rename preserves us rows + verb behavior
  (2.3/2.4); D10 icon repair on a fresh install (2.5); PM independent diff review + test re-run.
- **Blocking categories**: edits outside the scoped files (lumen-endo, aggregator pom, docker,
  pg-init doc, port-table row, the D9/D10 seam files); `us:` literals inside lumen-endo; seed
  statements without content-only anchors.

## Escalation Rules

- **When to rewind to proposing**: new scope appears; key design assumption wrong; interfaces change materially
- **When NOT to continue**: contract intent lock no longer matches proposal scope
