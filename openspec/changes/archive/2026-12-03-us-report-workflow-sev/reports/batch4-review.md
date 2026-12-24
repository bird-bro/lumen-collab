# Batch 4 Review: us-report-workflow-sev tasks 4.1–4.4 (template aggregation + cross-order history)

Commit: 7e1840b (single commit — `git show 7e1840b --stat` is 32 files, all batch-owned plus the
batch report; the parallel session's in-flight kernel files are NOT in scope per the brief)
Reviewer verdict: **NEEDS_FIXES** — one Critical: the commit does not compile standalone. The
committed lifecycle code calls the kernel validator's two-arg `computeOverRangeFlags(content,
anchor)` overload, but the overload itself lives only in the parallel session's UNCOMMITTED worktree
edits — the consumer was committed while its provider was excluded by the parallel-session file
discipline. Every behavior claim otherwise verifies: all four Scenarios pass with the committed
semantics (re-run 8+9+19+4 green, 0 fail / 0 err), the scrutinized deviations (a)–(j) are sound as
declared, the auth shape is house-consistent with no private-template leak, and the history read is
lock-free with no N+1. Fixes are packaging (one commit) plus two one-line Minors; no spec Scenario
is unmet.

## Part 1 — Spec compliance (four Scenarios + the flags 归源 alignment)

### Scenario coverage (23 new tests, real-HTTP through the security chain)
- **Template list aggregates from the setting domain**: the tree rides the lumen-system internal
  family (`/api/v1/setting/internal/rep-temps/tree?modality=`) with folders flag=0 nesting leaves
  flag=1 and the content summary 节计数 on structured leaves; modality=US pass-through verified
  (UsReportTemplateApiTests.java:77-110), honest-empty degrade pinned on BOTH bands — a null answer
  (:112-125) and a thrown transport (:127-141) — and the blank-modality refusal runs BEFORE any
  Feign call so a caller bug can never read as an empty library (:255-267).
- **Applying a template yields the section skeleton**: `GET /{id}/content` answers the REPORT v1
  document — measures carry code/label/unit/normal verbatim with EMPTY values, bare sections keep
  null measures, no findingsText/impression seeded (ruling #9), the template's own v2 pin stays
  provider-side (:143-219). The apply FAIL-CLOSES on both bands — provider omission (null data, the
  omission IS the degrade) and thrown transport (:221-253) — never fabricating an empty skeleton
  that would destroy the operator's sections on confirm.
- **History lists this patient's completed reports**: patUid → ALL COMPLETED reports of any
  modality order the patient owns, newest first (signed_at desc, id tie-break), with the full
  compare-drawer list fields and signedByName resolution (UsReportHistoryApiTests.java:100-147,
  no-modality-filter coverage :149-173).
- **Same-name query returns other patients sharing the name**: name present → same-name mode with
  the caller's patUid as the self exclusion (排除本人 pinned :175-212), newest first (:214-243);
  missing-scope refusal A0400 (:245-256).
- **4.4 detail**: content + images numberNo ascending from an out-of-order seed, with a byte-equal
  before/after proof of no state side effects on the COMPLETED row (lock pair + token untouched,
  :258-320); non-COMPLETED and missing rows refuse the A0400 not-found SEMANTIC (:322-349) —
  deviation (b) is house-consistent: the errors spec pins business errors to the HTTP-200 A-class
  envelopes and carries no 404 mapping (errors/spec.md:21; the batch-2 (b) 409 precedent verbatim).
- Perm gates: template 203/A0301 ×2, history 203/A0301 ×3 (Template :269-307, History :351-416).
  The perm CHOICE is sound: V63 seeds `us:report:history` (历史对比, V63:100) for the history
  family and carries NO template node, so the tree/apply ride `us:report:enter` — the report
  page's own data fetch (the batch-3 instance-read precedent); both endpoints are reads (the apply
  returns a skeleton, the merge is client-side), so no stronger gate is warranted.

### flags 归源对齐 (batch2-review Minor#3 → design decision 3)
The committed `anchorNormals` approach (UsReportLifecycleServiceImpl.java:130-143, 208-249): the
verdicts ride the SERVER-HELD stored document's normals whenever the structure still matches
(section count + names + per-section measure counts + labels), re-anchoring from the submission on
any drift (first save after the empty enter skeleton, a re-applied template). Judged sound vs
design decision 3 as far as the data model allows: NO template→report binding exists anywhere
(V62 carries none — batch-2 coordination point #1), the contract's draft body is the bare content
document, and a per-5s-autosave Feign fan-out matching against every modality template would be
indefensible for an advisory, self-displayed flag. The tampered-echo pin is real and its arithmetic
is correct (min 19→35 puts 34.5 below [35,40]; the verdict still rides the stored 19-40 → false,
UsReportLifecycleApiTests.java:546-597), and the re-anchor pin holds the ruling-#9 client-driven
rebuild face (:599-621). Honest paths are byte-identical to the pre-alignment behavior (the
lifecycle 19/19 stayed green untouched).

**Residual window, sharpened**: deviation (a) declares "a tampered FIRST save self-defines the
anchor" — the true window is WIDER (Minor#2 below): `saveDraftLocked` persists the submission
verbatim, so ANY tampered save's normals become the NEXT save's anchor once the structure still
matches. On honest paths (the client echoes the skeleton verbatim forever) the stored copy is
always the template's, so the anchor is exact; the window is adversarial-only and the flag is
advisory/self-displayed/never-persisted — Minor, not Important. The parallel session's kernel
overload pursues the same goal with the same property; the consolidation (one anchor
implementation, one home) is a final-review item as the report declares — but see Critical#1: the
consolidation is not optional, the commit needs the overload to build.

### Scrutinized deviations — all verified sound
- **(a) server-held anchor over per-draft Feign fetch** — sound (above); residual window Minor#2.
- **(b) not-found = A0400 in the house envelope** — errors-spec verified (above).
- **(c)/(d) snapshot-name keying + one-endpoint mode precedence** — the exam-time snapshot name is
  the compare semantic; `patUid`-supplied exclusion matches the scenario; a name-only call
  answering all same-name patients is the declared contract. Safe: the name rides a prepared
  parameter (`.apply("patient_snapshot->>'name' = {0}", name)`), not string concatenation.
- **(e) template reads behind `us:report:enter`** — sound (above).
- **(f) PUBLIC rows only** — no leak: both provider reads filter `type = TYPE_PUBLIC(1)`
  (RepTempServiceImpl.java:206-208, 236-239); the private leaf is pinned STRUCTURALLY ABSENT on
  the machine tree (AuthRepTempInternalApiTests.java:98-101) and private rows answer null content
  → consumer fail-closes. The key guard is the shared `InternalKeyInterceptor` (fail-CLOSED on a
  blank configured key, 401 envelope), registered by a NEW setting-domain configurer that mirrors
  the `InternalExamItemApiWebConfig` precedent byte-for-byte (no edit of the manage configurers or
  the framework WebMvcConfig); the permit-all entries are consumed via the framework's
  `antMatchers(...)` (framework/security/AnonymousPathCustomizer.java:40), so the `/*/content`
  wildcard matches and the `**` interceptor pattern covers the family. Keyless 401 pinned
  (AuthRepTempInternalApiTests.java:172). The PRODUCT gap (a doctor's own private templates are
  unreachable from the writing surface, where the console tree serves both scopes per
  exam-setting/spec.md:300-305) is recorded as Minor#4 — a product decision, not a batch defect.
- **(g) examItemName distinct 「、」 join** — matches the registration page's projection face.
- **(h) void envelope omission face** — the null controller return rides the house 204 shape; the
  consumer fail-closes on null DATA regardless of the envelope code, and the fallback's
  200+null band lands on the same decision. Provider omission set pinned
  (AuthRepTempInternalApiTests.java:143-170).
- **(i) no `age` on the list face** — the brief's list-field list (患者身份、检查项目、报告医生、
  诊断时刻、检查号) never demands it; identity rides patUid/name/gender. Accepted.

### V64 index shape — sound
`CREATE INDEX idx_exam_order_patient_snapshot_name ON exam_order ((patient_snapshot->>'name'))
WHERE deleted = 0` (V64__us_report_history_index.sql:9-10): correct PG expression-index syntax
(double parens), the partial predicate matches the `@TableLogic` filter MyBatis-Plus adds on every
read (EntityBase:22-26, logic-not-delete 0) AND the query's exact expression, so the same-name arm
can use it; the patUid arm rides V1's existing `idx_exam_order_patient_uid` (verified present,
V1__exam_kernel_registration.sql:42) — the 1.1 composite wording correctly lands as two
single-column indexes (the arms are separate queries; a composite serves neither). Comment lines
carry no `);` (the icon-guard lesson). Landing in lumen-us is right: exam_order lives in the us
schema (V1).

## Part 2 — Code quality
- **naming.md**: interface + impl pairs (`UsReportTemplateService`, `UsReportHistoryService`,
  additive `listInternalTree`/`getInternalContent` on `RepTempService` with javadoc on the
  INTERFACE), `@author birdbro` on every new header, additive-DI `@Autowired` field on
  `UsReportController` (the LogController precedent; the batch-2 constructor byte-identical), the
  feign mirror DTOs under `org.birdbro.lumen.feign.system` (add-only; lumen-system never depends
  on lumen-feign).
- **Lombok pairing**: every new DTO carries `@Data @Builder @AllArgsConstructor @NoArgsConstructor`
  (checked all seven: provider 2, feign 5, US 3).
- **Mapper additive**: no mapper XML or same-name additions anywhere — history reads ride vanilla
  `LambdaQueryWrapper`s under `@Transactional(readOnly=true)`, so the jsonb typed handlers stay on
  the entity-CRUD route and there is no same-name shadowing risk (the memory hazard is structurally
  unreachable here).
- **N+1 check on the doctor names**: ONE batched `SystemUserApi.listInternalByIds` call for the
  whole list's distinct signed-by uid set (UsReportHistoryServiceImpl.java:180-200); the directory
  fallback degrades to the empty list → names null (SystemUserApiFallback:24-27) — the
  registrar-column precedent, no throw route. Total queries per list: 1 orders + 1 reports + 1
  Feign; detail: 1 + 1 images. No N+1.
- **No redundant patient copy**: identity rides `exam_order.patient_snapshot` jsonb + the
  `exam_items` name snapshots + `accession_no` — the read JOINS the order aggregate, never copies
  patient data (the patient-domain decision).
- **Hard-DELETE sweeps**: provider tests hard-delete `system.rep_temp` rows
  (AuthRepTempInternalApiTests.java:219); history tests ride `UsReportFixtures.sweep`
  (hard DELETE, the batch-2/3 family).
- **Honest-empty fallback shape**: tree → empty list + WARN, content → null + WARN, both bands
  consumed correctly downstream (null envelope, null data, thrown transport all covered).

## Part 3 — TDD evidence
- RED (1 round, 22 assertion-level failures) accepted as reported: the faces described (HTTP 404
  on the missing `/api/v1/us/report-templates`, the `/{orderId}` mapping swallowing `history` as
  A0421, the security chain's 203 on the un-permitted internal family, the tampered-normal pin
  reproducing the exact hole) match the surfaces added; the GREEN-side corrections were test bugs
  only (the `data.overRangeFlags` hop, the tamper arithmetic, a `->`vs`->>` slip), reported
  honestly. The tamper arithmetic as landed is correct (verified above).
- Re-ran focused suites in the worktree (which carries the parallel session's additive kernel
  overload — expected per the brief): **Template 8/8, History 9/9, Lifecycle 19/19, Provider
  internal 4/4 — all green, 0 fail / 0 err** (surefire reports).
- Full reactor 714 / exit 0: reported from a worktree that INCLUDED the parallel session's
  uncommitted kernel overload, so it does not certify this commit standalone — see Critical#1
  (verified by detached-worktree compile: exit 1). The parallel session's own suites riding the
  count is disclosed in the report.

## Findings

1. **Critical — commit 7e1840b does not compile standalone.**
   `lumen-sev/lumen-us/.../impl/UsReportLifecycleServiceImpl.java:142-143` calls
   `reportContentValidator.computeOverRangeFlags(content, flagAnchor(stored, content))` (two args),
   but the committed kernel carries ONLY the one-arg signature
   (`lumen-sev/lumen-core/.../service/ReportContentValidator.java:47`,
   `impl/ReportContentValidatorImpl.java:48`) — verified by compiling `-pl lumen-us -am` in a
   detached worktree at 7e1840b: **exit 1**, javac "实际参数列表和形式参数列表长度不同". The reported
   exit-0 reactor ran in a worktree carrying the parallel session's UNCOMMITTED kernel overload;
   the parallel-session file discipline excluded the provider while committing its consumer.
   Fix: land the kernel two-arg anchor overload (interface + impl + the validator pins) as part of
   this batch — the consolidation the report already schedules — OR make the call self-contained in
   the lifecycle impl (one-arg compute on the anchor document with positional grafting). Either
   way the batch must build at its own commit before `/opsx:archive`.
2. **Minor — the anchor's residual window is wider than declared.**
   Verbatim persistence means any tampered save's normals persist and become the NEXT save's anchor
   once the structure still matches (the "server-held copy" is client-mutable), so a tamper
   converges after one save rather than being pinned to the first-save window
   (UsReportLifecycleServiceImpl.java:133-137 + the verbatim `saveDraftLocked`). Honest paths are
   exact and the flag is advisory/self-displayed — no behavior change requested; correct the
   residual-window wording in batch4-report deviation (a) and the `flagAnchor` javadoc so the final
   consolidation judges the true window.
3. **Minor — same-name mode silently drops walk-in orders when patUid is supplied.**
   `UsReportHistoryServiceImpl.java:157-160`: `.ne(ExamOrder::getPatientUid, selfUid)` also filters
   `patient_uid IS NULL` rows (SQL NULL comparison), so a same-name WALK_IN order's COMPLETED report
   never appears in 同名检查, while a name-only call (no patUid) would include it. Fix (one line):
   `.and(w -> w.ne(ExamOrder::getPatientUid, selfUid).or().isNull(ExamOrder::getPatientUid))` — or
   record walk-in exclusion as the intended semantics.
4. **Minor — private templates are unreachable from the writing surface (product follow-up).**
   The machine read carries no session identity, so PUBLIC-only is structurally forced and leak-free
   (verified above), but the doctor's own private templates (which the console tree serves,
   exam-setting/spec.md:300-305) can never be applied at the report page in v1. Not a batch defect —
   the spec's Template Aggregation scenarios are met — but record the identity-relay follow-up in
   the coordination doc if the drawer is expected to offer private templates.
5. **Observation (no action)** — `sameStructure` keys on measure label only (not code), so a code
   swap under an unchanged label rides the stored normal for the swapped measure
   (UsReportLifecycleServiceImpl.java:238-247). Advisory, self-displayed, adversarial-only; fold
   into the Minor#2 wording if ever revisited.

## Verdict
NEEDS_FIXES — one Critical (standalone compile break; fix = land the kernel overload in the batch
or make the call self-contained), two one-line Minors, two record-only Minors. All four Scenarios
and the flags alignment are semantically sound; re-run the focused suites after the fix commit and
proceed to the final-review consolidation.

---

# Re-verification (fix commit 24f8bea, 2026-12-03)

Reviewer verdict: **NEEDS_FIXES** — the Critical and all three actionable Minors from the batch-4
review resolve cleanly (verified independently), but the fix commit introduced ONE new Important
regression: the rewritten kernel `isOverRange` dropped the batch-1 `measure == null` guard, so a
null element inside a submitted `measures` JSON array now NPEs the draft autosave where 7e1840b
answered a graceful no-flag. One-line restore; everything else is approved as landed.

## Critical#1 (standalone compile) — RESOLVED, independently verified
- 24f8bea owns and commits the two-arg `computeOverRangeFlags(content, normalAnchor)` overload
  (`lumen-sev/lumen-core/.../service/ReportContentValidator.java:48-76` +
  `impl/ReportContentValidatorImpl.java:49-79`), one-arg delegating with a null anchor.
- Detached-worktree compile of 24f8bea (`mvnw -pl lumen-us -am compile`): **exit 0**.
- The pins cover the two-arg semantics on all four faces: anchor normal governs positionally over
  a tampered echo (UsReportContentValidatorTests:169-183), an anchor null normal never flags
  (:186-196), positions beyond the anchor's shape fall back to the document's own normal with the
  anchor VALUE never read (:199-225), and a null anchor is byte-equivalent to the one-arg face
  (:228-240). The fallback contract test (3, split-honest-empty/null semantics per the
  SystemRoomApiFallbackContractTest precedent) and the Feign registration pin (our
  `SettingRepTempApi` on the clients list) both verify.
- Re-ran the suites: the three pure-unit suites green in a detached worktree (3+1+15); in the main
  worktree at 24f8bea (lumen-sev clean — no parallel-session attribution left) the WHOLE lumen-us
  module ran green: 28 suites / 222 tests / 0 fail / 0 err, including validator 15, fallback
  contract 3, registration 1, template 8, history 9, lifecycle 19. (The detached worktree cannot
  run DB-backed suites by design — the gitignored `.env-test.local` is not copied there; the
  three setup errors seen there were that explicit fail-loud, not test failures.)

## Minor#2 (anchor residual window wording) — RESOLVED
All three sites now say the honest shape: the anchor is the PREVIOUS save's stored document and
TRAILS one save behind; a tampered save that persists converges into the anchor from the next
same-structure save onward; never a permanent template pin (`UsReportLifecycleService.java:71-78`,
`UsReportLifecycleServiceImpl.java:123-131,192-214`, kernel interface javadoc
`ReportContentValidator.java:51-60`). Code semantics unchanged (javadoc-only diff).

## Minor#3 (same-name walk-in exclusion) — RESOLVED as INTENTIONAL, reasoning verified sound
The V1 DDL fact checks out: `patient_uid integer NOT NULL`
(`lumen-sev/lumen-us/.../db/migration/V1__exam_kernel_registration.sql:29`) — no NULL-patUid row
can exist in us.exam_order, so the `.ne` NULL-filtering is vacuous and my walk-in concern's
premise was factually wrong for this table. The intentional-exclusion recording (an identity-less
row is not a patient for the compare drawer) is sound.

## Minor#4 (private templates unreachable at the writing surface) — RESOLVED
Recorded in the coordination doc Decisions Log (openspec/coordination/us-report-workflow.md,
2026-12-03 entry) as the v1 final state with the identity-relay follow-up named.

## NEW Finding

1. **Important — the fix commit dropped the batch-1 `measure == null` guard in the kernel
   validator.** `ReportContentValidatorImpl.isOverRange(measure, anchorMeasure)`
   (lumen-sev/lumen-core/.../impl/ReportContentValidatorImpl.java:89-93 at 24f8bea): the normal now
   resolves as `anchorMeasure != null ? anchorMeasure.getNormal() : measure.getNormal()` with NO
   null-measure guard — where 7e1840b's committed code opened with
   `if (measure == null || measure.getNormal() == null || ...) return false`. Two NPE faces:
   (a) a null element in the document's measures array with no anchor measure at the position →
   `measure.getNormal()` NPE; (b) a null document measure under a non-null anchor measure with a
   range normal → passes the normal check → `measure.getValue()` (line ~97) NPE. Reachable with a
   hand-crafted authenticated draft body (`{"measures":[null,...]}` — Jackson yields a null list
   element) or a frontend bug serializing an undefined into the measures array: the draft autosave
   answers 500 where the batch-1 face answered a graceful no-flag. Unpinned (the four new pins and
   the 15-test validator suite all use well-formed documents — the suite stays green, which is why
   this survived). Fix (one line): restore the guard at the top of `isOverRange` —
   `if (measure == null) return false;` (a null document measure has no VALUE to test, so it never
   flags regardless of the anchor) — plus optionally one pin feeding a null measures element
   through both faces.

## Verdict
NEEDS_FIXES — one Important (restore the dropped `measure == null` guard + a pin); Critical#1 and
Minors#2/#3/#4 all resolve. After the one-line fix lands, this batch is APPROVED-ready for the
final-review consolidation (the flags-anchor home decision — lifecycle-local vs the kernel
overload — is already settled: the kernel overload IS the home, committed and pinned).

---

# Final verification (regression fix 13cc11d, 2026-12-03)

Reviewer verdict: **APPROVED** — batch 4 (tasks 4.1–4.4) closes with 7e1840b + 24f8bea + 13cc11d
taken together as the batch's commit set.

- **Guard placement verified right**: `if (measure == null) return false;` is the FIRST statement
  of `isOverRange` (ReportContentValidatorImpl.java:97-99 at 13cc11d) — before BOTH dereference
  points (the anchor-normal ternary `anchorMeasure != null ? anchorMeasure.getNormal() :
  measure.getNormal()` AND the later `measure.getValue()`). One early return closes both NPE faces
  with the batch-1 semantics (a null document measure has no testable value → never flags,
  regardless of the anchor).
- **The pin drives both faces**: `nullDocumentMeasuresNeverFlagOnEitherFace`
  (UsReportContentValidatorTests.java:241-265) feeds a `measures:[null]` document through face (a)
  one-arg (null anchor → the `measure.getNormal()` face) AND face (b) with the `content(1)` anchor
  whose measure carries a RANGE normal (verified: helper builds `normal("range","19","40")`) — so
  face (b) really reaches the `measure.getValue()` dereference, not a benign normal-missing exit.
  Both faces assert one positional entry (the positional contract survives the null element) with
  `overRange = false`. RED-first claim credible — the two faces map 1:1 onto the two dereference
  points of the pre-fix code.
- **Null audit of the whole anchor-sourced path** (committed blob walked): document null / sections
  null → empty; document section element null or measures list null → skip; null anchor →
  anchorSections null → document path; anchor section out-of-range or null element → guarded
  (`s < size && get(s) != null`); anchor measures list null → guarded; anchor measure out-of-range
  → guarded; a null ANCHOR measure element → falls to the document path, never dereferenced;
  `normal == null` → false; `normal.getMax()/getMin()` null-checked at the comparisons; document
  value null/blank → false. NO remaining dereferenceable null on the two-arg path.
- **Independently re-proven**: detached-worktree compile of 13cc11d (`-pl lumen-us -am`) exit 0;
  main worktree at 13cc11d (lumen-sev clean) ran the validator suite 16/16 and the whole report
  family green — history 9 / lifecycle 19 / template 8 / image 19 / capture 10 / round-trip 2 /
  schema 7 / perms 3, 0 fail / 0 err.

Batch-4 finding ledger — all closed: Critical#1 (standalone compile) resolved by 24f8bea;
Important (null-measure guard regression) resolved by 13cc11d; Minors #2/#3/#4 resolved (honest
wording / intentional exclusion on the NOT NULL DDL fact / coordination Decisions Log); the #5
observation is subsumed by the restored guard + honest trailing-anchor wording. The flags-anchor
home is settled (the kernel overload, committed and pinned). Proceed to the final-review
consolidation and `/opsx:archive` per the change gate.
