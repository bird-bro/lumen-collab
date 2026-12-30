# Design

## Context

Both pages live in the console-shell grammar (`ConsolePage`/`ConsolePanel`/`ConsoleStationTable`). The body-map page (`src/pages/setting/body-map/index.tsx`, 409 lines) is: modality select → left body tree (antd `Tree`, 340px) → right editor (base-map section + tag `ConsoleStationTable` + 540 tag drawer with click-to-pick coordinate). The 检查部位 page (`src/pages/setting/exam-body/index.tsx`, 480 lines) is: tool row → body tree table (visible-row flattening, actions 170px: 新建子部位/编辑/删除) + 480-wide body drawer. The exam-setting backend seeds menus via content-only anchors (V77 pattern).

## Goals / Non-Goals

- Goals: one edit path per body; retire the duplicate tree; kill the C-under-M menu oddity; keep every permission family and API contract byte-identical.
- Non-Goals: no report-side change (`loadBodyMap`, `SketchPanel`, snapshot pipeline untouched); no API/schema change; no re-styling beyond the drawer move.

## Decisions

- **D1 — The editor is a 720 Modal entered from the 编辑部位 drawer.** (Superseded 2026-12-30 by user rulings — the original 540 row-action drawer + second-level tag drawer retire.) The 操作列 carries NO 示意图 verb; the entry is a 示意图配置 button inside the 编辑部位 drawer (edit state only — a created body has no id). The editor renders as a 720-wide Modal (pathology-dialog family): base-map pane with overlay 移除底图/更换底图 on the image (no header band, no timestamp echo), tag pane with selected-row chrome + INLINE tag form (no second drawer). Coordinate placement is EIS-parity: inline-form-open click stages the pending coordinate; plain selected-row click repositions immediately (full save body — coordX/coordY stay @NotNull, no API change).
- **D2 — State moves, code mostly moves.** The body-map page's per-body editor state (map upload/remove, tag CRUD, coordinate picker) migrates into `exam-body/index.tsx` keyed by the row's body id; `listBodyMaps(modality)` is fetched alongside `listExamBodies` (already parallel in the old page) so tree rows can badge configured bodies without extra requests.
- **D3 — Menu migration is content-anchored, re-runnable.** `V<next>__body_map_menu_merge.sql`: UPDATE the three bodymap F rows (`setting:bodymap:{create,update,delete}`) `up_id` to the C row whose component = `setting/exam-body/index`; INSERT a new F row 示意图配置 (perms `setting:bodymap:list`) under the same 检查部位 menu — the retiring C row carried the `list` perm anchor, and without this row non-admin roles could never be granted the list gate; DELETE the C row whose component = `setting/body-map/index` + its `role_menu` rows, and admin auto-grant the new F row to role 1; re-guard every statement with NOT EXISTS / EXISTS subselects; keep the `system.` qualification and setval tails. Role 1 keeps the whole chain (F role_menu rows untouched + the new row granted).
- **D4 — No status column on the tree table.** Configured-ness is visible the moment the 示意图 drawer opens (and via the existing sketch render on the report); adding a column to the already-4-column tree table buys nothing for the next action.

## Risks / Trade-offs

- Stale browser sessions won't show the re-homed buttons until re-login (menus are login-dispatched) — same hazard the standalone entry had; documented, not code-fixed.
- The exam-body page test may need a new case for the drawer; the retired page test (`body-map-page.test.tsx`) is deleted, not ported wholesale — its scenarios are covered by the page test additions.

## Migration Plan

1. sev: add the migration; run the affected `lumen-system` suites (SchemaTests / seed tests pin the menu layout — they change in the same batch).
2. web: implement the merged page, delete the standalone page + route + mapping + test; run vitest affected suites.
3. Order: sev migration first (it only re-parents buttons — the old page keeps working against the same perms either way), then web.

## Open Questions

(none — shape ruled by the user 2026-12-30: 行操作抽屉)
