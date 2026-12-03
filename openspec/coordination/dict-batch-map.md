# Coordination: dict-batch-map

> Cross-stack parent. Shared design/decisions + per-stack change registry.
> Per-stack changes are soft-tagged via `openspec new change <name> --goal "dict-batch-map"`.

## Why

Every dict-consuming page fires one `GET /system/dicts/detail/items-by-id/{catalId}` wire call per
catalog on first mount (5 parallel requests on `/us/registration`: 1004/1006/1023/1002/1031; 5 more
by-name calls on `system/users`). The frontend session cache (`@/utils/dict-items` ITEMS_CACHE)
already dedupes per session, but the first-mount fan-out and the per-page 4-6 `useState`+effect
dict wiring stay. The OPS reference project solves this with ONE batch endpoint
(`POST /manage/dict/detail/map`, `{ids[]}` → `{catalId: items[]}` map) + a global store. User
rulings 2026-12-03: adopt the OPS batch endpoint; do NOT build a new store (the existing
module-level cache IS the store); migrate ALL 14 dict-consuming pages; the 5 by-name consumers
complete the dict-lookup-by-id ruling's pending migration and anchor on ids.

## Shared Design

### Batch endpoint (the cross-stack contract)

- `GET /api/v1/system/dicts/detail/map`, NO parameters (user correction 2026-12-03: the
  frontend always wants the full set - a body was ceremony), authenticated-only (no permission
  string - same gate as `items-by-id`). Resolves EVERY live+enabled catalog in one call.
- Response `data`: a JSON object keyed by catalog id (Jackson serializes the Java
  `Map<Integer, List<DictItemDto>>` integer keys as decimal strings):
  `{"1004": [{"code": 100401, "value": "男"}, {"code": 100402, "value": "女", "tag": "..."}], ...}`
  - Values: the SAME slim `{code, value, tag?}` projection as `items-by-id`
    (`@JsonInclude(NON_NULL)`, `sort` ascending within each catalog).
  - A catalog with no live+enabled details (unknown / deleted / disabled / zero enabled rows) is
    ABSENT from the map - the client resolver normalizes an absent key to `[]`.
  - One query: `dict_detail WHERE ca_id IN (...) AND enable = 1 (AND deleted = 0 via @TableLogic)
    ORDER BY ca_id, sort ASC`, grouped by `ca_id` preserving sort order.
- The single-catalog endpoints (`items-by-id/{catalId}`, `items/{catalogName}`) stay live and
  unchanged - admin surfaces and any out-of-tree consumers keep their contract.

### Frontend mechanism (no new store)

- `src/utils/dict-items.ts` stays THE session store. Additions:
  - Catalog id registry: named `*_DICT_ID` constants for every page-consumed catalog (fills the
    six by-name gaps: 1005 职称 / 1020 角色类型 / 1022 审核权限 / 1025 设备状态 / 1026 归属类型 /
    1030 审计日志类型) + one `APP_DICT_IDS` array (the batch request payload).
  - Batch resolver `dictItemsAll()`: ONE wire call for the whole registry, cached as a single
    session promise; failure evicts the promise (retry on next mount - same policy as today);
    `dictItemsById` re-routes through it (per-catalog callers keep working, wire calls collapse
    to the one batch).
  - New hook `src/hooks/use-dict-items.ts`: `useDictItems(ids)` replaces each page's 4-6
    `useState`+effect dict blocks; one error toast per page on batch failure (per-catalog
    toasts die with the per-catalog effects), vocabulary degrades to empty.
- Status-label resolvers (`usOrderStatusLabels` / `reportStatusLabels`) re-route through the
  batch automatically (they call `dictItemsById` internally); their bridge-fallback degradation
  floor is untouched.
- `fetchDictItemsByName` / `dictItemsByName` / the page `DICT_*` name constants become unused
  after migration and are removed frontend-side; the by-name ENDPOINT contract stays in the
  backend + spec (transport deletion only).

## Decisions

- Adopt the OPS batch-map shape (object keyed by catalog id), NOT an array of pairs - the user
  named OPS as the reference; the `{ids}` body was dropped in favor of GET-all (the frontend
  always wants the full set) - 2026-12-03.
- No new store machinery (no Pinia/zustand/Context) - the module-level `ITEMS_CACHE` already
  provides the OPS store's pending-promise dedupe; user ruling - 2026-12-03.
- Fetch scope = ALL live+enabled catalogs in one call (OPS default `getDictData()` behavior),
  not per-page id subsets - the whole set is a few KB once per session, and every page then
  makes zero additional calls; user re-confirmed against the page-subset alternative (which
  would re-introduce one call per page-first-visit) - 2026-12-03.
- By-name consumers (roles/logs/users/device/room) migrate to id anchors in this change -
  completes the dict-lookup-by-id ruling's "until they migrate" clause; seeds pin the ids
  (V6/V23/V25/V26/V27) - 2026-12-03.
- Absent-key semantics for unknown/disabled catalogs (client normalizes to `[]`) - mirrors the
  single lookup's never-error contract, natural `GROUP BY` shape - 2026-12-03.

## Change Registry

| Stack | Change | Status | Verify |
|:--|:--|:--|:--|
| backend | dict-batch-map-sev | archived 2026-12-03 | PASS (357/357, L2 4/4) |
| frontend | dict-batch-map-web | archived 2026-12-03 | PASS (663/663, L2 30/30) |

## Gate

Verify each stack independently. When ALL registered changes have an acceptable verify credential
(`PASS`, or user-confirmed `PASS_WITH_ISSUES`), preflight all credentials and batch-archive them.
