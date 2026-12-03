# Spec Delta

## ADDED Requirements

### Requirement: Dict Vocabulary Batch Resolution

The SPA SHALL resolve page dict vocabularies through the ID-ANCHORED session registry in
`src/utils/dict-items.ts` (one named `*_DICT_ID` constant per consumed catalog). The FIRST
dict consumer of a session SHALL trigger exactly ONE batch wire call
(`GET /api/v1/system/dicts/detail/map`, no parameters, per the api spec's Dict Items Batch
Map) whose catalog-id-keyed map backs every per-catalog resolution for the session - the `dictItemsById` resolver (signature and
session-cache semantics unchanged, now batch-backed), the `useDictItems(ids)` hook (one call
replacing a page's per-catalog `useState`+effect dict blocks, owning ONE error toast per
page), and the status-label resolvers. A failed batch fetch SHALL NOT be cached: the promise
evicts, every consuming vocabulary degrades (empty option set / the bridge-fallback floors for
the status meters), the page surfaces its one error toast, and the next mount retries the wire.
A registry id absent from the map resolves to an empty vocabulary (raw-code fallback paths
unchanged). By-name dict resolution SHALL be retired from page code (the dict-lookup-by-id
ruling 2026-11-19 completes): the five former by-name consumers (users/roles/logs/device/room)
anchor on the registry ids 1004/1005/1020/1022/1024/1025/1026/1030, and the by-name frontend
helpers are removed while the by-name ENDPOINT contract stays untouched.

#### Scenario: One batch wire call per session

- **WHEN** several pages and consumers request overlapping or distinct catalogs within one
  session (route switches, drawer reopens, remounts included)
- **THEN** exactly one `GET /system/dicts/detail/map` wire call fires per session and every
  consumer resolves from its cached map without further dict wire calls

#### Scenario: Failed batch fetch degrades and retries

- **WHEN** the batch call fails (backend down, transient error)
- **THEN** each consuming page degrades - vocabularies to empty option sets with the page's
  one error toast, the status meters to their bridge-fallback labels - and a later page mount
  fires the batch again (the failure is never cached)

#### Scenario: Hook replaces the per-catalog page wiring

- **WHEN** a page consumes N catalogs (e.g. the registration workbench's four vocabularies)
- **THEN** one `useDictItems([...ids])` call provides them all, replacing the per-catalog
  `useState`+effect blocks, and the page renders the vocabularies once the map resolves

#### Scenario: Absent catalog id degrades to an empty vocabulary

- **WHEN** a catalog id has no entry in the batch map (unknown/disabled catalog)
- **THEN** that page vocabulary renders empty (the raw-code label fallbacks apply unchanged)
  and the page never blocks
