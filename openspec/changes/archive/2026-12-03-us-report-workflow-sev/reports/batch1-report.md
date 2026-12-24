# Batch 1 Report: 报告域地基 (tasks 1.1–1.5)

Status: DONE. All deliverables in place, all tests green.

## What was done

- **1.1 `V62__us_report_domain.sql`** (us ledger tail, V61 applied → V62): the three
  report-domain tables `us_report` / `us_report_image` / `us_capture_file` with the
  brief's business columns, the EntityBase audit block, and EXACTLY the briefed index
  set (content GIN, capture order_id, image report_id+number_no) plus the two
  uniqueness anchors (order_id UNIQUE on us_report, the paste pair as a LIVE-row
  partial unique index). No data seeds. Comment lines carry no semicolons (verified
  mechanically).
- **1.2 Content round-trip**: kernel report domain
  `org.birdbro.lumen.core.report` — `ReportInstance`/`ReportImage`/`CaptureFile`
  entities + vanilla `BaseMapper`s (no custom SQL methods — the jsonb
  same-name-overload hazard avoided by construction) + the content model
  (`ReportContent`/`ReportSection`/`ReportMeasure`/`ReportMeasureNormal`). The
  content jsonb rides the kernel `KernelJsonbTypeHandler` (Types.OTHER route,
  autoResultMap). Round-trip proven tree-equal with findingsText/impression intact.
- **1.3 Over-range computation**: inclusive interval vs range normals (two-sided +
  single-sided), text/null normal never flags, blank/non-numeric value never flags,
  value trimmed before parse. Flags are positional (sectionIndex/measureIndex) on the
  response envelope, never persisted.
- **1.4 Service layer**: `ReportContentValidator` (interface, javadoc) +
  `service/impl/ReportContentValidatorImpl` (`@Service`, no `@Transactional` — pure
  computation); version pin throws `BusinessException(ERROR_A0400)` naming the field,
  mirroring the setting domain's `RepTempServiceImpl` version-pin shape. The three
  mappers landed as compiling skeletons in 1.2.
- **1.5 `V63__us_report_perms_seed.sql`**: the 8-node `us:report:*` F family
  (enter/draft/submit/abandon/capture/paste/order/history) under the existing 诊断 C
  page (component `us/worklist/index` anchor, never the shared perms), deterministic
  ids **900–907** + `ON CONFLICT (id) DO NOTHING`, admin (role 1) NOT-EXISTS auto-grant,
  setval tails on menu_info + role_menu. Band rationale: above every live or
  soft-deleted `system.menu_info` row (shared-server ceiling 118, verified 2026-12-03)
  and pushed clear by the setval tails — the V15 dead-probe-row hazard cannot recur
  above the ceiling.

## TDD rounds

- Tasks 1.1 + 1.5: 1 RED round, assertion-level (10 tests: 8 failures + 1
  missing-migration-file error — all failing for the right reason) → GREEN.
- Tasks 1.2–1.4: 1 RED round, compile-level (missing report-domain packages) → GREEN
  with one refactor iteration: the content face gained `@JsonInclude(NON_NULL)`
  (class-level annotations govern the handler's mapper too, so the stored jsonb and
  the future HTTP face both omit null keys — the round-trip scenario's byte-equal
  face) and the round-trip test canonicalizes the submitted document through the same
  face before tree comparison.

## Test counts

- New suites (all in `lumen-us/src/test/java/org/birdbro/lumen/us/report/`):
  UsReportSchemaTests 7, UsReportPermsSeedTests 3, UsReportContentRoundTripTests 2,
  UsReportContentValidatorTests 11 — **23 green**.
- Amended existing suite: UsWorklistMenuSeedTests 3 green (see deviation f).
- Full reactor at batch end: **634 tests green, exit 0** (common 4 / lumen-core 77 /
  lumen-system 338 / lumen-patient 65 / lumen-us 150).

## Deviations from the brief and why

