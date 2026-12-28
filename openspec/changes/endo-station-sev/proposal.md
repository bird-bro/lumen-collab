# Proposal: endo-station-sev

## Why

Stage B of the `endo-workstation` coordination: the endoscopy department needs its own
executable registration station. The shared kernel landed in stage A
(`workstation-station-kernel-sev`) already owns the department-neutral registration domain and
the shared web shell is extracted (`workstation-shell-shared-web`); what is missing is the ENDO
host that binds the kernel to the endoscopy department's own process, schema, API surface,
permission family, and menu seed.

## What Changes

- Add the `lumen-endo` Maven module (aggregator child): artifact `lumen-endo`, package root
  `org.birdbro.lumen.endo`, `EndoApplication` service shell, `spring.application.name=lumen-endo`,
  port **8084** (the next port-table row — confirms the coordination doc's tentative allocation).
- Own PostgreSQL schema `endo` + Flyway ledger, seeded by the five kernel canonical DDL
  migrations copied verbatim from `lumen-core/src/main/resources/db/kernel/` (the
  department-schema kernel replication pattern lumen-us already follows), then
  `V6__endo_menu_seed.sql`: the cross-schema menu bootstrap (the `V3__us_menu_seed` +
  `V58__us_worklist_menu_seed` shapes) seeding two C pages — 登记 (`endoscopy/registration`,
  `endo/registration/index`, `endo:order:list`) and 诊断列表 (`endoscopy/worklist`,
  `endo/worklist/index`, `endo:order:list`) — under the EXISTING `内镜工作站` W node (system
  V22 already seeds it), plus the F buttons `endo:order:{create,update,cancel}` under the
  registration page, grant carry-over, admin auto-grant, and the setval tails.
- Station HTTP surface under `/api/v1/endo` mirroring the US station trio
  (`RegistrationController`, `SlotConfigController`, `StationRoomController`) as thin
  controllers delegating to the `lumen-core` station-kernel services, gated behind the
  `endo:order:{list,create,update,cancel}` permission family.
- Department descriptor bean `EndoStationProperties` (the `UsStationProperties` twin):
  stationCode `endo`, modality `ENDO`, department id from `lumen.endo.department-id`,
  fail-closed when unbound.
- Feign activation for the kernel port adapters — the patient/number adapters plus
  `SystemRoomApi` and the other `lumen-feign` system-family clients — via the EXPLICIT
  `@FeignClients` clients array (never classpath scan), Sentinel fail-fast fallbacks,
  `lumen.api.{patient,system}` targets, and `lumen.internal-api-key`, mirroring lumen-us.
- No ENDO registration extension table (user ruling 2026-12-24): the kernel extension seam is
  unused; station create/amend bodies carry no `ext`.
- Deployment surfaces: nginx `/api/v1/endo/**` segment → 8084; docker compose service; the
  port-table row in `openspec/coordination/init-project-skeleton.md`; the pg-init GRANT
  documentation twin for the cross-schema menu seed (the documented `V3` precedent).

## Capabilities

### New Capabilities

- `endo-station`: the ENDO registration station surface — host/module conventions, the
  `/api/v1/endo` registration + slot-config + room endpoints, the `endo:order:*` permission
  family, the department descriptor binding, and the menu/perms seed.

### Modified Capabilities

(none — US behavior, the kernel, and provider-side internal permit families are unchanged)

## Impact

- **Code**: new `lumen-sev/lumen-endo/**`; aggregator `pom.xml` `<modules>` entry; no change to
  `lumen-core`, `lumen-us`, `lumen-feign`, or `framework`/`common`.
- **API**: additive new `/api/v1/endo/**` endpoints + `endo:order:*` permission family. No
  existing path, permission, or error contract changes.
- **Data**: new schema `endo` (kernel tables only, via the canonical DDL copies) + cross-schema
  menu/role-menu seed rows. No US or system table structure changes.
- **Tests**: new `lumen-endo` suite (HTTP parity, permission denial, descriptor fail-closed,
  menu-seed idempotency); no existing test moves.
- **Ops/docs**: nginx segment, compose service, port table, pg-init GRANT doc.

## Affected Stacks

- single-stack: lumen-sev

## Depends-On

- coordination `endo-workstation` (stage B; stage A archived 2026-12-25)

## Scope

- In scope: the ENDO host module, schema + kernel-DDL ledger, menu seed, `/api/v1/endo` station
  surface, permission family, descriptor binding, deployment plumbing, and parity tests.
- Out of scope: report domain sinking / report-table renames (stage C), 1033 bridge changes,
  ENDO-specific content — body map/tags, pathology/infection, endoscope identity (stage D),
  drink call / queue, two-level review, anesthesia / bowel-prep / informed consent, a dedicated
  ENDO registration extension table, any US behavior change.

## Success Criteria

- `lumen-endo` boots on 8084 with the `endo` ledger applied; an unbound
  `lumen.endo.department-id` fails closed (room directory answers empty, create refused).
- The station endpoints mirror US behavior 1:1 under the `/api/v1/endo` + `endo:order:*`
  substitution; every endpoint denies without its permission.
- The menu seed re-runs as a row-count no-op and grants the full admin chain.
- `cd lumen-sev && ./mvnw test -q` exits 0 across the reactor.
- No `us:` permission literal or `lumen.us` namespace anywhere inside `lumen-endo`;
  `lumen-core` stays controller-free.

## Constraints

- Keep `lumen-core` untouched and controller-free; the host only binds and exposes.
- Cross-schema writes are limited to the menu seed (the ruled menu-bootstrap exception);
  application queries stay schema-local.
- Provider-side internal permit families are unchanged — ENDO is a consumer carrying the
  internal API key, not a new provider surface.
- Versions come 1:1 from `lumen-bom`; no dependency bumps.
