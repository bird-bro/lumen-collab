# Coordination: US Template Body Expand

> Cross-stack parent for the report workbench's template tree auto-expanding the
> folders matching the current exam order's 检查部位. EIS parity feature (EIS
> computes `repKbsIds` per opened report); Lumen anchors folders by ID
> (`rep_temp.body_id`), never by name matching.

## Why

The workbench's template tree renders collapsed (rc-tree `defaultExpandAll` is a
mount-time no-op on async data) and every template pick starts from manual folder
opening. Doctors should land with the relevant folders open — the public folders
bound to the order's exam items' body parts.

## Shared Design

- Anchor: nullable `rep_temp.body_id` on PUBLIC folder rows (flag=0, type=1) —
  one folder ↔ one 检查部位 (`exam_body`), optional. No name matching anywhere.
- Hit rule: a folder is HIT when its `body_id` ∈ (the order's exam items'
  `exam_item.body_id` values ∪ their `exam_body.up_id` ancestor body parts) — a
  folder bound to a parent body part covers its descendant parts (EIS walk-up
  parity).
- Expansion: hit folders ∪ their folder-ancestor chain ∪ their immediate child
  folders, computed by the BACKEND; the client only applies the returned keys.
- `GET /api/v1/setting/internal/rep-temps/expand-keys?modality=&itemIds=`
  (lumen-system internal machine read) and
  `GET /api/v1/us/report-templates/expand-keys?orderId=&modality=` (lumen-us;
  resolves the order's exam_items item ids → internal call).
- Fallback (no hit / degraded read): the tree expands TOP-LEVEL folders one
  level (user ruling 2026-12-21); searching auto-expands matching branches;
  personal scope is never anchor-driven (no anchors exist there).
- Admin: the console directory drawer (新建目录/新建子目录/编辑目录) gains an
  optional 检查部位 select (公共 scope only, modality-matched enabled bodies) —
  extends the 2026-11-18 "hierarchy only" ruling with one field; folder rows
  echo the bound body name.

## Decisions

- 2026-12-21: ID anchor over EIS name matching (dict-lookup-by-id-anchor ruling;
  EIS's `rep_kbs_public.name` matching fails silently on renames).
- 2026-12-21: Single nullable `body_id` column, not a folder↔body binding table
  (YAGNI; a table can replace the column additively later).
- 2026-12-21: Backend computes the expansion via a sibling endpoint (no response
  shape change to the existing tree/personal contracts).
- 2026-12-21: No-hit fallback = expand top-level folders one level (user pick).
- Baseline for the future HIS order backfill: unknown HIS exam items resolve by
  auto-enrollment (auto-create the exam_item row) with lazy body binding —
  recorded in the project memory (`his-exam-item-auto-enroll`), NOT built here.

## Change Registry

| Stack | Change | Status | Verify |
|:--|:--|:--|:--|
| backend | `us-template-body-expand-sev` | archived 2026-12-22 | `openspec/changes/archive/2026-12-22-us-template-body-expand-sev/verify.md` |
| frontend | `us-template-body-expand-web` | archived 2026-12-22 | `openspec/changes/archive/2026-12-22-us-template-body-expand-web/verify.md` |
