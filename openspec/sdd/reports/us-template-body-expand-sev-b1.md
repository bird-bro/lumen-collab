# Report — us-template-body-expand-sev · Batch 1 (tasks 1.1–2.1)

Status: DONE_WITH_CONCERNS
Commit: `86f4fa3` `feat(setting): rep_temp body-part anchor for template folders` (pathspec-isolated, 7 files)
No mvnw/test runs performed (binding house rule) — expected outcomes recorded below, nothing fabricated.

## What I implemented

- **Task 1.1** — `V71__rep_temp_body_anchor.sql`: nullable `body_id integer REFERENCES exam_body (id)`
  on `system.rep_temp`, V68/V68-discipline formatting (header comment, IF NOT EXISTS replay guard,
  comment lines carry no semicolons), no index per design D6. V71 was free at both checks
  (`sort -V | tail` before + after writing).
- **Task 1.2** — `RepTemp` entity: nullable `bodyId` Integer + read-only `bodyName`
  (`@TableField(exist = false)`, `OrgInfo.children` precedent). `TempCreateRequest`/`TempUpdateRequest`:
  additive optional `bodyId` fields only — no existing method signature touched.
  `RepTempServiceImpl`: additive `guardBodyAnchor(type, flag, bodyId, modality)` — non-null bodyId
  accepted ONLY for flag=0 AND type=1 (update branches on the ROW's stored type, the REQUEST's
  post-replace flag/modality); the value must resolve to an ENABLED (`enable == 1`) live
  `exam_body` of the row's modality; unknown/disabled/other-modality/template/private → content-free
  A0400 before any write. `null` bodyId unbinds — the update wrapper sets `body_id` unconditionally
  (full-replace PUT; clearing is a normal update). Create rides the existing
  `BeanUtil.copyProperties` (field name matches).
- **Task 2.1** — Console echo: `getTree` folder nodes (flag=0) carry `bodyId` + server-resolved
  `bodyName` (null when unbound); template nodes carry neither key. `getPage` resolves `bodyName`
  on records (today the page returns only templates → both null; the code stays correct if the
  flag filter ever broadens). Resolution reuses `ExamBodyService.getById` — no new infrastructure;
  injected as an `@Autowired` field (additive DI, LogController precedent — constructor stays
  byte-identical). `RepTempInternalNode` untouched per brief.

## Test-first evidence (RED intent — not run; user runs suites in IDEA)

- `RepTempBodyAnchorMigrationTests` (new, V63 house pattern):
  - `bodyIdColumnIsNullableIntegerWithTheExamBodyFk` — RED before the SQL lands: catalog query
    returns no row / the FK count is 0.
  - `migrationReplayIsANoOp` — RED: replay helper throws `UncheckedIOException` (resource absent).
- `RepTempBodyAnchorApiTests` (new, `RepTempContentApiTests` family style; 7 methods mapping the
  delta scenarios): `folderCreateStoresTheAnchorAndTheTreeEchoesBodyIdAndBodyName`,
  `fullReplaceUpdateRebindsAndNullBodyIdUnbinds`, `templateRowRefusesABodyAnchorContentFree`,
  `privateRowRefusesABodyAnchorContentFree`, `otherModalityBodyRefusesContentFree`,
  `disabledBodyRefusesContentFree`, `unknownBodyIdRefusesContentFree`.
  Expected RED against pre-change code: Spring's mapper ignores the unknown `bodyId` key, so
  bind-echo asserts find no `bodyId`/`bodyName` and every refusal case answers `200` instead of
  `A0400`. Expected GREEN after this commit (Flyway applies V71 at context boot).
- Fixture hygiene: bodies ride the sweep-registered `ut_exb_` code prefix; rep_temp rows the
  `ut模板` name prefixes; per-test `@AfterEach` hard-delete in FK order (temp rows before bodies)
  because the class sweep deletes bodies first.

## Files changed

- `lumen-sev/lumen-system/src/main/resources/db/migration/V71__rep_temp_body_anchor.sql` (new)
- `lumen-sev/lumen-system/src/test/java/org/birdbro/lumen/system/setting/RepTempBodyAnchorMigrationTests.java` (new)
- `lumen-sev/lumen-system/src/test/java/org/birdbro/lumen/system/setting/RepTempBodyAnchorApiTests.java` (new)
- `lumen-sev/lumen-system/src/main/java/org/birdbro/lumen/system/setting/entity/RepTemp.java`
- `lumen-sev/lumen-system/src/main/java/org/birdbro/lumen/system/setting/dto/TempCreateRequest.java`
- `lumen-sev/lumen-system/src/main/java/org/birdbro/lumen/system/setting/dto/TempUpdateRequest.java`
- `lumen-sev/lumen-system/src/main/java/org/birdbro/lumen/system/setting/service/impl/RepTempServiceImpl.java`

## Self-review findings

- Delta coverage: all three "Template Folder Body Anchor" scenarios + the "Tree and page echo"
  scenario have assertions; the MODIFIED Columns/Endpoints blocks' bodyId clauses are covered by
  the create/update/refusal/echo set. D1/D6 honored (single nullable column, physical FK, no
  index, no name matching anywhere).
- Additive-only: no public method signature changed (entity fields, DTO fields, private helpers,
  one `@Autowired` field, wrapper `.set` chain). The internal face (`RepTempInternalNode`,
  internal endpoints) untouched.
- Refusals verified as non-mutating: create-refusals assert 0 rows by name; update-refusals assert
  stored name/body_id unchanged.

## Concerns

1. Sweep-order FK hazard (pre-existing base class, outside this brief's file set): the
   `SettingIntegrationTestBase` @AfterAll sweep deletes `ut_exb_` bodies BEFORE `ut模板` rep_temp
   rows. My suites hard-delete in FK order per test, so a stranded anchored row needs a hard JVM
   kill mid-test — but that would then FK-fail every later setting sweep until hand-cleaned.
   Consider re-ordering the sweep (rep_temp before exam_body) in a follow-up batch if the user
   wants belt-and-braces.
2. Shape reading (documented): "template rows carry neither" is literal on the tree (keys omitted
   from the Map). The page serializes the `RepTemp` entity, so template page rows carry
   `bodyId`/`bodyName` as JSON null (Jackson includes nulls — proven by the existing
   "content: null" assertion). If the web change needs key-absence on the page too, it needs a
   dedicated row DTO (a public-shape change — out of batch-1 scope).
3. Soft-deleted bound body: the FK blocks hard delete and bodies delete logically, but a
   logically-deleted body leaves `body_id` set with `bodyName` resolving null (no-data-no-display).
   Read degrades honestly, per spec; noted for the web change's rendering.
