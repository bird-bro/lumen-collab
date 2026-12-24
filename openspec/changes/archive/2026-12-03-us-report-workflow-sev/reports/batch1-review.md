# Batch 1 Review: us-report-workflow-sev tasks 1.1-1.5 (report domain foundation)

Commit: fc5edeb (single commit; parallel-session commit 6c2bf0d excluded from scope)
Reviewer verdict: **APPROVED** - the commit code is correct, spec-aligned for the two
in-scope Requirements, and every declared deviation verified true against the codebase
and the shared DB. Two follow-up findings below: #1 (Important) gates ARCHIVE, not this
commit; #2 (Minor) is bookkeeping inside the change dir.

## Part 1 - Spec compliance

### Report Content Model (delta requirement)
- Round-trip scenario: proven tree-equal through the real mapper insert/read cycle with
  findingsText/impression intact (UsReportContentRoundTests.contentDocumentRoundTrips...).
  The canonicalization through the same NON_NULL face is sound: class-level Jackson
  annotations govern the KernelJsonbTypeHandler's storage mapper as well, so both the
  stored jsonb and the compared faces drop null keys identically.
- Unknown-version scenario: assertContentVersion pins v1 with
  BusinessException(ERROR_A0400, "content.version 必须为 1")
  (ReportContentValidatorImpl.java:40-44) - byte-for-byte the RepTempServiceImpl:241
  house shape. Missing version and null document also rejected; tested.
- Sections-persisted-as-submitted with no structure mutations: the model carries no
  mutation code and the validator deliberately does not re-validate template-owned
  structure (interface javadoc) - consistent with ruling #9 for this batch.
- value as the only operator-writable field: modeled (ReportMeasure javadoc); enforcement
  belongs to batch 2's draft PUT, nothing premature here.

### Report Perms Seed (delta requirement)
- 8-node us:report:* family (enter/draft/submit/abandon/capture/paste/order/history)
  under the 诊断 C page anchored by component us/worklist/index, never the shared perms.
- Deterministic ids 900-907 + ON CONFLICT (id) DO NOTHING (V63:40..101); admin (role 1)
  NOT-EXISTS grant among LIVE rows only (V63:103-115); setval tails on menu_info +
  role_menu (V63:117-122).
- Shared-DB verification (2026-12-03): the 8 nodes exist exactly once each, all live,
  bound to the page; 107 rows below 900. Band was above the pre-seed ceiling as claimed.
  Re-execution no-op + operator-edit survival is proven by test, not assumed.

