# Tasks

## 1. Batch service overload (TDD)

- [x] 1.1 RED: extend the dict lookup tests (new `DictBatchMapTests` mirroring
      `AuthDictItemsLookupTests`' harness) asserting `listEnabledItemsByCaIds([1004, 1006, 1031])`
      returns a map keyed by catalog id with `sort`-ascending slim items, omits unknown/disabled
      catalogs, dedupes repeated ids, and returns empty for null/empty input
- [x] 1.2 GREEN: add `Map<Integer, List<DictItemDto>> listEnabledItemsByCaIds()` to
      `DictDetailManageService` (absent-key semantics javadoc) and implement in
      `DictDetailManageServiceImpl` over standard wrapper `list()` calls (user corrections
      2026-12-03: GET no-param, no custom SQL, no DTO)

## 2. Batch endpoint

- [x] 2.1 GET contract (user corrections 2026-12-03): no DTO (the draft `DictMapRequest` was
      removed), `@GetMapping("/map")` calling the no-arg overload verbatim (authenticated-only,
      no permission string)
- [x] 2.3 Controller-level test coverage in the same test class: GET `/map` round trip
      (multi-catalog data, absent-key degradation, empty-body → `{}`), unauthenticated rejection

## 3. Verify

- [x] 3.1 `./mvnw -pl lumen-system -am test -q` green (log to file, report exit code + counts)
- [x] 3.2 Real-endpoint check against the dev backend (GET /map, user-verified 2026-12-03)
      - re-verified once more after the GET contract change
