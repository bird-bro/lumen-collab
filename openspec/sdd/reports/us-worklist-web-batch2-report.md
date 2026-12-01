# Batch 2 Report — us-worklist-web (route registration + mapping + /us/diagnosis placeholder)

Status: DONE (tasks 2.1 + 2.2). No commit made (coordinator commits per batch).

## TDD evidence
- RED: appended the mapping test case first; run failed with exactly the new
  case failing — `src/test/menu-paths.test.ts (12 tests | 1 failed)`, suite
  `1 failed | 607 passed (608)`, exit 1 (log /tmp/us-worklist-batch2-red.log).
- GREEN: after the mapping landed — menu-paths.test.ts `12 passed (12)`, exit 0
  (log /tmp/us-worklist-batch2-menu.log).
- Appended test name: `maps the V58 诊断列表 leaf to its registered route (us-worklist-web task 2.1)`
  — inside the existing `resolveMenuRoute` describe block; append-only, no
  existing assertion modified.

## Full-suite note (pre-existing flake, not this batch)
- `pnpm test -- menu-paths` runs the suite unscoped (37 files), so both runs
  executed everything. The GREEN full run surfaced 2 failures in OTHER files:
  exam-body-page tooltip duplication (the known vitest-popconfirm full-run
  flake family) and us-registration "MATCHED identity backfills" (timing
  sensitive). Isolated rerun of both files: `2 passed (2)`, `127 passed (127)`,
  exit 0. Neither page imports menu-paths/router; unrelated to this batch.

## Build
- `pnpm build` exit 0 (`✓ built in 2.06s`; log /tmp/us-worklist-batch2-build.log).

## Files changed (exactly the three allowed)
- `lumen-web/src/routes/menu-paths.ts` — CONSOLE_ROUTE_BY_COMPONENT gains
  `'us/worklist/index': '/us/worklist'`; the new comment block points at the
  V58 seed. Component key verified verbatim against
  `lumen-sev/lumen-us/src/main/resources/db/migration/V58__us_worklist_menu_seed.sql`
  (seeded 'C' page 诊断列表, relative path `worklist`, component
  `us/worklist/index`, perms `us:order:list`).
- `lumen-web/src/router.tsx` — `UsWorklistPage = lazy(() => import('@/pages/us/worklist'))`
  (Batch 3 page exists and default-exports `UsWorklistPage`, so the import
  typechecks) + route `{ path: 'us/worklist', element: <UsWorklistPage /> }`
  + the inline `/us/diagnosis` placeholder using the already-imported antd
  `Result` (status="info", title/subTitle per the brief) — no new file
  (design decision 4).
- `lumen-web/src/test/menu-paths.test.ts` — one appended `it(...)` case only.

## Anchors
- The working tree moved since the brief was written; anchors were re-located
  by content. The precedent lines still sit at the brief's coordinates:
  lazy import (router.tsx), `{ path: 'us/registration', ... }`, and the
  menu-paths.ts US-station comment block (L43-45).
- `src/test/workstations.test.ts` makes no exhaustive
  CONSOLE_ROUTE_BY_COMPONENT assertion (it exercises `activeStationForPath`
  with absolute paths), so no second test file needed touching.

## Not committed
- `WorkstationChip.tsx` and `pages/us/registration/index.tsx` carry pre-existing
  parallel-work modifications in the shared tree — untouched by this batch.
