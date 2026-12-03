# Execution Contract

> Auto-generated compact bridge from planning artifacts.
> Do not duplicate full proposal/spec/design/tasks content here; cite source paths and line refs.
> Review AI-marked sections before applying. guard.sh checks contract existence + freshness.

## Source Map

- Proposal: `proposal.md`
- Specs: `specs/*/spec.md`
- Design: `design.md`
- Tasks: `tasks.md`

## Intent Lock

- **Change name**: dict-batch-map-sev
- **Problem to solve**:
Every dict-consuming page fires one `GET /system/dicts/detail/items-by-id/{catalId}` wire call per
catalog on first mount (`/us/registration` alone fans out 5). The frontend session cache dedupes
repeats, but the first-mount fan-out stays N round trips. The OPS reference project resolves the
whole vocabulary set with ONE batch endpoint (`GET /manage/dict/detail/map` → map; lumen's GET no-param form per user corrections 2026-12-03);
lumen adopts the same shape (coordination `dict-batch-map.md`, user ruling 2026-12-03).

<!-- AI: summarize the above into 1-2 sentences -->
- **Problem in one line**: `lumen-system` gains `GET /api/v1/system/dicts/detail/map` -
  no parameters, `{catalId: items[]}` map out (slim projection, sort asc, absent-key for
  catalogs without enabled details) so the frontend can fetch the whole dict set in one wire
  call.
- **In scope**: the no-arg batch service overload + `GET /detail/map` endpoint + tests (map semantics,
  controller round trip, auth gate, single-lookups-unchanged guard).
- **Out of scope**: no backend caching; no change to single-catalog endpoints, dict CRUD, or
  seeds; the frontend consumption is the sibling change `dict-batch-map-web`.

## Approved Behavior

<!-- AI: review and confirm these verification scenarios -->
- `specs/api/spec.md`
5:### Requirement: Dict Items Batch Map by Catalog Ids
22:#### Scenario: Multiple catalogs resolved in one call
29:#### Scenario: Catalog without enabled details is absent, not an error
36:#### Scenario: Missing or empty ids resolve to an empty map
41:#### Scenario: Batch lookup requires authentication but no permission string
47:#### Scenario: Single-catalog lookups stay live


## Design Constraints

- **Architecture/Decisions**:
- **Batch = per-id reuse of the single resolver.** `listEnabledItemsByCaIds(List<Integer>)`
  dedupes the id list (Hutool `CollUtil`), iterates, and calls the existing
  `listEnabledItemsByCaId(id)` per id, collecting non-empty results into a
  `LinkedHashMap<Integer, List<DictItemDto>>`. Rationale: catalog gating + projection stay in
  exactly one code path (no second query dialect to keep in sync); ~17 PK-anchored point
  queries are sub-millisecond server-side - the wire fan-out was the cost, not the queries.
  A single `ca_id IN (...)` grouped query was considered and rejected: it re-implements the
  catalog-level enable/deleted gate in a second place for a gain that does not change any
  observable behavior.
- **No request body** (user correction 2026-12-03): `GET /map` calls the no-arg overload
  verbatim; the response rides the standard `GlobalResponseAdvice` envelope.
- **Technical constraints**: never-modify rule (new overload + additive controller method, no
  constructor change); authenticated-only, no permission string; standard
  `GlobalResponseAdvice` envelope; JDK 11 reactor build from `lumen-sev/`.

## Task Batches

<!-- AI: review task batching; adjust goals/inputs/outputs per batch -->
5:- [ ] 1.1 RED: extend the dict lookup tests (new `DictBatchMapTests` mirroring
9:- [ ] 1.2 GREEN: add `Map<Integer, List<DictItemDto>> listEnabledItemsByCaIds(List<Integer> ids)`
16:- [ ] 2.1 Add `manage/dto/DictMapRequest` (`List<Integer> ids`, no validation annotation - the
18:- [ ] 2.2 Add `@PostMapping("/map")` to `DictDetailController` calling the overload verbatim
20:- [ ] 2.3 Controller-level test coverage in the same test class: GET `/map` round trip
25:- [ ] 3.1 `./mvnw -pl lumen-system -am test -q` green (log to file, report exit code + counts)
26:- [ ] 3.2 Real-endpoint check against the dev backend: POST the registry ids

## Test Obligations

<!-- AI: identify behaviors requiring failing-test-first from scenarios above -->
- **Behaviors requiring failing-test-first**: the batch overload map semantics (multi-catalog
  resolution keyed by id, `sort` asc slim items) - RED test before `listEnabledItemsByCaIds`.
- **Required edge cases**: catalog without enabled details → key absent; disabled catalog →
  key absent; tagged items serialize `tag`, untagged keep the strict two-key shape; live
  throwaway catalog appears.
- **Regression-sensitive areas**: the single `items-by-id` / `items/{catalogName}` endpoints
  stay byte-identical (guard scenario "Single-catalog lookups stay live"); the auth gate
  (authenticated-only, no permission string) unchanged.

## Execution Mode

- **Mode**: `Batch Inline`
- **Selection rationale**: 7 tasks, single module (`lumen-system`), one cohesive service+controller
  slice with no cross-module deps and no risk indicators - TDD pairs (1.1→1.2, 2.3) stay in one
  batch; task 3.2 (real-endpoint check) is the user-verification gate the web change waits on.

## Verification Dimensions

| Dimension | Status | Findings |
|:--|:--|:--|
| Completeness | Pending | - |
| Correctness | Pending | - |
| Coherence | Pending | - |

**Overall**: Pending

## Review Gates

- **Mandatory review points**: task 3.2 - the user verifies the real endpoint response before
  `dict-batch-map-web` starts consuming (backend-first gate, coordination doc).
- **Blocking categories**: any single-catalog endpoint behavior change (regression guard);
  permission-string drift on the new endpoint.

## Escalation Rules

- **When to rewind to proposing**: new scope appears; key design assumption wrong; interfaces change materially
- **When NOT to continue**: contract intent lock no longer matches proposal scope
