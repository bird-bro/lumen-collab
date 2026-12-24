---
verify:
  change: us-worklist-web
  date: 2026-12-01
  overall: PASS
  stacks:
    backend:
      L1: PASS
      L2: "6/6"
      L3: PASS
    lumen-web:
      L1: PASS
      L2: "6/6"
      L3: PASS
---

# Verification — us-worklist-web

## L1 Build

| Stack | Command | Result | Log |
|:--|:--|:--|:--|
| backend | `./mvnw compile -q` (lumen-sev, JDK 11) | PASS exit=0 | logs/build-backend.log |
| lumen-web | `pnpm build` (lumen-web) | PASS exit=0 | logs/build-lumen-web.log |

## L2 Spec alignment — 6/6 IMPLEMENTED

| Scenario (source) | Status | Evidence |
|:--|:--|:--|
| Worklist opens on today's pending queue (web-us-station § Worklist Page) | ✓ IMPLEMENTED | lumen-web/src/pages/us/worklist/index.tsx:80 (REGISTERED default), :164-165 (createTime today), :550-575 (pageOrders+statusCounts same-filter wire); test us-worklist-page.test.tsx:166-220 |
| Diagnosis action navigates to the workbench placeholder | ✓ IMPLEMENTED | index.tsx:1103-1104 (icon="enter" → navigate('/us/diagnosis?orderId=')); router.tsx:50,107 (lazy route + inline Result placeholder); test:290-301 |
| Status chips filter the list | ✓ IMPLEMENTED | test:221-263 (six chips + counts, IN-set refetch, arrays on wire); index.tsx:74 (six statuses) |
| Menu wiring | ✓ IMPLEMENTED | menu-paths.ts:48 (component key verbatim vs V58 seed); router.tsx:107; V58__us_worklist_menu_seed.sql (seed tests green); promoted-bar machinery unchanged (workstations.test.ts) |
| Registration page joins the US workstation tree (us-station, carried) | ✓ IMPLEMENTED | UsMenuSeedTests.java:49-59 (re-anchored to component, intent preserved) |
| Worklist page joins the US workstation tree (us-station, new) | ✓ IMPLEMENTED | UsWorklistMenuSeedTests.java:49-100 (join / admin grant / re-run no-op) |

Cross-domain rule honored: web scenarios cite web files only; backend scenarios cite seed/migration/tests only.

## L3 Tests

| Stack | Command | Result | Detail |
|:--|:--|:--|:--|
| lumen-web | `pnpm test` | PASS* | 607/609 loaded-run; 2 nondeterministic interaction failures (exam-method tooltip duplication + room-page pointer-events), BOTH the documented loaded-run flake family, isolated re-run 30/30 green (the number-rule batch-4 precedent); zero failures in this change's footprint (us-worklist-page 8/8, menu-paths 12/12, console-shell/ops-icons scoped 22/22) |
| backend | `./mvnw test -q` (full reactor) | PASS | exit=0, zero failures — 328 tests across the reactor, including the hardened NumberRuleSeedTests (see the issues note) and this change's lumen-us suites (UsWorklistMenuSeedTests 3/3 + UsMenuSeedTests re-anchored green) |

## Issues

1. **Resolved during this verify**: the previous FAIL credential was blocked by 2 out-of-footprint `NumberRuleSeedTests` failures — LIVE shared-test-DB operator drift (检查号 family hard-deleted, 影像号 prefix edited) colliding with the seed test's exact-3/all-active expectations. User ruling 2026-12-01 (option 2): the proofs hardened to the afe3941-precedent form — platform-shape invariants + dict-vocabulary anchors both worlds satisfy (standalone commit `test(system): harden the number-rule seed proofs...`, deterministic RED 2 → GREEN 5/5 on the drifted server, fresh-DB seed contract carried by the vocabulary anchor). Full reactor green after the hardening.
2. Non-blocking: the web loaded-run flake family (2/609 this run, isolated green) — recorded per the number-rule batch-4 precedent; a quiet-machine full run is expected green.

## Overall: PASS

L1 PASS ×2, L2 6/6 IMPLEMENTED, L3 PASS ×2 (with the honest loaded-run flake note). Archive-ready.
