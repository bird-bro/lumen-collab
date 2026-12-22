# Design

## Context

- The 部位分组/检查部位 two-concept dictionary caused a real binding mismatch and
  has zero business consumers outside the setting domain (items, templates, MWL
  all anchor to bodies). The template library is NOT anatomy-shaped in reality —
  templates are item-shaped and cross-cutting — so the freeform template tree and
  the archived matching rule (anchor set ∩, `expand-keys`) stay untouched; only
  the DICTIONARY unifies into one pure body tree, and every picker/binding reads
  from it.

## Goals / Non-Goals

**Goals:** one node type (部位) in the dictionary and every picker; binding
granularity freely chosen per folder (container = descendant coverage); the
item/usage surfaces keep their behavior.

**Non-Goals:** deriving the template tree from the body tree; changing the
expand-keys matching rule or the US report panel; retiring the freeform template
folders; touching MWL composition; a group-binding mechanism (the tree makes it
redundant).

## Decisions

- **D1 Merge migration (V73)** — one transactional migration: insert one
  top-level `exam_body` node per `exam_body_group` row (modality/name/sort/enable
  carried; new body ids), re-parent its bodies (`up_id` = the new node id),
  `ALTER TABLE exam_body DROP COLUMN group_id`, then `DROP TABLE exam_body_group`.
  Fresh installs converge (V29 create → V53 seed → V73 merge). Replay-safe shapes
  only; no semicolons in comments.
- **D2 The exam-body list returns the whole forest** — `GET /list` drops the
  `groupId` param; former groups are ordinary top-level nodes. The 检查部位 page
  becomes a single-tree editor (the group column retires; 新建根部位 on the tool
  row; per-node 新建子部位/编辑/删除; 编辑 drawer's 上级部位 becomes a tree picker
  excluding the edited node's own subtree).
- **D3 The 检查项目 page loses the group dimension** — the 部位分组 filter select
  and the drawer's 分组→部位 cascade retire; the drawer's 检查部位 becomes a tree
  picker (any node selectable). `ItemVO.groupName`, the page's `groupId` query
  param and the group-name join retire server-side.
- **D4 The template binding picker becomes the same tree picker** — a folder may
  bind to ANY node: containers cover descendants through the archived ancestor
  hit rule (no group-binding mechanism needed), leaves match exactly. The
  archived `rep_temp.body_id` validation is untouched (container nodes are
  ordinary enabled `exam_body` rows).
- **D5 Group machinery retires** — `ExamBodyGroup` entity/mapper/service/
  controller and the `exam-body-groups` endpoints delete; `listBodyGroups` and
  the `ExamBodyGroup`/`BodyTreeNode.groupId` types retire frontend-side.
  `SettingSchemaSeedTests` pins update same-batch (group columns out, body
  columns updated); the zero-FK contract holds.

## Risks / Trade-offs

- [The merge re-parents every body — a bad mapping is structural] → the mapping is
  mechanical (group → one node, bodies under it), exercised by the migration test
  on both the merged shape and a fresh-install replay; the tree editor can
  re-shape afterwards.
- [Item pages lose the 分组 filter] → the keyword + 检查类型 filters and the tree
  picker cover selection; the group dimension had no reporting consumer.
- [Three console pages rework in one change] → phased task batches (dictionary →
  pickers), backend first; each batch lands with its tests.

## Migration Plan

- V73 is self-contained and replay-converging; deploy-order safe (the old web
  build tolerates the merged forest — the group filter simply finds no groups
  until the new web ships).

## Open Questions

- None.
