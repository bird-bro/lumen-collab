---
verify:
  change: us-rail-chip-bounded-width
  date: 2026-11-30
  overall: PASS
  stacks:
    lumen-web:
      L1: PASS
      L2: "3/3"
      L3: PASS
---

# Verification: us-rail-chip-bounded-width

Overall: **PASS**

## Stack Summary

| Stack | L1 Build | L2 Spec | L3 Tests | Log |
|:--|:--|:--|:--|:--|
| lumen-web | PASS | 3/3 | PASS | logs/build-lumen-web.log · logs/test-lumen-web-rerun.log |

## Scenario Alignment

| Scenario | Status | Evidence |
|:--|:--|:--|
| The rail caps at the chip line width on a large monitor | IMPLEMENTED | `lumen-web/src/pages/us/registration/index.tsx:104` (`RAIL_MAX_WIDTH_WIDE = 780`) + `:1682` (compact ternary) + `:352` (matchMedia initializer) + test `us-registration-page.test.tsx:3406` |
| The rail keeps the legacy cap on narrower viewports | IMPLEMENTED | `index.tsx:105` (`RAIL_MAX_WIDTH_DEFAULT = 480`) + `:1681` (floor 400) + test `:3398` |
| The cap follows a live viewport change | IMPLEMENTED | `index.tsx:352-356` (useState initializer + `addEventListener('change')` subscription) + test `:3414` (stubbed flip 480↔780 without remount) |

All three scenarios are frontend concerns — evidence cites frontend implementation and
frontend tests only (cross-domain rule honored).

## Issues

- (non-blocking) L3 first run 588/590: two load-order flakes (a birthdate-backfill case
  and an exam-body delete case) — both PASSED on isolated reruns and the FULL rerun went
  590/590 green (logs/test-lumen-web-rerun.log, exit=0). Matches the known
  vitest full-run flake family; no product regression.
- (non-blocking) `openspec validate` WARNING: the ADDED requirement text exceeds 500
  characters (stylistic; the bounds arithmetic lives in the prose by design).

## Next

- PASS -> archive us-rail-chip-bounded-width.
