# Batch 4 Report: 模板汇聚与跨单历史 (tasks 4.1–4.4)

Status: DONE. All deliverables in place, all tests green (full reactor exit 0).

## What was done

- **4.1 Template aggregation** — two sides:
  - **Provider (lumen-system 检查设置域)**: the INTERNAL template family
    `InternalRepTempController` at `/api/v1/setting/internal/rep-temps/tree?modality=`
    and `/{id}/content` — X-Internal-Key guarded by the NEW setting-domain
    `InternalRepTempApiWebConfig` (the `InternalExamItemApiWebConfig` precedent —
    never an edit of the manage configurers or the framework WebMvcConfig), the two
    paths on the committed `application.yml` `security.permit-all` list (the exam-item
    entry precedent). `RepTempService` gained the additive
    `listInternalTree`/`getInternalContent` (interface javadoc + impl): the tree is
    the NESTED typed `RepTempInternalNode` face (folders flag=0 nesting leaves
    flag=1, a structured leaf carrying the content summary 节计数), PUBLIC rows only —
    the machine read has no session identity, so the PRIVATE owner-bound scope is
    structurally unreachable; unknown modalities answer the honest empty tree (no
    rows match). The content read serves LIVE PUBLIC structured TEMPLATE rows only;
    missing/deleted(@TableLogic)/private/folder/prose rows answer null — the omission
    IS the degrade.
  - **Consumer (lumen-feign + lumen-us)**: `SettingRepTempApi`
    (`name = "lumen-system-rep-temps"`, the REUSED `lumen.feign.system.url` target
    key, the context-wide `X-Internal-Key` interceptor) + five mirror DTOs
    (`RepTempInternalNode/Content/Section/Measure/Normal`, the
    lumen-system-never-depends-on-lumen-feign two-side duplication convention) +
    `SettingRepTempApiFallback` (honest-empty tree + null content, degrade WARN
    logs). Registered additively on `UsApplication`'s clients list; the consumer seam
    joins `UsIntegrationTestBase`'s `@MockBean` ONE-context family (the
    FeignAutoConfiguration classpath trap). The US surface: `UsReportTemplateService`
    + impl + `UsReportTemplateController` — `GET /api/v1/us/report-templates?modality=`
    (blank modality refuses A0400; any Feign failure answers the HONEST EMPTY tree +
    warning, never a 5xx) and `GET /{id}/content` (the REPORT v1 skeleton — sections
    with measures code/label/unit/normal verbatim, values EMPTY, bare sections keep
    null measures, NO findingsText/impression seeded — ruling #9; version pin 1, the
    template's own v2 stays provider-side). The apply FAIL-CLOSES (A0400) on an
    unavailable/absent template — a fabricated empty skeleton merged after user
    confirmation would destroy the operator's sections. Both reads LOCK-FREE, behind
    `us:report:enter` (the report page's data-fetch head — the V63 family carries no
    template node; the batch-3 instance-read precedent).
  - **flags 归源对齐** (batch2-review Minor#3): the draft over-range verdicts now
    source the SERVER-HELD copy of the template normals — the STORED document's
    normals (established from the server-served template skeleton at the first
    post-apply save) — via `anchorNormals` in `UsReportLifecycleServiceImpl`: the
    anchor replaces the submitted normals whenever the stored structure still matches
    (same section count + per-section measure counts); any structure drift (the first
    save after the empty enter skeleton, a re-applied template) re-anchors from the
    submitted skeleton. The anchor replacement runs AFTER the serialization, so the
    verbatim-persistence contract is untouched. The honest client echoes the skeleton
    verbatim on every save → the verdicts are byte-identical to the pre-alignment
    behavior on every honest path; only drift overrides (pinned RED-first by the
    tampered-normal pin). The brief's corrected enter-skeleton fact holds untouched
    (enter seeds the empty `{version:1, sections:[]}` — no exam-item template chain).
- **4.2/4.3 History + same-name** — `GET /api/v1/us/reports/history`
  (`UsReportHistoryService.listHistory`, controller behind `us:report:history`, the
  V63 family's 历史对比 node): `name` present → the SAME-NAME OTHER patients'
  COMPLETED reports (the caller's `patUid` excludes itself — the 排除本人 contract);
  otherwise `patUid` → that patient's ALL COMPLETED reports (any modality order the
  patient owns — no modality filter); neither scope refuses A0400. COMPLETED only
  (已诊断 — 提交即签's terminal state), newest first (signed_at descending, id
  descending tie-break). List fields ride the ORDER aggregate — patient identity from
  the exam-time snapshot jsonb (name/gender), 检查项目 from the exam_items name
  snapshots (distinct, 「、」-joined — the catalog-join aggregation), 报告医生 name
  batch-resolved through the system user directory (ONE call for the distinct
  signed-by uid set; every degrade band leaves names null — the registrar-column
  precedent), 诊断时刻 = signed_at, 检查号 = accession_no. NO redundant patient copy
  (the patient-domain decision — the read JOINS exam_order, never copies patient
  data). All SELECTs under `readOnly` transactions, vanilla wrappers — no custom JOIN
  SQL (the jsonb typed handlers stay on the entity-CRUD route).
- **4.4 History detail** — `GET /api/v1/us/reports/history/{reportId}`
  (`readDetail`): the COMPLETED report's content document + paste list (numberNo
  ascending — the same `ReportImageItem` face), NO lock surface, NO state side
  effects (an inert lock pair on the completed row reads through untouched — pinned
  byte-equal before/after). Missing → A0400 历史报告不存在; non-COMPLETED → A0400
  仅已诊断可读 (the not-found SEMANTIC in the house envelope — see deviation b).
- **V64__us_report_history_index.sql** — the deferred history-index landing
  (tasks 1.1 → 4.2 per batch1-review Minor#1): the same-name arm's jsonb name
  expression index `idx_exam_order_patient_snapshot_name` on `exam_order`
  (`(patient_snapshot->>'name')`, partial over LIVE rows — the
  `uk_exam_order_accession_live` precedent); the patUid arm rides V1's existing
  `idx_exam_order_patient_uid`. The 1.1 wording's "patUid/name 复合索引" lands as the
  TWO single-column indexes the split-query shape actually needs (the two arms are
  separate queries — a composite serves neither). Comment lines carry no semicolons.

## TDD rounds

- **1 RED round, assertion-level**: 22 failures + 0 errors, ALL failing for the
  right reason — the template suite 8×(HTTP 404 on the missing
  `/api/v1/us/report-templates`), the history suite 9× (404 / the existing
  `/{orderId}` mapping swallowing `history` as a bad path variable — A0421 — the
  missing-surface face), the provider suite 4× (the security chain's 203 on the
  un-permitted missing internal family), and the tampered-normal flags pin RED with
  the EXACT reproduced hole (the verdict riding the submitted tampered normal →
  TRUE, expected FALSE). The re-anchor guard pin was green by construction (it pins
  the pre-existing submitted-normal behavior for structure drift). GREEN-side
  corrections were test bugs only, reported honestly: the pins missed the
  `data.overRangeFlags` hop; the tamper arithmetic was wrong (min 30 keeps 34.5
  inside [30,40] — corrected to min 35, putting 34.5 BELOW the interval); one `->`vs
  `->>` jsonb text-extraction slip. → **GREEN**: all four suites green (40 tests);
  one GREEN-round alignment: the provider's omission face rides the house VOID
  envelope (code 204, data null — the `GlobalResponseAdvice` null-return shape, the
  batch-3 (d) precedent) and the provider test asserts that shape.

## Test counts

- New suites: `UsReportTemplateApiTests` **8 green** (tree aggregation +
  modality=US pass-through verification, honest-empty degrade on a null answer AND
  on a thrown transport, apply skeleton shape — version 1 / sections / measures
  code/label/unit/normal / values absent / no prose / single-sided open end absent,
  fail-closed refusals (null answer + thrown transport), blank-modality refusal with
  the never-called verification, perm gates 203/A0301 ×2), `UsReportHistoryApiTests`
  **9 green** (own history newest-first + the list fields + signedByName resolution,
  no-modality-filter coverage, same-name-others excluding self + third-name absence,
  same-name newest-first, missing-scope refusal, detail content/images round-trip +
  numberNo-ascending from an out-of-order seed + byte-equal no-side-effect proof,
  non-COMPLETED refusal, missing-report refusal, perm gates 203/A0301 ×3),
  `AuthRepTempInternalApiTests` **4 green** (keyed tree with 节计数 + the private
  leaf structurally absent, keyed content skeleton source with the v2 pin, the
  omission set (folder/prose/private/deleted/missing) answering the void envelope,
  keyless 401).
- Amended suite: `UsReportLifecycleApiTests` +2 flags pins (19/19 green — the
  batch-2/3 suites stayed green through the anchor change).
- Full lumen-us module and the FULL REACTOR at batch end: **exit 0, 714 green**
  (common 4 / lumen-core 77 / lumen-system 345 / lumen-patient 65 / lumen-us 223 —
  the lumen-us/lumen-system deltas include the parallel session's in-flight suites;
  this commit EXCLUDES their files, see the parallel-session note).

## Feign endpoint landing points (the brief's required record)

- **Provider (lumen-system)**: `GET /api/v1/setting/internal/rep-temps/tree?modality=`
  → `List<RepTempInternalNode>` (nested PUBLIC tree, `sectionCount` on structured
  leaves); `GET /api/v1/setting/internal/rep-temps/{id}/content` →
  `RepTempInternalContent` (live public structured template rows only; every other
  row → null → the house void envelope 204). Key: `X-Internal-Key`
  (`lumen.internal-api-key`, fail-closed empty), registered by
  `InternalRepTempApiWebConfig` on `/api/v1/setting/internal/rep-temps/**`; the two
  paths are on `security.permit-all`.
- **Consumer (lumen-feign)**: `SettingRepTempApi` — `name "lumen-system-rep-temps"`,
  `url ${lumen.feign.system.url:}` (the room/number/user/exam-item family's key — no
  new config family), the context-wide `X-Internal-Key` request interceptor,
  `fallback = SettingRepTempApiFallback` (honest-empty tree + null content + WARN).
  Registered on `UsApplication`'s `@EnableFeignClients` clients list; @MockBean'd on
  `UsIntegrationTestBase` (the classpath trap).

## Deviations from the brief and why

- **(a) The flags 归源 implementation = the SERVER-HELD stored-document anchor, not a
  per-draft Feign fetch.** Design decision 3's "读模板 normals" needs the applied
  template's identity at draft time, but NO template→report binding exists anywhere
  in the data model (batch-2 coordination point #1 — V62 carries none; rep_temp is
  modality-scoped multi-template) and the contract's draft body IS the bare content
  document — the applied template is UNKNOWABLE server-side without a schema or
  contract change; a structure-match against Feign-fetched templates on every 5s
  autosave is an indefensible fan-out for an advisory, self-displayed flag. The
  stored document IS the server-held copy of the template normals (the first
  post-apply save pins the normals the server itself served through the apply read;
  a re-applied template re-anchors on structure drift). **Residual window, declared**:
  a tampered FIRST save self-defines the anchor — closing even that requires the
  binding, explicitly out of this batch's scope. Honest-flow verdicts are
  byte-identical to batch-2/3 behavior (the client echoes the skeleton verbatim), so
  the batch-2 suite stayed green untouched.
- **(b) The detail's "404 形态" = the not-found SEMANTIC in the house envelope**
  (A0400 naming the reason), not a literal HTTP 404 — the errors spec pins business
  errors to the HTTP-200 A-class envelopes and carries no 404 mapping (the batch-2
  (b) 409 precedent verbatim).
- **(c) The same-name arm keys on the ORDER's exam-time snapshot name**
  (`patient_snapshot->>'name'`, the V64 expression index) — the exam-time name is the
  compare semantic (each historical order carries the name as recorded at its exam);
  the current patient excludes via `patUid` when supplied (the spec scenario's
  排除本人; a name-only call answers all same-name patients).
- **(d) Mode precedence on the one endpoint**: `name` present → same-name mode
  (`patUid` = the exclusion anchor); else `patUid` → own history; neither → A0400.
  The coordination contract carries both params on the ONE endpoint; the drawer's
  two tabs each send exactly their scope.
- **(e) Template tree/apply perm = `us:report:enter`** — the V63 family has no
  template node and the tree/apply happen inside the report page's right rail (the
  batch-3 instance read's "no dedicated node" precedent). No V63 edit, no new node.
- **(f) The internal tree answers PUBLIC rows only** — the machine read carries no
  session identity, so the private owner-bound scope is structurally unreachable
  (not a filtering choice); the apply content read serves public TEMPLATE rows only,
  same reason.
- **(g) examItemName = the distinct exam_items name snapshots joined 「、」** (the
  exam-catalog join's aggregation) rather than the first ref only — a multi-item
  order renders both names, the same face the registration page's projection uses.
- **(h) The provider omission face is the house void envelope (code 204, data
  null)** — a null controller return through the copied `GlobalResponseAdvice` (the
  batch-3 (d) pool-delete shape). The consumer fail-closes on null DATA regardless
  of the envelope code; the Feign fallback answers 200 + null data — both bands are
  the same consumer decision.
- **(i) The history list face carries no `age` field** — it was dropped from
  `ReportHistoryItem` during the parallel-session review pass on the DTO (identity
  rides patUid/name/gender; the exam-time age snapshot stays on the order). Accepted
  as the final face; the seeds still carry the snapshot age for the detail.
- **(j) Parallel-session note**: a sibling session is active in the same worktree
  (registration-amend files in transient flux mid-batch — one compile retry rode it
  out; and it independently built a kernel-side flags anchor — an additive
  `ReportContentValidator.computeOverRangeFlags(content, normalAnchor)` overload +
  its own validator-test pins). That overload is a viable alternative home for
  deviation (a)'s logic but is NOT part of this commit (their files excluded per the
  parallel-session discipline); this batch's committed alignment is the
  lifecycle-local `anchorNormals`, self-contained and pinned. **Reconcile-time
  attention**: consolidate the two (one anchor implementation, one home) when the
  sibling work lands or at review.

## Files

- `lumen-sev/lumen-feign/src/main/java/org/birdbro/lumen/feign/system/`
  (`SettingRepTempApi` + `SettingRepTempApiFallback` + the five mirror DTOs, new)
- `lumen-sev/lumen-system/src/main/java/org/birdbro/lumen/setting/dto/`
  (`RepTempInternalNode` / `RepTempInternalContent`, new)
- `lumen-sev/lumen-system/src/main/java/org/birdbro/lumen/setting/service/RepTempService.java`
  + `impl/RepTempServiceImpl.java` (additive: `listInternalTree` / `getInternalContent`)
- `lumen-sev/lumen-system/src/main/java/org/birdbro/lumen/setting/controller/InternalRepTempController.java`
  (new)
- `lumen-sev/lumen-system/src/main/java/org/birdbro/lumen/setting/config/InternalRepTempApiWebConfig.java`
  (new)
- `lumen-sev/lumen-system/src/main/resources/application.yml` (additive: the two
  internal rep-temps permit-all entries)
- `lumen-sev/lumen-us/src/main/java/org/birdbro/lumen/us/UsApplication.java`
  (additive: the clients-list entry)
- `lumen-sev/lumen-us/src/main/java/org/birdbro/lumen/us/report/dto/`
  (`ReportTemplateNode` / `ReportHistoryItem` / `ReportHistoryDetail`, new)
- `lumen-sev/lumen-us/src/main/java/org/birdbro/lumen/us/report/service/`
  (`UsReportTemplateService` + `UsReportHistoryService` interfaces, new;
  `impl/UsReportTemplateServiceImpl` + `impl/UsReportHistoryServiceImpl`, new;
  `impl/UsReportLifecycleServiceImpl` — the flags anchor)
- `lumen-sev/lumen-us/src/main/java/org/birdbro/lumen/us/report/controller/`
  (`UsReportTemplateController`, new; `UsReportController` — additive history
  endpoints + the additive-DI field)
- `lumen-sev/lumen-us/src/main/resources/db/migration/V64__us_report_history_index.sql`
  (new)
- `lumen-sev/lumen-us/src/test/java/org/birdbro/lumen/us/UsIntegrationTestBase.java`
  (the template seam stub)
- `lumen-sev/lumen-us/src/test/java/org/birdbro/lumen/us/report/`
  (`UsReportTemplateApiTests` / `UsReportHistoryApiTests`, new;
  `UsReportLifecycleApiTests` — the two flags pins)
- `lumen-sev/lumen-system/src/test/java/org/birdbro/lumen/setting/AuthRepTempInternalApiTests.java`
  (new)

---

## Review follow-ups (2026-12-03, coordinator NEEDS_FIXES: 1 Critical + 2 需修 Minor + 2 记录性)

Commit: `fix(sev): the template aggregation review follow-ups (us-report-workflow-sev batch 4)`.

- **Critical — the committed tree did not compile standalone**: commit 7e1840b's
  `UsReportLifecycleServiceImpl.saveDraft` calls the TWO-ARG
  `computeOverRangeFlags(content, flagAnchor(stored, content))`, but the commit
  carried only the ONE-ARG kernel signature — the two-arg overload (interface +
  impl + its validator pins) sat in worktree edits this report had mis-attributed
  to a parallel session. **Ownership correction**: those files are OURS (batch 4) —
  `ReportContentValidator` + `ReportContentValidatorImpl` (the two-arg anchor
  overload, its javadoc already naming batch-4 task 4.1),
  `UsReportContentValidatorTests` (the 4 overload pins),
  `SettingRepTempApiFallbackContractTest` (the fallback contract, the
  `SystemRoomApiFallbackContractTest` split-semantics precedent),
  `UsApplicationFeignRegistrationTests` (pins the `SettingRepTempApi` registration —
  inspected first: its diff is OUR surface, committed), and the
  `UsReportLifecycleService` draft-method javadoc (the anchor wording). The final
  anchor mechanics are also BETTER than the originally-reported shape:
  `flagAnchor` gates the anchor on POSITIONAL STRUCTURE EQUALITY (section count +
  section names + per-section measure counts + measure labels), the kernel overload
  does the positional zip (anchor normal governs per position, positions beyond the
  anchor's shape fall back to the document's own normal, the anchor's values are
  never read), and the submitted document is never mutated. This section
  SUPERSEDES deviation (a)'s original mechanism wording below.
- **Minor#2 — the anchor residual window reworded to the honest shape** (interface +
  impl + service javadocs + this report): the anchor is the PREVIOUS SAVE's stored
  document and TRAILS the document one save behind (the persisted jsonb is
  verbatim) — a tampered save that persists converges into the anchor from the NEXT
  same-structure save onward. The defense is against the CURRENT submission
  manufacturing its own verdicts, NOT a permanent template pin; the original
  "established at the first post-apply save" wording over-claimed permanence.
- **Minor#3 — the same-name `.ne(patientUid, selfUid)` NULL filtering recorded as
  INTENTIONAL** (no code change, no pin): `us.exam_order.patient_uid` is NOT NULL
  (the V1 vendored DDL — line 29), so NULL-uid rows cannot exist and the `.ne`
  NULL-filtering is vacuous in this schema; semantically the exclusion is also the
  RIGHT face — 同名检查 means OTHER PATIENTS' reports, and a hypothetically
  identity-less row (NULL uid) is not a patient and must not ride the compare
  drawer. A pin would require breaking the NOT NULL constraint, so none exists.
- **Minor#4 — the private-template unreachability recorded in the coordination
  doc** (`openspec/coordination/us-report-workflow.md` Decisions Log, 2026-12-03):
  the writing surface's template aggregation serves PUBLIC templates only (the
  machine read carries no session identity — the PRIVATE owner-bound scope is
  structurally unreachable); no personal-template entry on the writing surface is
  the v1 terminal state, with the product-level follow-up (an identity-carrying or
  user-proxied internal read) noted there.
- **Standalone-compile proof**: after the follow-up commit the worktree carries no
  uncommitted lumen-sev changes (`git status lumen-sev` clean), and a DETACHED
  worktree checkout of the commit HEAD compiles clean —
  `./mvnw -q -pl lumen-us -am compile` exit 0 plus the focused suites
  (`UsReportContentValidatorTests` / `SettingRepTempApiFallbackContractTest` /
  `UsApplicationFeignRegistrationTests` / the four batch-4 suites) green — the
  acceptance bar.

### Follow-up commit files (the ownership set above)

- `lumen-sev/lumen-core/src/main/java/org/birdbro/lumen/core/report/service/ReportContentValidator.java`
  (additive: the two-arg anchor overload + javadoc)
- `lumen-sev/lumen-core/src/main/java/org/birdbro/lumen/core/report/service/impl/ReportContentValidatorImpl.java`
  (additive: the overload impl + the anchor-sourced single-measure verdict)
- `lumen-sev/lumen-us/src/main/java/org/birdbro/lumen/us/report/service/UsReportLifecycleService.java`
  (draft-method javadoc — the anchor wording, Minor#2 reworded)
- `lumen-sev/lumen-us/src/main/java/org/birdbro/lumen/us/report/service/impl/UsReportLifecycleServiceImpl.java`
  (Minor#2 javadoc reword — the anchor/flagAnchor wording; mechanics unchanged)
- `lumen-sev/lumen-us/src/test/java/org/birdbro/lumen/us/report/UsReportContentValidatorTests.java`
  (+4 overload pins)
- `lumen-sev/lumen-us/src/test/java/org/birdbro/lumen/us/SettingRepTempApiFallbackContractTest.java`
  (new, 3 tests)
- `lumen-sev/lumen-us/src/test/java/org/birdbro/lumen/us/UsApplicationFeignRegistrationTests.java`
  (+1 registration pin)
- `openspec/coordination/us-report-workflow.md` (Minor#4 Decisions Log line)
- `openspec/changes/us-report-workflow-sev/reports/batch4-report.md` (this section)

---

## Re-verification follow-up (2026-12-03, coordinator: 1 Important regression)

Commit: `fix(sev): the null-measure guard restoration (us-report-workflow-sev batch 4)`.

- **Important — `isOverRange` lost the batch-1 null-measure guard** (introduced by
  the 24f8bea anchor-sourced rework): the anchor path read
  `anchorMeasure != null ? anchorMeasure.getNormal() : measure.getNormal()` with NO
  null-measure check — a NULL element in the document's measures array (a
  hand-crafted draft body like `{"measures":[null,...]}` — Jackson deserializes null
  list elements — or a frontend bug serializing undefined) answered NPE (an autosave
  500) where the batch-1 shape gracefully did not flag. Two NPE faces: (a) no anchor
  measure at the position → the document's own `getNormal()` NPE; (b) an anchor
  range normal at the position → the `measure.getValue()` NPE right after. The
  15-case validator suite used only well-formed documents, so it slipped through
  green.
- **Fix (one guard line)**: `if (measure == null) return false;` restored at the
  start of `isOverRange` — a null document measure has no testable value and never
  flags regardless of anchor (the batch-1 original semantics). Pinned RED-first by
  `nullDocumentMeasuresNeverFlagOnEitherFace`, driving a `{"measures":[null]}`
  document through BOTH faces (the one-arg/no-anchor face and the anchor-with-range
  face): RED = the reproduced NPE; GREEN = one positional entry each, `overRange
  false` on both.
- Suites re-run: validator 16 green (15 + the new pin) / fallback contract 3 /
  Feign registration 1 / the four batch-4 suites 36 — all green. Standalone
  compilability re-proven on a detached worktree checkout of the commit HEAD
  (`-pl lumen-us -am compile` exit 0 + the validator suite green there), since the
  Critical class was exactly a committed-tree break.
