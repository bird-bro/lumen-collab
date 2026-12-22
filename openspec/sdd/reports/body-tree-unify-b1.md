# Report — body-tree-unify · Batch 1 (backend, tasks 1.1–1.3)

Status: DONE_WITH_CONCERNS (concerns are deploy-order + two binding-decision notes, no blockers)

## What I implemented

- **Task 1.1 — V73 merge migration** (`V73__body_tree_merge.sql`, 5 statements, no
  DO-blocks, comments semicolon-free):
  1. INSERT one top-level node per non-deleted `exam_body_group` row
     (modality/name/sort/enable carried; `up_id` NULL; `device_body_part` omitted→NULL).
     The node's `group_id` = its group's id — REQUIRED pre-drop (the column is NOT NULL)
     and it doubles as the re-parent key. Replay guard: `WHERE NOT EXISTS` on the
     `code = '__v73_group_node__'` marker (a sentinel no real body carries — the naive
     "top-level body with the group's name" guard would false-positive on the SEED
     itself: DR group 1202 胸部 vs DR body 1031 胸部).
  2. Re-parent EVERY body of each group (`up_id` = node id, flatten) joined via the
     node marker + `group_id` — deliberately NOT the brief's "per-modality-unique group
     name join": a name join cross-matches deleted/live same-name pairs the live-only
     partial unique index permits, wrongly re-parenting deleted-group bodies. The
     binding requirement ("up_id = its group's new node id") is met exactly.
  3. Marker cleared (`code` = NULL → nodes end with the brief's NULL code).
  4. `ALTER TABLE ... DROP COLUMN IF EXISTS group_id` (its index dies with it).
  5. `DROP TABLE IF EXISTS exam_body_group`.
  Bodies of DELETED groups: no node exists → untouched (top-level stay top-level,
  nested stay under their parent body — structure-preserving reading of the brief).
- **Task 1.2 — group machinery retired**: deleted `ExamBodyGroup` entity/mapper/
  service/impl/controller + the now-dead `BodyGroupCreate/UpdateRequest` DTOs (their
  only consumers). `ExamBody` lost `groupId`; create/update validate modality + a
  same-modality parent (`requireParentInModality`); `GET /list` returns the WHOLE
  forest, `groupId` param retired (an unknown groupId value is now IGNORED — pinned
  behaviorally). Delete refusals unchanged. `requireModality` relocated to
  `ExamBodyService` (impl via `DictModalityMapper`) — the smallest seam: RepTemp
  already autowires `ExamBodyService`; Item swaps its dead dep for it; Method takes it
  in the constructor it must change anyway. `SettingSchemaSeedTests` pins updated
  (GROUP_COLUMNS + group row + `group_id` NOT NULL assert + zero-FK table entry +
  group live-name index refs deleted).
- **Task 1.3 — item-side group refs retired**: `ItemVO.groupName` + the group-name
  assembly delete; `ItemPageQuery.groupId` retires; `ExamItemServiceImpl` /
  `ExamMethodServiceImpl` group deps delete. Item API tests updated.

## Test-first evidence (no runs fabricated — user/coordinator executes)

New/changed tests + expected RED against pre-change code:
- `BodyTreeMergeMigrationTests` (new): groupRegistryRetires… / formerGroupsLive… /
  everySeededBodyNests… — RED: the shared DB still carries the table+column and
  seeded body 1011 has `up_id` NULL. Also pins node code NULL (marker cleared) and
  zero FKs on `exam_body`.
- `SettingSchemaSeedTests`: BODY_COLUMNS without `group_id` → RED (extras-count
  mismatch); table/column absences → RED; `migrationReExecutionIsARowCountNoOp`
  DELETED (V54 precedent recorded in ExamCatalogDemoSeedTests' javadoc: replaying a
  superseded ledger row resurrects dropped objects and poisons the shared schema —
  V29 replay post-V73 resurrects the group table).
- `AuthExamBodyApiTests` (rewritten): payloads without `groupId` → RED (old
  `@NotNull groupId` rejects); `&groupId=99999999` still returning the forest → RED
  (old code filters to empty); groupName-free item/page assertions analogous.
- `AuthExamItemApiTests` (rewritten): `groupName` MISSING-node pin → RED (old VO
  carries it); the retired group-filter test became
  `pageResolvesDisplayNamesServerSideWithoutTheGroupDimension` (keyword-scoped).
- `ExamCatalogDemoSeedTests`: 23-group assertion reworked to "23 distinct top-level
  merged parents of the seeded bodies (ids 1011-1044)" → RED on the old shape
  (up_id NULL ⇒ count 0); the dangle-free group JOIN became a parent-resolve JOIN.
- Knock-on fixture reworks (suite would fail to compile/run otherwise):
  `AuthExamItemInternalApiTests`, `AuthExamItemTransactionTests`,
  `RepTempBodyAnchorApiTests`, `RepTempExpandKeysInternalApiTests` (group fixtures →
  direct body creates), `AuthExamBodyPermPinTests` (group controller pins deleted),
  `SettingIntegrationTestBase` (sweep's `DELETE FROM system.exam_body_group` removed —
  the table drop would error every suite's @AfterAll; `EXAM_GROUP_NAME_PREFIXES`
  retired).
- Fresh-install convergence: proven by the Flyway ledger itself (V29 → V53 → V73) on
  the test DB — the context boot applies the full sequence (stated per the brief's
  binding deviation; no replay assertion written).

## Files changed (33, commit 782e7ca, pathspec-isolated)

New: `V73__body_tree_merge.sql`, `BodyTreeMergeMigrationTests.java`. Deleted: 7 group
machinery files. Modified main: ExamBodyController, ExamItemController, BodyCreate/Update
Request, BodyTreeNode, ItemPageQuery, ItemVO, ExamBody, ExamBodyService, ExamItemService,
ExamBodyServiceImpl, ExamItemServiceImpl, ExamMethodServiceImpl, RepTempServiceImpl.
Modified tests: the 8 listed above + SettingSchemaSeedTests + SettingIntegrationTestBase.
All under `/Users/birdbro/work/02-birdBro/00-github/lumenCollab/lumen-sev/lumen-system/src/`.

## Self-review findings

- Verified: zero dangling refs to the retired classes repo-wide (remaining "group"
  matches are intentional retirement pins/javadoc); V73 comment-strip + `;`-split
  yields exactly 5 statements; no US-surface or expand-keys files touched; no mvnw/DB
  commands run.
- Batch-2 contract notes: `/list` drops the param entirely (unknown values ignored);
  body create/update payloads drop `groupId`; `ItemVO` drops `groupName`; item page
  drops the groupId query param; former-group node ids are NEW ids (not the old group
  ids).
- Sibling-name uniqueness ("unique among its sibling bodies within a modality") is NOT
  service-enforced: no body-name check existed before, no scenario exercises it, the
  brief doesn't order one (YAGNI) — merged group nodes inherit the group-level
  uniqueness structurally. Flagging for the change owner in case the verify gate reads
  that prose as a behavior mandate.

## Issues or concerns

1. Deploy-order: V73 applies at the next lumen-system boot against the SHARED test DB
   and is irreversible (table drop). If a parallel suite is mid-run with live `ut组_`
   fixture groups, they would merge into permanent catalog nodes. Apply the batch when
   no suite is in flight (per the parallel-session memory note).
2. Residual replay window (accepted): re-running ONLY statement 1 of V73 after the
   marker cleared but before the drop would duplicate nodes. Flyway applies the file in
   one transaction and never re-runs an applied row, so the window needs deliberate
   surgical DDL; the marker guard (zero false positives) was chosen over a
   full-shape guard precisely to avoid silent skips on real data.
3. The migration test cannot exercise the nested-body flatten or deleted-group paths
   (no such pre-merge state can exist post-boot on the shared DB); both ride the same
   `WHERE b.group_id = g.id` clause shape as the verified path.
