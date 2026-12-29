# Design — endo-station-sev

## Context

Stage A archived the department-neutral registration domain into `lumen-core`
(`org.birdbro.lumen.core.station`: registration order service, slot config, station room
service, snapshot poller, DTOs, patient/number Feign port adapters, the
`StationRegistrationDescriptor` seam) and extracted the web shell. `lumen-us` is the reference
host: shell + controllers at `org.birdbro.lumen.us.station`, `UsStationProperties` descriptor
bean, explicit Feign array, Sentinel fallbacks, its own schema ledger seeded with kernel DDL,
and the cross-schema menu seed precedent (V3 + V58). The endo ledger starts fresh — no
in-flight rows — so its kernel migrations can be verbatim copies of the canonical DDL
(`lumen-core/src/main/resources/db/kernel/V1..V5`).

## Goals / Non-Goals

**Goals:**
- A bootable, isolated `lumen-endo` host that exercises the kernel 1:1 like lumen-us does.
- Zero kernel/US source changes; the host only binds, exposes, and seeds.

**Non-Goals:**
- No report surface, no 1033 changes, no ENDO-specific content (stages C/D per coordination).
- No extension table; no new permit-all provider families; no dependency version changes.

## Decisions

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
  `StationRegistrationDescriptor` bean. NULL department id = unbound = fail closed (kernel
  posture, no host-side defaulting).
- **D4 — No extension seam usage**: create/amend bodies pass `ext = null`; no ENDO ext table
  or entity exists in this stage.
- **D5 — Feign + resilience**: explicit `@FeignClients(clients = {...})` array listing the
  kernel port adapters' client interfaces and the system-family clients (`SystemRoomApi` et
  al.) — the array is the only registration surface (a missing entry is a startup failure,
  not a silent stub); Sentinel fail-fast fallbacks mirror lumen-us's wiring;
  `lumen.api.patient/system` targets + `lumen.internal-api-key` configured like lumen-us.
- **D6 — Security**: mirror the lumen-us security configuration with the `endo:order:*`
  expression family (method-level checks on the controllers, same denied-contract); no new
  permit-all entries (ENDO consumes internal endpoints with the API key; providers unchanged).
- **D7 — Deployment plumbing**: nginx adds the `/api/v1/endo/**` → 8084 segment; docker
  compose gains the `lumen-endo` service (same env-var pattern as lumen-us);
  `openspec/coordination/init-project-skeleton.md` gains the 8084 row; the pg-init GRANT doc
  gains the endo twin of the cross-schema menu-seed grant block.
- **D8 — Test strategy**: mirror the lumen-us station test classes (HTTP behavior, permission
  denial, menu-seed idempotency/grant shape) under lumen-endo with substituted paths/perms;
  transport-independent kernel behavior tests stay in lumen-core (already green) and are NOT
  duplicated; add a fail-closed descriptor test; a full reactor `./mvnw test -q` is the gate.
- **D10 — US 登记 icon fresh-install repair (worker escalation ruling, 2026-12-28)**: system
  V58__register_menu_icon.sql keys its guard on `id = 97` (data, not contract — the
  fresh-install trap); a fresh test DB assigns the us V3-seeded 登记 page id 107, the guard
  misses, the icon stays NULL and UsWorklistMenuIconTests fails the reactor gate. Ruling: the
  repair rides the us ledger (the V60__us_worklist_menu_icon.sql twin) as V79, guard keyed by
  the page's CONTENT identity (`type='C' AND component='us/registration/index' AND deleted=0`,
  NULL-safe icon guard — never perms, both US C pages share `us:order:list`, never title).
  The applied system V58 stays untouched (applied-migration immutability).
- **D9 — Operation-log neutral name (worker escalation ruling, 2026-12-28)**: the kernel
  order-aggregate operation log ships a US-prefixed physical table
  (`us_order_operation_log`) — a stage-A move artifact the canonical DDL omitted; the kernel
  create transaction writes the log, so ENDO create 500s without the table and deferral is not
  viable. Ruling: rename to `exam_order_operation_log` (the 2026-12-24 department-neutral
  table direction). The entity annotation is the single SQL source (MyBatis-Plus); the
  canonical kernel DDL gains V6 distilled to the CURRENT us-schema shape (post-V73, incl. the
  `changes` jsonb + snapshot columns — derive from the us table definition and pin with a
  schema test); lumen-us ledger adds V78 `ALTER TABLE us_order_operation_log RENAME TO
  exam_order_operation_log` (rows preserved, us test-name fixes same batch); the endo ledger
  replicates V6 and the menu seed shifts V6→V7. Rejected alternatives: per-host dynamic table
  mapping (two names forever) and cloning the `us_` name into the endo schema (cements the
  misnomer).

## Risks / Trade-offs

- [W-node anchor drift (title/icon changes)] → anchors are content-only with EXISTS guards per
  the V3/V58 discipline; the seed never assumes ids and re-runs as a no-op.
- [Kernel DDL drift between endo's V1–V5 copies and future kernel changes] → accepted for the
  stage-B ledger; a future kernel DDL change proposal must append, not rewrite, and existing
  department ledgers follow their own histories (same rule lumen-us already lives under).
- [Cross-schema seed needs grants the dev compose may not carry] → pg-init doc twin + compose
  env parity; the migration fails loudly (not silently skips) if grants are missing.
- [Port 8084 collision on developer machines] → same mitigation class as 8083 (configurable
  via env override in compose; the pinned default follows the port table).

## Migration Plan

Deploy order: DB grants → `lumen-endo` artifact (built with the current `lumen-core`; never
mixed with an older core jar) → nginx segment → compose service. Rollback: remove the endo
service + nginx segment; the `endo` schema and seed rows are department-local and can be
dropped independently — no shared-surface rollback.

## Open Questions

(none — port, schema, perms, seed shape, and scope are all pinned by the coordination doc and
prior rulings)
