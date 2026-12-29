# endo-station Specification

<!-- synced from: endo-station-sev 2026-12-29 -->

## Purpose
The ENDO department's registration station surface: the `lumen-endo` executable host module
(port 8084, schema `endo`) that binds the shared station kernel to the endoscopy department —
the `/api/v1/endo` registration, slot-config, and room endpoints behind the `endo:order:*`
permission family, the fail-closed department descriptor binding, the kernel-DDL Flyway
ledger (including the department-neutral `exam_order_operation_log`), and the cross-schema
menu/perms seed under the `内镜工作站` node. Behavior parity with the US station is the
substitution contract.

## Requirements

### Requirement: ENDO Service Host

The system SHALL provide the `lumen-endo` executable module as a single-domain department
service: artifact `lumen-endo`, package root `org.birdbro.lumen.endo` with `EndoApplication` at
the root, `spring.application.name=lumen-endo`, listening on port **8084**, owning the
PostgreSQL schema `endo` with its own Flyway ledger (`spring.flyway.schemas`/`default-schema`
pinned to `endo`). The host SHALL supply the shared kernel a
`StationRegistrationDescriptor` with stationCode `endo` and modality `ENDO`, the department id
read from configuration (`lumen.endo.department-id`). The binding SHALL fail closed: a missing
department id leaves the room directory empty (with a loud log) and refuses order creation; no
default department is ever substituted.

#### Scenario: Boots as an isolated department host

- **WHEN** the `lumen-endo` deployment starts with its configured port, schema, and department
  binding
- **THEN** the application context loads with the kernel station services wired to the ENDO
  descriptor, the `endo` Flyway ledger is the only ledger it migrates, and the HTTP surface is
  reachable under `/api/v1/endo/**`

#### Scenario: Unbound department fails closed

- **WHEN** `lumen.endo.department-id` is absent at startup and a client calls the room
  directory or attempts order creation
- **THEN** the room directory answers an empty list and order creation is refused, and no
  default department id is used anywhere in the station flows

### Requirement: Kernel DDL Ledger

The `endo` Flyway ledger SHALL start from the six kernel canonical DDL migrations
(`lumen-core/src/main/resources/db/kernel/V1..V6` — V6 creates the department-neutral
`exam_order_operation_log`, the kernel order-aggregate operation log) copied verbatim into
`lumen-endo/src/main/resources/db/migration/` as V1–V6, so the department schema carries the
kernel's `exam_order` / `exam_execution` / `exam_report` / `exam_apply_cache` /
`exam_order_operation_log` tables exactly as the US schema does after its neutral-name rename.
No ENDO-specific registration table SHALL be created (user ruling 2026-12-24: no ENDO
registration extension table).

#### Scenario: Fresh department schema carries kernel tables

- **WHEN** Flyway migrates an empty `endo` schema
- **THEN** V1–V6 apply the kernel DDL unchanged and the ledger contains no ENDO extension table

### Requirement: Registration Surface

The module SHALL expose the registration lifecycle under `/api/v1/endo` with the US station
contract substituted 1:1 — POST `/patients/resolve`, POST `/orders`, GET `/orders`,
GET `/orders/status-counts`, GET `/orders/slot-options`, POST `/orders/{id}/cancel`,
PUT `/orders/{id}` — delegating to the `lumen-core` station-kernel services and gating every
action behind the `endo:order:*` permission family (`endo:order:create` for create,
`endo:order:update` for amend, `endo:order:cancel` for cancel, `endo:order:list` for reads).
Order semantics (one-transaction WALK_IN/PRE_REGISTERED entry into `REGISTERED`, fixed
`booking_time` anchor, server-owned `registration_type`, room-mandatory creation, snapshot
`cardNo` storage, kernel A0400 refusals verbatim, page view columns) SHALL be identical to the
`us-station` Registration Surface with the path/permission substitution — the `us-station`
scenarios are the parity matrix.

#### Scenario: Create a walk-in order

- **WHEN** a client with `endo:order:create` POSTs `/api/v1/endo/orders` with a resolved
  patient identity, exam item references, and no `bookingTime`
- **THEN** one `REGISTERED` order is created in the `endo` schema with `registration_type`
  `WALK_IN`, the create instant stamped as the `booking_time` anchor, an `accession_no` issued
  through the kernel `NumberIssuerPort`, and the response carries the order view columns

#### Scenario: Amend and cancel follow the kernel machine

- **WHEN** a client with `endo:order:update` PUTs `/api/v1/endo/orders/{id}` (exam items /
  room / booking time), then a client with `endo:order:cancel` POSTs
  `/api/v1/endo/orders/{id}/cancel` with a reason
- **THEN** the amendment applies the kernel rules and the order leaves the live set as
  `CANCELLED` with the reason recorded, both under their `endo:order:*` checks

