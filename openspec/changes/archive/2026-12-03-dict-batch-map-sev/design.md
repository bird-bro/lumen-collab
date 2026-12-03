# Design

## Context

The dict data layer is the copied OPS `framework/dict` shape: `dict_catal` (catalogs) +
`dict_detail` (rows, `ca_id` FK, `@TableLogic deleted`, `enable`, `sort`, spare `tag` pair).
`DictDetailManageServiceImpl` already owns the per-catalog resolution contract in ONE place:
`listEnabledItemsByCaId(Integer)` gates on the LIVE+ENABLED catalog then projects enabled
details to the slim `DictItemDto` (V12 single-text model). The controller
(`DictDetailController`, base `/api/v1/system/dicts/detail`) exposes the single lookups;
auth = authenticated-only, no permission string. Shared contract lives in the coordination
doc `openspec/coordination/dict-batch-map.md`.

## Goals / Non-Goals

**Goals:**
- One wire call resolves the frontend's whole catalog registry (~17 small catalogs).
- Semantics IDENTICAL to the single lookup (slim projection, `sort` asc, unknown/disabled →
  absent/empty, never an error) so the frontend resolver swaps transports without behavior drift.

**Non-Goals:**
- No caching on the backend (the frontend session cache owns repeat suppression).
- No change to the single-catalog endpoints, the dict CRUD surface, or any seed/migration.
- No request-size hardening beyond what exists globally (intranet tool; the frontend posts
  its fixed registry - HERO scope).

## Decisions

- **Batch = GET no-param + plain wrapper `list()` ×2 (user corrections #2-#4 2026-12-03).**
  `DictDetailController` exposes `GET /map` (no body, no DTO - the frontend always wants the
  full set, so the draft's `{ids}` body was ceremony); `listEnabledItemsByCaIds()` queries the
  LIVE+ENABLED catalogs via `dictCatalService.list()` (stream → id set) then their enabled
  details via `dictDetailService.list()` (`IN(liveIds)`, `enable=1`, ordered `ca_id, sort`),
  projecting and grouping into the LinkedHashMap. Custom SQL and the `DictMapRequest` DTO are
  GONE - with the IN filter dropped, the JOIN's only reason (fusing gate+filter in one round
  trip) vanished, and standard wrapper CRUD carries `@TableLogic` deleted-filtering for free.
  `DictDetailMapper` stays at its pristine copied shape (upstream-sync neutral). The slim
  projection stays inlined (never-modify rule keeps the single public method byte-identical).
- **No request body**: the GET rides the standard `GlobalResponseAdvice` envelope; the response
  shape is the same catalog-keyed map the drafts contracted.
- **Additive surface only**: new `@GetMapping("/map")` on the existing controller, new
  overload on the existing interface - no existing public method is modified
  (never-modify rule); no constructor change (the service is already injected).

## Risks / Trade-offs

- Two wrapper queries per batch call (gate + details) - accepted: the map answers a whole
  session, the tables are tiny, and standard CRUD beats a maintained custom SQL at this scale.
- JSON object keys arrive as strings on the wire (`"1004"`) - documented in the spec delta and
  mirrored in the web change's client typing (`Record<string, DictItem[]>`); consumers never
  parse keys manually (the resolver owns it).
- GET-all returns operator-created catalogs the frontend registry does not know - harmless
  (the frontend reads only the keys its constants reference), and it future-proofs new pages.