### Declared deviations (a)-(h) - each verified
- (a) Full EntityBase audit block incl. `deleted`: house iron rule confirmed in
  lumen-sev/CLAUDE.md Coding Standards ("Every table: id + the OPS EntityBase audit
  fields ... via MetaObjectConfig"). Correct call; brief's partial column lists were the
  incomplete party. V62:40/54/69.
- (b) `text` not `raw`: verified - the archived rep-temp-normal-range change has NO `raw`
  hits; lumen-system RepTempMeasureNormal.java:50 names the field `text`. The brief's
  `{kind:"text",raw}` was a brief-side typo vs the archived stored shape. Following the
  stored shape keeps template->report normal copies faithful. Correct.
- (c) Paste pair as LIVE-row partial unique index (V62:60): V1
  uk_exam_order_accession_live precedent confirmed; unpin/cascade hard-delete flows make
  a plain unique index wrong. Correct.
- (d) @JsonInclude(NON_NULL) + @JsonIgnoreProperties(ignoreUnknown) on the four content
  classes: annotation-level (mapper-config-independent), so the handler route honors
  both. Correct.
- (e) Positional flag carrier: measure codes optional, positional zip is the safe key.
  Correct.
- (f) UsWorklistMenuSeedTests amendment (UsWorklistMenuSeedTests.java:74-90): consistent
  with V63 - live F children under the page verified in DB to be exactly the 8
  us:report:* nodes. Amendment logic + supersession comment sound.
- (g) Shared-DB checksum repair: comment-only edit + history checksum alignment
  (= flyway repair) on the pre-merge shared server; production applies final files once.
  Acceptable, documented.
- (h) Parallel-session exclusion: commit --stat carries none of the sibling session's
  files (UsApplication.java not in fc5edeb). Clean.

### Misses against the change's task contract - see Findings 1-2.

## Part 2 - Code quality

- naming.md: package org.birdbro.lumen.core.report.{entity,mapper,service,service.impl,dto};
  interface bare name + impl/ with @Service and no @Transactional (pure computation);
  @author birdbro on every class; @Builder always paired with @NoArgsConstructor/
  @AllArgsConstructor; entities extend EntityBase with callSuper=true on
  @EqualsAndHashCode/@ToString. lumen-core carries no controllers. All compliant.
- jsonb typed-handler route: @TableName(autoResultMap=true) + @TableField(typeHandler =
  KernelJsonbTypeHandler.class) (ReportInstance) - the ExamApplyCache precedent route;
  KernelJsonbTypeHandler re-binds Types.OTHER so the column holds real jsonb. Mappers are
  vanilla BaseMapper with no shadowing custom methods (hazard avoided by construction).
- Migration hygiene: mechanical grep confirms zero semicolons in comment lines of V62/V63
  (icon-guard lesson); V-numbering correct (V61 live tail -> V62/V63); V63 statement
  guards key only on non-null columns, every system table explicitly qualified, parent
  anchor is content-only EXISTS (never invents the parent).
- Test hygiene: sweeps are hard DELETE on a distinctive order-id band (910001-920000),
  before AND after; the perms re-execution test restores its title mutation in finally;
  no @TableLogic soft-delete traps (no updateById on soft-deleted rows; raw DELETE
  unaffected). Apache-2.0 header: same-package existing classes carry no license header
  block - new files match the "copy from same-package classes" instruction.

## Part 3 - TDD evidence

- RED rounds documented for 1.1+1.5 (assertion-level, 10 tests) and 1.2-1.4
  (compile-level) with the one refactor iteration explained (NON_NULL face). Plausible
  and consistent with the landed tests.
- Counts check out: Schema 7 + Perms 3 + RoundTrip 2 + Validator 11 = 23 new;
  amended UsWorklistMenuSeedTests 3; reactor arithmetic 4+77+338+65+150 = 634.
- Re-run: NOT performed - nothing smells wrong. DB state independently confirms both
  migrations applied and both seed invariants hold; the review found no compile- or
  logic-level doubt in any diffed file. A rebuild would only re-verify the implementer's
  own green run.

## Findings

1. **Important (gates archive, not this commit) - mainline us-station supersession is
   recorded nowhere the archive flow will apply.** openspec/specs/us-station/spec.md:267
   ("NO new F button nodes" for the 诊断列表 C page) and :284-287 ("no F children"
   scenario) are now factually superseded by V63. The change's specs/ dir carries ONLY
   the exam-report delta, tasks.md section 5 has no sync task, and the coordination doc
   does not mention it - only the test comment and batch-report deviation (f) record the
   intent, and openspec archive will not read either. Fix before /opsx:archive: add a
   section-5 checklist item (or a coordination-doc note) to hand-sync the us-station
   "Menu and Perms Seed" requirement/scenario at archive time (orchestrator-side edit;
   the backend agent must not touch openspec/specs directly).

2. **Minor (bookkeeping) - the tasks.md 1.1 index set vs the implemented set is
   undeclared.** tasks.md:9 lists "patUid/name 历史查询复合索引" among 1.1's indexes; the
   brief narrowed the set to the three implemented indexes + two uniqueness anchors, and
   the implementer followed the brief without recording the deviation. The deferral is
   technically right (us_report has no patUid/name columns - the history path rides
   exam_order joins and lands in batch 4, tasks 4.2/4.3), but the change's own task
   contract should not silently diverge. Fix: one deviation line in
   reports/batch1-report.md (or a note on tasks.md 4.x owning the index when the join
   shape exists).

## Verification evidence (independent checks run during this review)

- git show fc5edeb --stat: 21 files, 1678 insertions; no sibling-session files.
- Shared DB (127.0.0.1:54329/lumen): 8 us:report:* F nodes 900-907 live under the 诊断
  page, exactly one each; 107 menu rows below the band; rows 908-912 are soft-deleted
  probe rows ABOVE the band - the setval tail is doing its job (application inserts land
  past the seeded band, never inside it).
- Archived rep-temp-normal-range: no `raw` hits; RepTempMeasureNormal field is `text`;
  archived spec confirms independently-nullable min/max single-sided intervals.
- lumen-sev/CLAUDE.md iron rules: EntityBase audit block, Lombok combo, Flyway-only
  schema changes - all honored.
