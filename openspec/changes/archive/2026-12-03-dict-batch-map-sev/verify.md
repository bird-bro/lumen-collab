---
verify:
  change: dict-batch-map-sev
  date: 2026-12-03
  overall: PASS
  stacks:
    lumen-sev:
      L1: PASS
      L2: "4/4"
      L3: PASS
---

# Verification: dict-batch-map-sev

## Stacks

### lumen-sev

| Layer | Status | Detail |
|:---|:---|:---|
| L1 build | PASS | user IDEA build (user ruling 2026-12-03: CLI mvnw compile is user-side); the running artifact serves `GET /detail/map` live — browser-confirmed by the user (sibling change task 6.2) |
| L2 spec | 4/4 | all scenarios IMPLEMENTED (see alignment) |
| L3 tests | PASS | `./mvnw -pl lumen-system -am test -q`; exit=0; logs/test-lumen-system.log — 71 suites, 357 tests, 0 failures |

## Scenario alignment

### Delta: api — Requirement: Dict Items Batch Map (4/4)

| Scenario | Status | Evidence |
|:---|:---|:---|
| Every live catalog resolved in one call | IMPLEMENTED | `DictDetailController.java:128-131` (`@GetMapping("/map")`, no params); `DictDetailManageServiceImpl.java:154-177` (live-gate + enabled details, `ORDER BY ca_id, sort, id`, grouped); test `DictBatchMapTests.batchMapResolvesTheWholeLiveRegistry` (seeded keys 1004/1006/1031, exact 1031 six with bridge tags, gender pair, id-type presence) |
| Catalog without enabled details is absent, not an error | IMPLEMENTED | live-gate id set + zero-row grouping skip (`DictDetailManageServiceImpl.java:160-176`); test `DictBatchMapTests.catalogsWithoutEnabledDetailsAreAbsentFromTheMap` (live fixture present; zero-rows + disabled-catalog fixtures absent) |
| Batch lookup requires authentication but no permission string | IMPLEMENTED | `DictDetailController.java:129` (`@PreAuthorize("isAuthenticated()")` overrides the class page gate); test `DictBatchMapTests.batchLookupNeedsNoPermissionStringButRejectsAnonymous` (perm-less principal 200; anonymous envelope 203) |
| Single-catalog lookups stay live | IMPLEMENTED | `DictDetailController.java:114-118` (`items-by-id/{catalId}` untouched); test `DictBatchMapTests.singleCatalogLookupsStayLive` |

## Issues

- Verify-time fix (disclosed; one line, re-tested): the first L3 run failed `batchMapResolvesTheWholeLiveRegistry` — the shared test DB's catalog 1004 rows all carry `sort = 0`, so the tie order was heap-dependent (`ORDER BY ca_id, sort` alone is nondeterministic under ties; the frontend's option order would flicker across sessions). Added `id` as the final tie-breaker in the batch detail query — still contract-compliant ("sort ascending"), now deterministic. Full suite re-run green (357/357).
- Validation WARNING (cosmetic): the ADDED requirement text exceeds 500 chars — sibling-style; not a behavior risk.