- **(a) Full EntityBase audit block on all three tables** (the brief's lists mention
  create/update columns but no `deleted`): the house iron rule (lumen-sev/CLAUDE.md
  "Every table: id + the OPS EntityBase audit fields ... via MetaObjectConfig") plus
  entity inheritance + audit-fill make the partial sets materially more expensive —
  entities not extending EntityBase lose the MetaObjectConfig fills for every later
  batch. Hard-delete flows (pool/unpin/cascade) are unaffected; test sweeps stay hard
  DELETE.
- **(b) Text-variant normal field named `text`, not `raw`**: the brief wrote
  `{kind:"text",raw}`, but the archived rep-temp-normal-range stored shape and
  `RepTempMeasureNormal` (the template normals the validator consumes verbatim) name
  it `text`. Following the stored shape keeps template→report normal copies
  byte-faithful.
- **(c) Paste idempotence pair as a LIVE-row partial unique index**
  (`WHERE deleted = 0`, the V1 `uk_exam_order_accession_live` shape): unpin and the
  staging-file cascade hard-delete rows, so dead-row history must never block a
  re-paste; the brief's plain "唯一键" semantics hold among live rows.
- **(d) `@JsonInclude(NON_NULL)` + `@JsonIgnoreProperties(ignoreUnknown=true)` on the
  four content model classes**: the NON_NULL face makes the round-trip byte-equal
  (both storage and the future response face drop null keys); ignore-unknown turns a
  client echoing an extra template key (e.g. section.finding from the template
  skeleton) into a dropped field instead of a mapper-level parse error — the contract
  face stays the declared fields.
- **(e) Flag carrier = flat positional list** (`ReportOverRangeFlag{sectionIndex,
  measureIndex, overRange}`): measure codes are optional (unsafe as a key); batch 2's
  envelope may re-shape the HTTP face freely.
- **(f) UsWorklistMenuSeedTests no-F assertion amended**: the V58 "诊断 page carries
  NO F nodes" invariant is superseded by this change's "Report Perms Seed" requirement
  (the family binds to the 诊断 menu). The assertion now requires the page's F children
  to carry ONLY `us:report:*` perms (the no-F rule stays for every other family),
  citing the supersession in a comment. Spec-side sync happens at archive.
- **(g) Shared-DB ledger checksum repair**: the shared test server applied V62/V63
  during the green runs; a comment-only edit afterwards tripped Flyway validation.
  History checksums were aligned to the files (direct UPDATE on
  `us.flyway_schema_history` — the equivalent of `flyway repair`), never the
  statements. Pre-merge dev on the shared server; production installs apply the final
  files once.
- **(h) Parallel-session noise handled, not touched**: the sibling session's
  in-flight Feign wiring (`RegistrationOrderServiceImpl.settingExamItemApi`) broke
  the shared lumen-us context mid-batch; their work landed (`a37a9ae`) and the
  reactor went green. Their files are excluded from this commit.

## Files

- `lumen-sev/lumen-us/src/main/resources/db/migration/V62__us_report_domain.sql`
- `lumen-sev/lumen-us/src/main/resources/db/migration/V63__us_report_perms_seed.sql`
- `lumen-sev/lumen-core/src/main/java/org/birdbro/lumen/core/report/` (entities,
  mappers, dto, service + impl)
- `lumen-sev/lumen-us/src/test/java/org/birdbro/lumen/us/report/` (4 suites)
- `lumen-sev/lumen-us/src/test/java/org/birdbro/lumen/us/UsWorklistMenuSeedTests.java`
  (amended assertion only)

---
## Coordinator reconciliation (2026-12-03)
- Review: APPROVED (reports/batch1-review.md)。8 项偏离全部核实为真（text 字段名系 brief 笔误，实现正确）。
- Minor#1 索引挂账 → tasks.md 4.2；Important#1 主 spec hand-sync → tasks.md 5.3（卡归档不卡本提交）。