#### Scenario: Page and status counts

- **WHEN** a client with `endo:order:list` GETs `/api/v1/endo/orders` with the shared filter
  catalog or `/api/v1/endo/orders/status-counts`
- **THEN** the paged view and the per-status counts reflect only the `endo` schema's orders,
  with the same filter semantics and view columns as the US station

#### Scenario: Permission denial

- **WHEN** a caller without the required `endo:order:*` permission invokes any station action
- **THEN** the request is denied with the shared permission-denial error contract and no state
  changes

### Requirement: Slot Config Administration and Slot Options

The module SHALL expose slot-config administration (GET/POST `/api/v1/endo/slot-configs`,
PUT/DELETE `/api/v1/endo/slot-configs/{id}`) and the booking slot options read
(GET `/api/v1/endo/orders/slot-options`) with the `us-station` slot semantics substituted
1:1 (modality-scoped validation, the `configured:false` answer when no config exists).

#### Scenario: Slot options report unconfigured

- **WHEN** no slot config exists for the requested date and modality and a client calls the
  slot-options endpoint
- **THEN** the response reports `configured: false` with an empty slot list

### Requirement: Station Room Directory

The module SHALL expose GET `/api/v1/endo/rooms` returning the enabled rooms of the bound
department through the kernel `StationRoomService` (the `SystemRoomApi` internal adapter with
the Sentinel empty-list degradation), scoped entirely by the descriptor's department id.

#### Scenario: Room directory scoped to the ENDO department

- **WHEN** a client with `endo:order:list` calls `/api/v1/endo/rooms`
- **THEN** only rooms belonging to the bound ENDO department are returned, and a degraded
  system-service call answers an empty list rather than an error

### Requirement: Patient Registry Adapter and Snapshot Wiring

The host SHALL activate the kernel patient/number Feign port adapters through the EXPLICIT
`@FeignClients` clients array (never classpath scanning): patient resolve backs
POST `/api/v1/endo/patients/resolve` with the shared lookup semantics
(MATCHED/CANDIDATES/NONE), and the patient snapshot poller SHALL be wired for ENDO orders.

#### Scenario: Patient resolve mirrors the US lookup

- **WHEN** a client with `endo:order:create` POSTs `/api/v1/endo/patients/resolve` with a
  registry query
- **THEN** the response carries the same MATCHED/CANDIDATES/NONE envelope as the US station

### Requirement: Menu and Perms Seed

The `endo` ledger SHALL carry `V7__endo_menu_seed.sql`: a cross-schema menu bootstrap (the
`V3__us_menu_seed`/`V58__us_worklist_menu_seed` discipline — ids are data, perms/titles/
components are the contract, content-only anchors, explicit `system.` qualification, every
statement re-runs as a row-count no-op) that seeds under the EXISTING `内镜工作站` W node
(system V22, anchored by `up_id=0` + type W + title, never by id):

1. the 登记 C page (path `registration`, component `endo/registration/index`, perms
   `endo:order:list`) and the 诊断列表 C page (path `worklist`, component `endo/worklist/index`,
   perms `endo:order:list`);
2. the F buttons 新建/登记(编辑)/取消 (`endo:order:create`/`endo:order:update`/`endo:order:cancel`)
   under the 登记 page;
3. grant carry-over (any role holding a seeded node receives the W ancestor) and the admin
   auto-grant (role 1) for the whole chain;
4. the setval tails on `system.menu_info` + `system.role_menu`.

#### Scenario: Seed applies to a fresh database and re-runs as a no-op

- **WHEN** the `endo` ledger migrates a database that already holds the system V22 W node, and
  then the same migration runs again
- **THEN** the two C pages and the three F buttons exist exactly once under the `内镜工作站`
  W node with their perms, role 1 holds the whole chain, and the second run inserts nothing

### Requirement: Behavior Parity with US Station

Every registration-station behavior specified by `us-station` (Registration Surface, Workbench
Query Surface, Booking Slot Options Read, Birth Date Capture, Station Room Directory,
Registration Order Amendment, Order Page Catalog Projection, Snapshot Refresh Wiring) SHALL
hold for the ENDO host with only the `/api/v1/us` → `/api/v1/endo` and `us:order:*` →
`endo:order:*` substitutions. The parity verification SHALL be the lumen-endo test classes
mirroring the lumen-us station HTTP/permission test suite.

#### Scenario: Mirrored parity suite passes

- **WHEN** the lumen-endo test suite (the mirror of the lumen-us station HTTP/permission/
  menu-seed tests, substituted to the ENDO paths, perms, and schema) runs
- **THEN** every mirrored scenario passes, proving the substitution leaves no behavioral drift
