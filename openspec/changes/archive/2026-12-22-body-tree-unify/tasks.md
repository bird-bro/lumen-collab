# Tasks

## 1. Dictionary merge (lumen-system)

- [ ] 1.1 Flyway `V73__body_tree_merge.sql` (transactional: group rows → top-level body nodes, bodies re-parent, `group_id` drops, table retires) — verify the new migration test asserts the merged shape, the fresh-install replay and the zero-FK contract stays green
- [ ] 1.2 Group machinery retire: `ExamBodyGroup*` classes delete, `ExamBody.groupId`/insert-update paths drop the field, `GET /list` returns the whole forest (no `groupId` param), delete-refusal on children stays — verify the updated `ExamBodyApiTests`/seed pins (`SettingSchemaSeedTests`: group columns out, body columns updated) are green
- [ ] 1.3 Item-side group refs retire: `ItemVO.groupName`, the item page `groupId` query param, the group-name join, `ExamItemServiceImpl`/`ExamMethodServiceImpl` group deps — verify the item API tests stay green

## 2. Console pages (lumen-web)

- [ ] 2.1 检查部位 page → body tree editor (group column retires; 新建根部位/新建子部位/编辑/删除; 上级部位 tree picker excluding own subtree; keyword prune stays) — verify `exam-body-page.test.tsx` covers the tree editor and the blocked delete
- [ ] 2.2 检查项目 page → tree picker (filter bar drops 部位分组; drawer 检查部位 tree picker, any node selectable) — verify `exam-item-page.test.tsx` covers the picker and the dropped group filter
- [ ] 2.3 报告模板 drawer binding → tree picker (any node; container = descendant coverage); `exam-body-group.ts` client + group types retire — verify `rep-temp-page.test.tsx` covers the tree binding and `setting-api.test.ts` stays green

## Workflow follow-up

- Run the full backend reactor + web suite before `/opsx:verify` (schema pins moved in this change).
