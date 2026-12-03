# Design

## Context

`@/utils/dict-items.ts` already IS the session store: module-level
`ITEMS_CACHE: Map<string, Promise<DictItem[]>>` with promise-cached, failure-evicting
resolvers (`dictItemsById` id-anchored, `dictItemsByName` legacy). The status-label layer
(`usOrderStatusLabels` / `reportStatusLabels` + bridges) rides `dictItemsById`. 14 pages
consume dicts: 9 id-anchored, 5 by-name (users/roles/logs/device/room - the
dict-lookup-by-id ruling's pending migration). Shared contract in
`openspec/coordination/dict-batch-map.md`; the backend endpoint lands first
(`dict-batch-map-sev`) and is user-verified before this change consumes it.

## Goals / Non-Goals

**Goals:**
- Exactly ONE dict wire call per session (the OPS full-registry batch).
- Page dict wiring collapses to one hook call; every spec-pinned behavior (labels,
  fallbacks, one-error-message-per-page, bridge floors) survives verbatim.

**Non-Goals:**
- No new store machinery (no zustand/Pinia/Context) - user ruling 2026-12-03.
- No per-page id subsets, no lazy per-page batch payloads - the registry is ~17 tiny
  catalogs; OPS's `getDictData()` default (fetch all) is the adopted shape.
- No by-name endpoint removal (backend contract stays); only the frontend helpers die.
- No redesign of the status-label resolvers - they keep their bridges and fallback floors.

## Decisions

- **`dictItemsById` stays the public per-catalog resolver, re-routed to the batch.**
  Internally it now awaits the session batch map (`dictItemsAll()`: one parameterless
  `GET /detail/map` wire call cached as a single module promise - evict on failure). Rationale: every existing resolver and spec reference (`web-us-station` pins
  `dictItemsById` by name) stays literally true; the 5 by-name consumers and the hook all
  funnel through one path; zero wire-count regression for any caller pattern.
- **The hook composes per-id resolvers.** `useDictItems(ids)` = `useState` +
  `Promise.all(ids.map(dictItemsById))` → one `Record<number, DictItem[]>` state, alive-guarded;
  failure = ONE `message.error` via `App.useApp()` + empty vocab state. Status-label effects
  on migrated pages DROP their own toast (their catch degrades silently to the bridge floor) -
  the hook's single toast keeps each page at one error message (the web-us-station
  one-error-message wording holds).
- **Registry constants added next to the existing ones** (1005 职称 / 1020 角色类型 /
  1022 审核权限 / 1025 设备状态 / 1026 归属类型 / 1030 审计日志类型; seeds V6/V23/V26/V27/V25
  pin the ids). No id-list array anywhere: the GET-all contract (user correction) means a new
  page resolves any catalog id without registry edits. `ROLE_TYPE_DICT_NAME` /
  `AUDIT_LOG_TYPE_DICT_NAME` and the pages' `DICT_*` name strings are removed with their
  consumers.
- **Wire typing**: `fetchDictItemsMap(ids): Promise<Record<string, DictItem[]>>`; the
  resolver converts keys to numbers once; consumers never touch string keys.
- **Page migration is mechanical**: each page's dict effect block → `const dicts =
  useDictItems([...])`, consumers read `dicts[GENDER_DICT_ID]` etc.; props passing into
  sub-components keeps its shape. US pages' `usOrderStatusLabels`/`reportStatusLabels`
  effects stay as-is except the toast removal noted above.

## Risks / Trade-offs

- One fat-ish payload per session (every live catalog, not just the frontend's ~17 known
  ones) - accepted: a few KB once per session; the session totals shrink from ~14×N calls to 1.
- All vocabularies share one failure domain (batch fail = all empty) - accepted: identical
  retry policy and per-page error surfaces; the bridge floors keep meters alive.
- Test churn: suites stubbing `@/utils/dict-items` or URL-matching `/items-by-id` need
  retargeting to the batch shape - tracked as tasks, mechanical.
