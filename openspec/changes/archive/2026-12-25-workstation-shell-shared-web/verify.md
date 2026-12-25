<!--
  Written by the verify step. This is the archive credential. Archive parses `overall`.
  Do not hand-edit; re-run verify to refresh. Keep it compact: no raw logs or source excerpts.
-->
---
verify:
  change: workstation-shell-shared-web
  date: 2026-12-25
  overall: PASS
  stacks:
    lumen-web:
      L1: PASS
      L2: "8/8"
      L3: PASS
---

# Verification: workstation-shell-shared-web

Overall: **PASS**

## Stack Summary

| Stack | L1 Build | L2 Spec | L3 Tests | Log |
|:--|:--|:--|:--|:--|
| lumen-web | PASS | 8/8 | PASS (819/819) | logs/build-lumen-web.log · logs/test-lumen-web.log |

## Scenario Alignment

| Scenario | Status | Evidence |
|:--|:--|:--|
| US registration mounts by configuration | IMPLEMENTED | src/router.tsx:51 (lazy import unchanged) → pages/us/registration/index.tsx:1-2 (thin wrapper) → station.tsx config (savedSearchPageKey:177, dict ids:188-193) |
| Shared shell stays station-neutral | IMPLEMENTED | src/test/station-shell-boundary.test.ts:42-49 (per-item string/dict assertions, green 4/4) + coordinator independent scan clean |
| US extension renders through its own slot | IMPLEMENTED | src/components/station/station-config.tsx:253 (extension slot config); US wrapper supplies pregnancy/HIS renders; us-registration-page tests green |
| No extension renders no fields | IMPLEMENTED | station-config.tsx:253,273 — slot is optional (`extension?`); shared sources carry zero department fields (boundary test 4:50-55) |
| US work list mounts by configuration | IMPLEMENTED | src/router.tsx:52 → pages/us/worklist/index.tsx:1-2 → station.tsx:77 (savedSearchPageKey) + US report-status bridge via config |
| Shared work list stays station-neutral | IMPLEMENTED | station-shell-boundary.test.ts per-item dict-id assertions (1031/1032/1004/1006/1023/1002) green |
| Existing route tests keep importing wrappers | IMPLEMENTED | index.tsx re-exports default + UsOrderView type (registration:1-2, worklist:1-2); full suite green (us-registration-page, us-worklist-page tests) |
| Route keys remain stable | IMPLEMENTED | src/router.tsx:51-52,131-132 — same lazy imports and route paths as pre-extraction |

## Issues

- (none)

## Notes

- Fix round (follow-up ctx_2ba23092d476) hardened the boundary test to per-item assertions
  after the coordinator's independent scan caught a toothless `arrayContaining` form plus two
  leaked literals (saved-search page key, dict id 1002) — both relocated to US wrapper config
  (commit 8085dac).
- Two transient vitest flakes in the first full run passed isolated reruns (17/17, 123/123)
  before the final green full rerun; recorded in the apply-round evidence.
