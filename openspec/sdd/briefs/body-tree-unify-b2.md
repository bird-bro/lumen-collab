# Brief — body-tree-unify · Batch 2 (frontend, tasks 2.1–2.3)

Change: `openspec/changes/body-tree-unify` · Acceptance bar: its
`specs/web-system-console/spec.md` (the three MODIFIED requirements' scenarios).
Design D2/D3/D4 are binding. Read those two files first — nothing else under
openspec/.

## Task 2.1 — 检查部位 page → body tree editor

- `pages/setting/exam-body/index.tsx`: the LEFT GROUP COLUMN retires; ONE tree
  from `listExamBodies(modality)` covering the whole modality (former groups are
  ordinary top-level nodes); the tool row carries 新建根部位 (+ the 检查类型
  select + the 部位 keyword filter — the prune-to-hits-plus-ancestors behavior
  stays); every node carries 新建子部位 / 编辑 / 删除 (删除 with the delete
  glyph, blocked-delete message surfaced); the 编辑 drawer's 上级部位 becomes a
  TREE picker excluding the edited node's own subtree; the ops chrome stays.
- `exam-body-page.test.tsx`: update to the tree editor (root/child create,
  blocked delete, keyword prune, expanded-by-default forest); the group mocks
  retire.

## Task 2.2 — 检查项目 page → tree picker

- `pages/setting/exam-item/index.tsx`: the filter bar drops the 部位分组 select
  (and the `groupId` query param); the drawer's 部位分组→检查部位 cascade becomes
  ONE 检查部位 TREE picker over the whole forest (any node selectable — former
  group nodes are ordinary containers). The cascade's group state/stale-clear
  logic retires.
- `exam-item-page.test.tsx`: the group filter/cascade mocks and cases retire; a
  tree-picker case lands (any node selectable, the chosen node id rides the
  payload).

## Task 2.3 — 报告模板 drawer binding → tree picker

- `pages/setting/rep-template/index.tsx`: the binding 检查部位 select becomes the
  same tree picker (any node selectable; the 部位分组 select, the
  `dirGroupId` cascade state and the `getExamBody` group-derive retire — the
  node's own name echoes directly from the picker); edit prefill sets the stored
  node id directly.
- `api/exam-body-group.ts` + the `ExamBodyGroup` type + `listBodyGroups` retire;
  `BodyTreeNode` keeps (groupId leaves the type). `setting-api.test.ts` stays
  green; `rep-temp-page.test.tsx` covers the tree binding (bind to a CONTAINER
  node = the coverage case) and the echo.

## HOUSE RULES (binding)

- Run vitest yourself (`pnpm vitest run <files>`) — frontend tests are yours;
  `pnpm build` before reporting. Do NOT touch lumen-sev.
- Comments ≤3 lines, non-obvious facts only, English. Do not modify existing
  component signatures beyond what the brief names; touch NO files outside this
  brief's set; no `git add -A`.

## Commit

Pathspec-isolated over exactly your files, English message:

```
git add <files> && git commit <files> -m "feat(web): body pickers ride the unified body tree"
```

## Report

Write `openspec/sdd/reports/body-tree-unify-b2.md` (<80 lines): what you
implemented, test evidence (files + counts from your vitest runs), files
changed, self-review, concerns. Status: DONE | DONE_WITH_CONCERNS | BLOCKED |
NEEDS_CONTEXT.
