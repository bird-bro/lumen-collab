---
verify:
  change: endo-report-station-web
  date: 2026-12-29
  overall: PASS
  stacks:
    lumen-web:
      L1: PASS
      L2: "8/8"
      L3: PASS
---

# Verification: endo-report-station-web

Overall: **PASS**

## Stack Summary

| Stack | L1 Build | L2 Spec | L3 Tests | Log |
|:--|:--|:--|:--|:--|
| lumen-web | PASS | 8/8 | PASS | logs/build-lumen-web.log, logs/test-lumen-web.log |

L3: full Vitest suite with `--cache=false` (the vitest cache-ghost discipline) —
**56 files / 848 tests, 848 passed, exit 0**; `pnpm build` exit 0.

## Scenario Alignment

### `specs/web-report-shell/spec.md`

| Scenario | Status | Evidence |
|:--|:--|:--|
| US report behavior preserved through the shell | IMPLEMENTED | `pages/us/report/*` thin wrappers (default + named exports preserved); the relocated US report suites green in the 848-test run |
| Shared components stay department-neutral | IMPLEMENTED | `report-shell-boundary.test.ts` forbids `us:report:`/`/api/v1/us` + rendered `/us/` route literals; the PM sweep greps found zero hits; headings/exit/rail navigation all config-driven (`bodyHeadings`, `worklistRoute`, `reportRoute` at `report-contracts.ts:387-388`) |

### `specs/web-endo-report/spec.md`

| Scenario | Status | Evidence |
|:--|:--|:--|
| Client targets the ENDO report surface | IMPLEMENTED | `api/endo-reports.ts:163-281` (`/endo/reports/**`, `/endo/captures`, report-templates), same `apiRequest` convention |
| Report route renders the shared workbench with ENDO config | IMPLEMENTED | `pages/endo/report/station.tsx:23-44` (`endo:report:*` tokens, 1033, 内镜所见/内镜诊断 headings); `router.tsx` `/endoscopy/report/:orderId` lazy child; `endo-report-page.test.tsx` |
| The worklist 诊断 action navigates to the report | IMPLEMENTED | `pages/endo/worklist/station.tsx:48-49` (`reportRoute` → `/endoscopy/report/:orderId` + enter state; the stage-B `reportAvailable: false` removed); worklist tests updated |
| One-level statuses resolve on ENDO surfaces | IMPLEMENTED | `utils/dict-items.ts` `REPORT_STATUS_BRIDGES[1033]`: 103301 待诊断 / 103309 已取消 (lines 298, 302) — the complete one-level chain, dormant audit tokens out; `dict-items.test.ts` 1033 assertions |

## Issues

- **Known pre-existing flake** (not a change regression): the `us-registration-page.test.tsx`
  birthdate-backfill case fails intermittently under full-suite parallel load (hit once during
  the rework worker's gates; isolated re-run 123/123 green; the credential run was clean
  848/848). Test-debt candidate: add an explicit wait for the async backfill.
- **Vitest cache ghost**: a stale `node_modules/.vitest` cache produced a phantom
  `menus-page` failure on the worker's worktree (deterministic-looking, gone with
  `--cache=false`; baseline proven green). Verify runs use `--cache=false` hereafter.
- Manual smoke gate: **user-confirmed 2026-12-29** (images display, exit returns to the ENDO
  worklist, report lifecycle walked).

## Notes

- Two rework rounds during verification, both folded in: caption/heading parameterization
  (compare drawer + watermark) and the department-neutral navigation fix
  (`worklistRoute`/`reportRoute`) — each with a boundary-test extension.
- The dev `/profile/captures` proxy rule and the dev `upload.home` absolute pin are dev-tier
  plumbing; the department-file-namespace proposal remains a follow-up ruling.
