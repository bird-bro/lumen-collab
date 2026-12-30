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

- **Change name**: body-map-merge-into-exam-body
- **Problem to solve**: The standalone 部位示意图配置 page duplicates the 检查部位 body tree and reads as a stray menu entry — the body-map editor merges into the 检查部位 page as a 示意图 row-action drawer, and the menu seed re-homes its F buttons under the 检查部位 menu.
- **In scope**: 示意图 row action + 540 drawer (base map + tag list) + second-level tag drawer on `exam-body/index.tsx`; delete standalone page/route/mapping/test; `V<next>__body_map_menu_merge.sql` (3 F rows re-parented under 检查部位, a new `setting:bodymap:list` F row inserted as the grantable anchor, C row + role_menu rows retired).
- **Out of scope**: report-side sketch panel / `loadBodyMap` / snapshot pipeline; any `/api/v1/setting/body-maps|lesion-tags` contract change; `exam_body_map`/`exam_body_lesion_tag` schema; sidebar structure beyond this one menu row.

## Approved Behavior

<!-- AI: review and confirm these verification scenarios -->
- `specs/exam-setting/spec.md`
5:### Requirement: Body Map Menu and Perms Seed
19:#### Scenario: Seed applies to a fresh database and re-runs as a no-op
27:#### Scenario: Perm grant path survives the merge
- `specs/web-system-console/spec.md`
5:### Requirement: Body Map Configuration Page
13:### Requirement: Body Map Editor on the Exam Body Page
26:#### Scenario: 示意图 action opens the per-body drawer
32:#### Scenario: Base map removal keeps tags


## Design Constraints

- **Architecture/Decisions**:
- **D1 — Drawer carries the whole editor.** The 示意图 row action opens ONE 540-wide drawer containing base-map upload/preview + tag table; the tag editor opens as a second-level drawer (existing 540 form, mask=false per drawer rulings). Second-level drawer keeps the 540 form family intact instead of cramming upload + form + canvas into one column.
- **D2 — State moves, code mostly moves.** The body-map page's per-body editor state (map upload/remove, tag CRUD, coordinate picker) migrates into `exam-body/index.tsx` keyed by the row's body id; `listBodyMaps(modality)` is fetched alongside `listExamBodies` (already parallel in the old page) so tree rows can badge configured bodies without extra requests.
- **D3 — Menu migration is content-anchored, re-runnable.** `V<next>__body_map_menu_merge.sql`: UPDATE the three bodymap F rows (`setting:bodymap:{create,update,delete}`) `up_id` to the C row whose component = `setting/exam-body/index`; INSERT a new F row 示意图配置 (perms `setting:bodymap:list`) under the same 检查部位 menu — the retiring C row carried the `list` perm anchor, and without this row non-admin roles could never be granted the list gate; DELETE the C row whose component = `setting/body-map/index` + its `role_menu` rows, and admin auto-grant the new F row to role 1; re-guard every statement with NOT EXISTS / EXISTS subselects; keep the `system.` qualification and setval tails. Role 1 keeps the whole chain (F role_menu rows untouched + the new row granted).
- **D4 — No status column on the tree table.** Configured-ness is visible the moment the 示意图 drawer opens (and via the existing sketch render on the report); adding a column to the already-4-column tree table buys nothing for the next action.
- **Technical constraints**: no new API contract, no schema change (menu data only); never-modify rule — compose/extend existing page methods; drawer rulings (540, mask=false, close top-right); backend-first order (sev migration before web rework); test-source fixes ride in the same batch (no red tree across sessions).

## Task Batches

