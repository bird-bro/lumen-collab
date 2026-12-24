# Proposal

## Why

The 14 dict-consuming pages fire one per-catalog wire call each on first mount (5 parallel
requests on `/us/registration`, 4 by-name requests on `system/users`, …) and each page carries
4-6 `useState`+effect dict blocks. The OPS reference resolves the whole vocabulary with ONE
batch call + a global store; lumen adopts the batch endpoint (`dict-batch-map-sev`, backend
lands first) WITHOUT a new store - the existing `@/utils/dict-items` session cache IS the
store (coordination `dict-batch-map.md`, user rulings 2026-12-03).

## What Changes

- `src/api/dicts.ts` gains the batch transport `fetchDictItemsMap()` →
  `GET /system/dicts/detail/map` (no parameters - user correction 2026-12-03: the frontend
  always wants the full set), typed `Record<string, DictItem[]>` (the wire object keys
  are the catalog ids as decimal strings).
- `src/utils/dict-items.ts` gains the missing id-anchored constants (1005 职称 / 1020 角色类型 /
  1022 审核权限 / 1025 设备状态 / 1026 归属类型 / 1030 审计日志类型 next to the existing
  constants); a batch resolver `dictItemsAll()` fires ONE wire call per session (cached
  promise, evicted on failure - same retry policy as today) and
  `dictItemsById` re-routes through it (its signature and session-cache semantics survive -
  every existing resolver and spec reference stays valid, wire calls collapse to the one
  batch; new pages resolve ANY catalog id without registry edits).
- New hook `src/hooks/use-dict-items.ts`: `useDictItems(ids)` composes the batch-backed
  per-id resolvers into one state object and owns ONE error toast per page; pages replace
  their per-catalog `useState`+effect dict blocks with it.
- ALL 14 dict-consuming pages migrate: the 5 by-name consumers (users/roles/logs/device/room)
  re-anchor to the registry ids (completing the dict-lookup-by-id ruling's pending migration),
  the 9 id-anchored pages swap their dict effects for the hook. Status-label flows
  (`usOrderStatusLabels` / `reportStatusLabels`) keep their bridge-fallback degradation and
  resolve through the same batch (their failure toast folds into the page's single toast).
- Frontend cleanup: `fetchDictItemsByName` / `dictItemsByName` / the page `DICT_*` name
  constants become unused and are removed with their tests; the by-name ENDPOINT contract
  stays (backend + api spec untouched).

## Capabilities

### New Capabilities

- (none)

### Modified Capabilities

- `web-app-shell`: adds the app-wide dict vocabulary resolution requirement (id-anchored
  registry, one batch wire call per session, session cache, failure eviction, the hook).
- `web-system-console`: MODIFIED `User Management` (the four profile dict selects re-anchor
  from the by-name lookup to the id-anchored batch resolver: 性别 1004 / 职称 1005 /
  检查类型←catalog 1024 / 审核权限 1022), MODIFIED `Role Management and Menu Assignment`
  (the 类型 vocabulary resolves through the id-anchored resolver - catalog 1020 - instead of
  the by-name endpoint URL), MODIFIED `Modality Catalog Resolution by Id` (the setting pages'
  id anchor stays 1024; the transport wording moves from the single items-by-id endpoint to
  the session batch resolver).
- (`web-us-station` needs NO delta: its requirements reference the `dictItemsById` resolver
  and the id anchors, which both survive; the wire transport behind them changes only
  internally. `web-patient-archive` pins no dict transport.)

## Impact

- `lumen-web/src`: `api/dicts.ts`, `utils/dict-items.ts`, new `hooks/use-dict-items.ts`, and
  the 14 page modules under `pages/us`, `pages/system`, `pages/setting`; test updates where
  suites stub the dict clients (URL-based stubs move from `/items-by-id` to `/detail/map`).
- Depends on `dict-batch-map-sev` being deployed and user-verified first (backend-first rule);
  no nginx/security-config change (the endpoint rides the same authenticated `/api/v1/system/**`
  surface).
