# Brief — body-tree-unify · Batch 1 (backend, tasks 1.1–1.3)

Change: `openspec/changes/body-tree-unify` · Acceptance bar: its `specs/exam-setting/spec.md`
(REMOVED ×2 + ADDED "Body Endpoints" + MODIFIED "Exam Body Columns" — all scenarios) and
design D1/D2/D3/D5. Read those two files first — nothing else under openspec/.

## Task 1.1 (RED→GREEN) — V73 merge migration

- New `lumen-sev/lumen-system/src/main/resources/db/migration/V73__body_tree_merge.sql`,
  ONE transactional merge (design D1):
  1. insert one top-level `exam_body` node per non-deleted `exam_body_group` row
     (modality/name/sort/enable carried, `up_id` NULL, `code`/`device_body_part` NULL);
  2. re-parent each body (`up_id` = its group's new node id) via the
     per-modality-unique group name join; bodies of DELETED groups stay top-level
     (`up_id` NULL);
  3. `ALTER TABLE system.exam_body DROP COLUMN IF EXISTS group_id;`
  4. `DROP TABLE IF EXISTS system.exam_body_group;`
  Each statement individually replay-guarded (IF NOT EXISTS / WHERE NOT EXISTS);
  NO DO-blocks (the migration test strips comments then splits on `;` — internal
  semicolons would shatter it). No semicolons in comment text.
- **Migration test DEVIATION (binding — read carefully):** this migration DROPS a
  column and a table, so verbatim double-replay (the V71 pattern) is impossible.
  The new `BodyTreeMergeMigrationTests` asserts the POST-BOOT merged shape only:
  former groups exist as top-level `exam_body` nodes with their bodies nested
  beneath, `group_id` gone, the table gone, zero physical FKs (the setting
  zero-FK contract). Fresh-install convergence is proven by the Flyway sequence
  itself (V29 → V53 → V73) on the test database — state that in the report
  instead of a replay assertion.

## Task 1.2 — group machinery retire

- Delete `ExamBodyGroup` entity, `ExamBodyGroupMapper`, `ExamBodyGroupService` +
  impl, `ExamBodyGroupController` (and its API test class).
- `ExamBody`: drop `groupId` from the entity and the create/update paths; the
  list endpoint drops the `groupId` param and returns the WHOLE forest; the
  delete-refusal on child bodies stays. RepTempServiceImpl's
  `examBodyGroupService.requireModality(...)` guard relocates (ExamBodyService
  or a dict-based check — pick the smallest seam).
- `SettingSchemaSeedTests`: GROUP_COLUMNS + the `exam_body_group` assertion row
  delete; BODY_COLUMNS drops `group_id`; the `exam_body.group_id` NOT NULL
  assertion deletes; zero-FK loop drops the table entry.
- `ExamBodyApiTests` updated for the forest list + no-group shapes.

## Task 1.3 — item-side group refs retire

- `ItemVO.groupName` + the group-name join retire; the item page query's
  `groupId` param retires; `ExamItemServiceImpl` / `ExamMethodServiceImpl` group
  deps delete. Item API tests updated.

## HOUSE RULES (binding)

- **Never run mvnw / backend tests yourself.** The user runs them in IDEA; the
  coordinator runs the verify suite. Record each new/changed test class +
  expected outcome. Do not fabricate run results.
- Comments ≤3 lines, non-obvious facts only, English. `@author birdbro` in every
  NEW class header. Do not modify existing public method signatures (retire or
  additive only). Touch NO files outside this brief's set. No `git add -A`.

## Commit

Pathspec-isolated over exactly your files, English message:

```
git add <files> && git commit <files> -m "feat(setting): the body dictionary unifies into one pure tree"
```

## Report

Write `openspec/sdd/reports/body-tree-unify-b1.md` (<80 lines): what you
implemented, test-first evidence (class names + expected RED statements), files
changed, self-review, concerns. Status: DONE | DONE_WITH_CONCERNS | BLOCKED |
NEEDS_CONTEXT.
