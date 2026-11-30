# Design — us-order-registrar-column

## Context

The room-name join (`applyRoomNames` in `RegistrationOrderServiceImpl`) is the house
precedent for read-time name resolution: ONE directory read per page, degraded bands yield
null names, never a failed page. The user directory has no internal channel yet — lumen-feign
carries only `SystemRoomApi` under `feign/system`.

## Goals / Non-Goals

**Goals:**
- The page rows carry `registrarName` (create_by uid → display name), one batched lookup.
- Add-only Feign surface + a system internal endpoint mirroring the room pattern.

**Non-Goals:**
- No 报告医生/报告时间 (no report domain in v1 — frontend placeholder columns render "—").
- No query/filter by registrar (not asked; the wide-list rework only displays it).
- No user-cache/invalidation work (page-scoped lookup, room-join cadence).

## Decisions

- **D1 — Feign shape**: `SystemUserApi` under `feign/system` (add-only): `R<List<UserInternalSummary>> listInternalByIds(@RequestParam("ids") List<Integer> ids)`; `UserInternalSummary {id, name}`; the fallback mirrors `SystemRoomApiFallback` (empty list + warn). `@FeignClient(name = "lumen-system", path = "/api/v1/system/internal/users", contextId = "systemUserApi")` — the room client's config family.
- **D2 — system endpoint**: `InternalUserController` at `/api/v1/system/internal/users/list?ids=` behind the SAME `X-Internal-Key` interceptor family (the room controller's javadoc contract); a read-only query over the user directory (`SELECT id, name FROM user WHERE id IN (...) AND deleted = 0` via the existing user mapper/service — no new table). ids param = comma-separated (Feign List → query expansion, the room list's shape).
- **D3 — the join**: `applyRegistrarNames(IPage<RegistrationOrderView>)` after `applyRoomNames` — collect distinct non-null `createBy` uids, ONE `listInternalByIds` call when non-empty, map id→name onto the views; a null/empty answer (fallback/degraded) leaves names null. Runs INSIDE the existing page read; the meter (statusCounts) untouched — it returns counts, not rows.
- **D4 — add-only Feign discipline**: no edits to existing feign files beyond the new trio (Api + Fallback + DTO); the `feign/system` package grows, nothing else moves. The US module's seam tests already `@MockBean` the room client family — the new client joins the same mock family (the feign-consumer-test-seam precedent).

## Risks / Trade-offs

- **A page of legacy rows with deleted users** → null names render "—" (the spec's degraded
  band; the audit uid stays in `createBy` for the detail path).
- **The internal-key interceptor is manage-domain-configured** — the user endpoint must join
  the SAME configurer (one more path entry) or it stays ungated/ungated-mismatched; follow the
  room controller's registration exactly (a NEW configurer entry edit is additive to the
  manage-domain configurer, NOT the copied framework WebMvcConfig).