<!-- AI: review task batching; adjust goals/inputs/outputs per batch -->
5:- [ ] 1.1 Update the pinned seed/menu tests that assert the bodymap menu layout (SchemaTests / menu-family tests) to the new layout: 4 bodymap F rows under 检查部位, no standalone C row; confirm the updated tests FAIL against current DB state (red). Verify: affected test classes run red from IDEA/CLI.
6:- [ ] 1.2 Add `V<next>__body_map_menu_merge.sql` in `lumen-system/src/main/resources/db/migration/`: content-anchored UPDATE of the 4 `setting:bodymap:*` F rows' `up_id` to the `setting/exam-body/index` C row, DELETE of the `setting/body-map/index` C row + its role_menu rows, NOT EXISTS guards, `system.` qualification, setval tails. Verify: migration applies on the local test DB and re-runs as a row-count no-op (second apply inserts/updates/deletes nothing).
7:- [ ] 1.3 Run the affected `lumen-system` test classes (seed/menu + InternalPermitAllConfigTests family untouched but adjacent) and confirm green. Verify: test report exit 0, only key lines reported.
11:- [ ] 2.1 Write the failing component test first: `exam-body-page.test.tsx` gains scenarios — 示意图 action opens the drawer for the row's body (mocked `@/api/setting-bodymap` at the seam), base-map upload/remove flows, tag create/edit/delete inside the drawer. Verify: new scenarios red.
12:- [ ] 2.2 Implement the merged editor in `src/pages/setting/exam-body/index.tsx`: 示意图 row action (gated `setting:bodymap:list`), 540 drawer carrying base-map upload/replace/移除底图 + tag table, second-level tag drawer (name/palette/click-pick/sort) migrated from the body-map page; parallel-fetch `listBodyMaps(modality)` beside `listExamBodies`. Verify: 2.1 scenarios green, `pnpm build` passes.
13:- [ ] 2.3 Retire the standalone page: delete `src/pages/setting/body-map/`, the `/setting/body-maps` route in `src/router.tsx`, the `setting/body-map/index` mapping in `src/routes/menu-paths.ts`, and `src/test/body-map-page.test.tsx`. Verify: `rg "body-map" src/` returns no page/route hits (API client `setting-bodymap.ts` stays), `pnpm test` affected suites green, `pnpm build` passes.
17:- [ ] 3.1 Against the local stack (backend 8081 + `pnpm dev`): open 检查部位 → 示意图 on 食管胃十二指肠 → upload a base map, add a tag by clicking the preview, confirm the report workbench sketch renders for a body-carrying order; confirm 设置 sidebar no longer lists 部位示意图配置 after re-login. Verify: observed behavior matches both delta specs' WHEN/THEN; report results with key lines only.

## Test Obligations

<!-- AI: identify behaviors requiring failing-test-first from scenarios above -->
- **Behaviors requiring failing-test-first**: 1.1 menu-layout pin tests (red before the migration lands); 2.1 drawer scenarios in `exam-body-page.test.tsx` (red before 2.2).
- **Required edge cases**: 移除底图 keeps tags (drawer list intact + report sketch stops rendering); migration re-runs as row-count no-op; tag save without the matching perm surfaces the refusal as a form error (existing behavior, keep green).
- **Regression-sensitive areas**: menu seed/layout tests (V77 assertions rewritten in the same batch); report sketch rendering for body-carrying orders unchanged; `setting:bodymap:*` grant path for non-admin roles.

## Execution Mode

- **Mode**: `SDD`
- **Selection rationale**: 7 tasks across two modules (sev migration + web page rework) — outside the Inline/Batch Inline envelope; matches the PM dispatch pattern (backend batch first, then web batch; 3.1 integration check by the PM).

## Verification Dimensions

| Dimension | Status | Findings |
|:--|:--|:--|
| Completeness | Pending | - |
| Correctness | Pending | - |
| Coherence | Pending | - |

**Overall**: Pending

## Review Gates

- **Mandatory review points**: 
- **Blocking categories**: 

## Escalation Rules

- **When to rewind to proposing**: new scope appears; key design assumption wrong; interfaces change materially
- **When NOT to continue**: contract intent lock no longer matches proposal scope
