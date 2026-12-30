# Proposal

## Why

部位示意图配置 is a standalone console page whose entire left panel duplicates the 检查部位 page's body tree (same `listExamBodies(modality)` forest, same modality switcher) — the operator selects a body twice to reach per-body config that is an extension of the body row itself (`exam_body_map.body_id` / `exam_body_lesion_tag.body_id`). It also renders as a label-less single item directly under the 设置 L1 (a C page under an M directory), which reads as a stray entry — the user could not find it at all.

## What Changes

- The 检查部位 page gains a 示意图 row action opening a drawer that carries the full body-map editor for that body: base-map upload/replace/移除底图 (soft-delete, tags stay) + the lesion-tag list with create/edit/delete.
- The lesion-tag editor (name, BLUE/GREEN/AMBER palette, click-to-pick coordinate on the base-map preview) moves into that drawer unchanged in mechanics.
- The standalone 部位示意图配置 page retires: page component, route `/setting/body-maps`, menu-paths mapping, and its page test are removed.
- Backend: one Flyway migration re-homes the four `setting:bodymap:*` F buttons under the 检查部位 menu (`setting/exam-body/index`) and retires the 部位示意图配置 C row (+ its role_menu rows). Perm strings, the `/api/v1/setting/body-maps|lesion-tags` contract, and `exam_body_map`/`exam_body_lesion_tag` schemas are untouched — no new API contract, no schema change.
- The 报告台 consumer (`loadBodyMap`) and the report-side sketch panel are NOT touched.

## Capabilities

### New Capabilities

(none)

### Modified Capabilities

- `web-system-console`: the Body Map Configuration Page requirement (standalone page + tree-selection scenario) is replaced by the merged editor on the Exam Body Page; the Lesion Tag Editor requirement's context moves from the standalone page into the 示意图 drawer (mechanics unchanged).
- `exam-setting`: the Body Map Menu and Perms Seed requirement changes menu layout — F buttons re-parent under the 检查部位 menu, the standalone C row retires; seed discipline (content-only anchors, admin auto-grant, re-run no-op) stays.

## Impact

- **web** `lumen-web/`: `src/pages/setting/exam-body/index.tsx` (add 示意图 action + drawer, reuse the tag-editor pieces from the retired page), delete `src/pages/setting/body-map/` + `src/test/body-map-page.test.tsx`, `src/router.tsx` (drop route), `src/routes/menu-paths.ts` (drop mapping).
- **sev** `lumen-sev/lumen-system/`: one new Flyway migration `V<next>__body_map_menu_merge.sql` (menu re-parent + C-row retirement + role_menu cleanup + setval tails).
- **No change**: `src/api/setting-bodymap.ts`, backend controllers/services/mappers, `exam_body_map` / `exam_body_lesion_tag` DDL, report sketch panel, `loadBodyMap`.
