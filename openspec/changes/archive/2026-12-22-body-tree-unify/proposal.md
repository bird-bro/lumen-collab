# Proposal: body-tree-unify

## Why

The 部位分组 / 检查部位 two-concept dictionary caused a real binding failure (a
folder was bound to 浅表其他 instead of 甲状腺及颈部淋巴结 — the names look alike
but the entities differ), and the group layer has zero business consumers (items,
templates, MWL all anchor to bodies only). The template library's organization is
NOT anatomy-shaped in reality — templates are item-shaped and cross-cutting — so
the freeform template tree stays; what unifies is the DICTIONARY: one pure body
tree, and every picker/binding target reads from that single tree.

## What Changes

- lumen-system exam-setting domain:
  - Flyway merge migration: each `exam_body_group` row becomes a top-level
    `exam_body` node; bodies re-parent (`group_id` → `up_id`); `group_id` drops;
    `exam_body_group` retires. Fresh installs converge (V29/V53 seed → merge).
  - `ExamBodyGroup*` entity/mapper/service/controller retire; the exam-bodies list
    endpoint drops the `groupId` param and returns the whole forest.
  - Item cleanup: `ItemVO.groupName` and the item page's 部位分组 filter retire.
- lumen-web:
  - 检查部位 page becomes a body TREE editor (the left group column retires;
    新建根部位/新建子部位/编辑/删除 over one forest; keyword prune stays).
  - 检查项目 page: the 部位分组 filter select and the drawer's 分组→部位 cascade
    become a TREE picker (any node selectable).
  - The report-template directory drawer's binding picker becomes the same tree
    picker — a folder may bind to ANY node: a container covers its descendants
    (the ancestor hit rule), a leaf matches exactly.
- Matching/expand-keys: UNCHANGED (the archived anchor-set rule already covers
  container bindings via ancestors).

## Capabilities

### New Capabilities

(none — all deltas land in existing capabilities)

### Modified Capabilities

- `exam-setting`: the body-group registry retires (columns + endpoints REMOVED);
  the body columns become the pure up_id tree; the body endpoints re-home under a
  body-only requirement.
- `web-system-console`: the 检查部位 page becomes a tree editor; the 检查项目 page
  drops the group filter/cascade for a tree picker; the template drawer's binding
  picker becomes the same tree picker.

## Impact

- Modules: lumen-system (migration, entity/mapper/service/controller cleanup,
  seed-test pins), lumen-web (three console pages, api clients, tests).
- No change to expand-keys, the US report surface, or MWL composition.
- The binding burden drops to "once per folder, any granularity" — the
  浅表其他-vs-甲状腺及颈部淋巴结 mismatch class becomes unrepresentable (one tree,
  one node type).
