# Tasks

## 1. sev — menu merge migration

- [x] 1.1 Update the pinned seed/menu tests that assert the bodymap menu layout (SchemaTests / menu-family tests) to the new layout: 4 bodymap F rows under 检查部位, no standalone C row; confirm the updated tests FAIL against current DB state (red). Verify: affected test classes run red from IDEA/CLI.
- [x] 1.2 Add `V<next>__body_map_menu_merge.sql` in `lumen-system/src/main/resources/db/migration/`: content-anchored UPDATE of the 3 `setting:bodymap:{create,update,delete}` F rows' `up_id` to the `setting/exam-body/index` C row, INSERT of a new F row 示意图配置 (perms `setting:bodymap:list`, the retiring C row's anchor perm) under the same menu with admin auto-grant, DELETE of the `setting/body-map/index` C row + its role_menu rows, NOT EXISTS guards, `system.` qualification, setval tails. Verify: migration applies on the local test DB and re-runs as a row-count no-op (second apply inserts/updates/deletes nothing).
- [x] 1.3 Run the affected `lumen-system` test classes (seed/menu + InternalPermitAllConfigTests family untouched but adjacent) and confirm green. Verify: test report exit 0, only key lines reported.

## 2. web — merged editor on the 检查部位 page

- [x] 2.1 Write the failing component test first: `exam-body-page.test.tsx` gains scenarios — 示意图 action opens the drawer for the row's body (mocked `@/api/setting-bodymap` at the seam), base-map upload/remove flows, tag create/edit/delete inside the drawer. Verify: new scenarios red.
- [x] 2.2 Implement the merged editor in `src/pages/setting/exam-body/index.tsx`: 示意图 row action (gated `setting:bodymap:list`), 540 drawer carrying base-map upload/replace/移除底图 + tag table, second-level tag drawer (name/palette/click-pick/sort) migrated from the body-map page; parallel-fetch `listBodyMaps(modality)` beside `listExamBodies`. Verify: 2.1 scenarios green, `pnpm build` passes.
- [x] 2.3 Retire the standalone page: delete `src/pages/setting/body-map/`, the `/setting/body-maps` route in `src/router.tsx`, the `setting/body-map/index` mapping in `src/routes/menu-paths.ts`, and `src/test/body-map-page.test.tsx`. Verify: `rg "body-map" src/` returns no page/route hits (API client `setting-bodymap.ts` stays), `pnpm test` affected suites green, `pnpm build` passes.

## 3. Integration verification

- [x] 3.1 Against the local stack (backend 8081 + `pnpm dev`): open 检查部位 → 示意图 on 食管胃十二指肠 → upload a base map, add a tag by clicking the preview, confirm the report workbench sketch renders for a body-carrying order; confirm 设置 sidebar no longer lists 部位示意图配置 after re-login. Verify: observed behavior matches both delta specs' WHEN/THEN; report results with key lines only. (PM verified via the real API path the drawer calls: SM2 login → multipart base-map upload → lesion-tag create → list readback (bodyName 食管胃十二指肠, hasImage true, tags [胃体@50,40]); fresh login dispatch shows no standalone page node and all four setting:bodymap:* perms; drawer interactions covered by exam-body-page.test.tsx; visual sketch confirm on the report page left to the user.)

## 4. UI rework (user rulings 2026-12-30, post-verify iteration)

- [x] 4.1 Rework the editor per user feedback: 编辑部位 drawer gains the 示意图配置 entry (edit state only), the 操作列 示意图 verb retires, the editor becomes a 720 Modal (base-map overlay actions, no header band, no timestamp echo), the tag form goes INLINE (no second drawer) with EIS-parity placement (selected-row click repositions instantly; form-open click stages the pending coordinate). Verify: exam-body-page.test.tsx 19/19, `pnpm build` exit 0.
