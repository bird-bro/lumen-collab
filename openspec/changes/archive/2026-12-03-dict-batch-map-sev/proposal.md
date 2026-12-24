# Proposal

## Why

Every dict-consuming page fires one `GET /system/dicts/detail/items-by-id/{catalId}` wire call per
catalog on first mount (`/us/registration` alone fans out 5). The frontend session cache dedupes
repeats, but the first-mount fan-out stays N round trips. The OPS reference project resolves the
whole vocabulary set with ONE batch endpoint (lumen adopts a GET no-param `/detail/map` form);
lumen adopts the same shape (coordination `dict-batch-map.md`, user ruling 2026-12-03).

## What Changes

- `lumen-system` gains `GET /api/v1/system/dicts/detail/map` (authenticated-only, no permission
  string - same gate as the single lookups; user correction 2026-12-03: no parameters - the
  frontend always wants the full set): `data` = JSON object keyed by catalog id (the Java
  `Map<Integer, List<DictItemDto>>` integer keys serialize as decimal strings), each value the
  SAME slim `{code, value, tag?}` projection as `items-by-id`, `sort` ascending within each
  catalog.
- A catalog with no live+enabled details (unknown / deleted / disabled catalog, or zero enabled
  rows) is ABSENT from the map - the client normalizes an absent key to an empty vocabulary.
- `DictDetailManageService` gains an OVERLOADED no-arg batch method `listEnabledItemsByCaIds()`;
  the existing single-id/by-name methods are untouched (never-modify rule).
- The single-catalog endpoints (`GET /items-by-id/{catalId}`, `GET /items/{catalogName}`) stay
  live and unchanged.

## Capabilities

### New Capabilities

- (none)

### Modified Capabilities

- `api`: adds the batch dict map lookup requirement next to the existing single-catalog lookup
  requirements (Dict Items Lookup By Catalog Name / the items-by-id twin) - the endpoint surface
  of `lumen-system` grows; no existing requirement's behavior changes.

## Impact

- `lumen-sev/lumen-system`: `manage/controller/DictDetailController` (+1 endpoint),
  `manage/service/DictDetailManageService` (+1 overload), `manage/service/impl/DictDetailManageServiceImpl`
  (+1 implementation over standard wrapper `list()` calls), tests mirroring
  `AuthDictItemsLookupTests`.
- The frontend consumes this in the sibling change `dict-batch-map-web` (soft-tagged to the same
  coordination doc `openspec/coordination/dict-batch-map.md`) - backend lands FIRST, the frontend
  builds against the real endpoint.
