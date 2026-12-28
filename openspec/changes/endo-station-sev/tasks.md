# Tasks — endo-station-sev

## 1. Module skeleton

- [ ] 1.1 Aggregator `pom.xml`: add the `lumen-endo` module entry; create `lumen-endo/pom.xml` mirroring `lumen-us/pom.xml`'s dependency set (lumen-core, framework/common starters, sentinel, feign, mybatis-plus, flyway, test kit) with versions from `lumen-bom` only
- [ ] 1.2 `EndoApplication` at `org.birdbro.lumen.endo` (scan `org.birdbro`, `@MapperScan org.birdbro.**.mapper`, enable the Feign clients config class); `application.yml`: port 8084, `spring.application.name=lumen-endo`, flyway schemas/default-schema `endo`, `lumen.api.{patient,system}` + `lumen.internal-api-key` + sentinel mirrors of lumen-us
- [ ] 1.3 Boot smoke: the context loads with zero controllers (test class asserting the shell wires and kernel station beans register)

## 2. Kernel DDL ledger + operation-log neutral name (design D9)

- [ ] 2.1 Copy `lumen-core/src/main/resources/db/kernel/V1..V6` verbatim into `lumen-endo/src/main/resources/db/migration/` as V1–V6 (byte-identical; verify with a diff)
- [ ] 2.2 Ledger test: fresh-`endo` migration applies V1–V6 exactly and the table set matches the kernel DDL incl. `exam_order_operation_log` (no ENDO extension table)
- [ ] 2.3 Kernel rename: `OrderOperationLog` entity `@TableName` → `exam_order_operation_log` (+ stale comment refs in the entity/mapper/type-handler javadoc); author canonical kernel `V6__exam_order_operation_log.sql` distilled to the CURRENT us-schema table shape (post-V73: `changes` jsonb + snapshot columns — derive from the us table definition) and pin it with a schema test
- [ ] 2.4 lumen-us `V78__operation_log_neutral_rename.sql`: `ALTER TABLE us_order_operation_log RENAME TO exam_order_operation_log` (rows preserved) + same-batch fixes to the us tests referencing the old name
- [ ] 2.5 lumen-us `V79__us_register_menu_icon_fresh_install.sql` (design D10): the 登记 icon UPDATE keyed by `component = 'us/registration/index'` (the V60 worklist twin shape — content identity, NULL-safe icon guard, guarded no-op re-run); system V58 stays untouched

## 3. Descriptor + Feign activation

- [ ] 3.1 `EndoStationProperties` (`lumen.endo.department-id`) exposed as the `StationRegistrationDescriptor` bean (stationCode `endo`, modality `ENDO`); fail-closed test: null department id → room directory empty + create refused (mirrors the kernel posture)
- [ ] 3.2 Feign activation config with the EXPLICIT clients array (kernel patient/number adapters + system-family clients incl. `SystemRoomApi`) + Sentinel fail-fast fallbacks mirroring lumen-us; test asserting the array is the registration surface (no scan)

## 4. Station HTTP surface

- [ ] 4.1 `RegistrationController` (`/api/v1/endo`): POST `/patients/resolve`, POST `/orders`, GET `/orders`, GET `/orders/status-counts`, GET `/orders/slot-options`, POST `/orders/{id}/cancel`, PUT `/orders/{id}` — thin delegates to kernel services, `endo:order:*` method checks, ext-less bodies; HTTP parity tests mirroring the lumen-us station controller tests (create walk-in / pre-registered, amend, cancel, page filters, status counts, resolve envelope, slot options incl. `configured:false`)
- [ ] 4.2 `SlotConfigController` + `StationRoomController` (`/api/v1/endo`): slot-configs CRUD and GET `/rooms` (department-scoped via the kernel); parity tests incl. permission denial cases for every endpoint

## 5. Menu and perms seed

- [ ] 5.1 `V7__endo_menu_seed.sql`: two C pages (登记 `endo/registration/index`, 诊断列表 `endo/worklist/index`, both `endo:order:list`) under the existing `内镜工作站` W node + F buttons `endo:order:{create,update,cancel}` under 登记, grant carry-over, admin auto-grant, setval tails, content-only anchors, explicit `system.` qualification (the V3/V58 discipline)
- [ ] 5.2 Seed tests: fresh apply inserts each node once; re-run is a row-count no-op; role-1 chain grant complete; anchors break loudly (no NULL W node silent success)

## 6. Deployment plumbing

- [ ] 6.1 nginx `/api/v1/endo/**` → 8084 segment; docker compose `lumen-endo` service (env-var pattern as lumen-us)
- [ ] 6.2 `openspec/coordination/init-project-skeleton.md` port row (`lumen-endo | 8084`); pg-init GRANT doc gains the endo menu-seed twin block

## 7. Gate

- [ ] 7.1 House-rule scan: no `us:order` literal / `lumen.us` namespace / controller inside `lumen-core` (grep + archaic check)
- [ ] 7.2 `export JAVA_HOME=$(/usr/libexec/java_home -v 11) && cd lumen-sev && ./mvnw test -q` exits 0 across the reactor
- [ ] 7.3 `openspec validate endo-station-sev` passes; specs WHEN/THEN all covered by the tests above
