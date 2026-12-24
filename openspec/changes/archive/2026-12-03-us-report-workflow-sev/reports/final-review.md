# Final Review: us-report-workflow-sev (cross-batch coherence + 挂账 dispositions)

Commit chain (dev-US, oldest → newest, all reviewed per batch):
`fc5edeb` (batch 1 foundation) → `fe262e2` + `ce86af3` (batch 2 lifecycle + follow-ups)
→ `6679a9a` + `118c84e` (batch 3 pool/images + follow-ups) → `7e1840b` + `24f8bea` +
`13cc11d` (batch 4 templates/history + follow-ups + null-guard).

Reviewer verdict: **APPROVED** — the 7-commit chain composes as ONE feature with no
seams; all four 挂账 items resolve (one verified implemented, one accepted-as-residual
with severity judged Minor, two correctly queued as archive-time edits with exact texts
below); all 7 delta Requirements carry implementing code AND tests (no L2 gaps); scope
is clean. lumen-sev working tree byte-clean at HEAD `13cc11d`; independent L1 compile
`-pl lumen-us -am` at HEAD: **exit 0** (log /tmp/final-review-compile.log). Two
non-blocking notes for verify.md (N1/N2 below).

## Part 1 — Cross-batch coherence (the chain as ONE feature)

### 1a. Lock-ordering discipline — COHERENT across batches
The batch-3 review hardened "us_report-row lock first, facts read after the grab"; every
later addition respects it and nothing regressed it:
- **enter** (batch 2, hardened `ce86af3`, survives batch 4 untouched): the upsert grab
  IS the serialization point, the order-fact read moved AFTER it
  (UsReportLifecycleServiceImpl.java:90-110 — the comment block documents the race it
  closed).
- **paste/unpin/reorder** (batch 3, fixed `118c84e`): `selectOrderIdForUpdate` precedes
  `requireOwnerInDiagnosis` in ALL THREE methods (UsReportImageServiceImpl.java:73/106/124).
- **pool-delete cascade** (batch 3): the row lock precedes the `pasted` read
  (UsCaptureServiceImpl.java:137-140), so a committed concurrent paste is always in the
  cascade set.
- **batch 4 additions introduce NO new lock-takers**: `readInstance` is
  `@Transactional(readOnly=true)` (UsReportLifecycleServiceImpl.java:315-323); template
  aggregation and history list/detail are read-only joins that never touch
  `us_report.lock_*` and never call `selectOrderIdForUpdate`
  (UsReportHistoryServiceImpl.java:71-72,128-129 — readOnly on both). Lifecycle writes
  and image writes serialize on the SAME single us_report row (by order_id) — no second
  lock resource exists, so no cycle is possible. Verdict: one uniform discipline.

### 1b. Error-shape family (A0400/A0440) — CONSISTENT
- **A0440** = the report-surface OPERATION conflict family, exclusively via the shared
  `UsReportRefusals` (batch-3 extraction): `missingInstance` (A0440
  请先进入报告页, UsReportRefusals.java:34-37) and the status-aware `conflict`
  (free-lock / foreign-owner-编写 with owner+moment / foreign-owner-签发 on
  COMPLETED|PRINTED / own wrong-stage, UsReportRefusals.java:47-69) — one source of
  truth backing the lifecycle AND the image writes; `readInstance` answers the SAME
  A0440 shape as paste for the identical never-entered condition (batch-3 Minor#3
  alignment, UsReportLifecycleServiceImpl.java:317-321).
- **A0400** = the referenced-thing/parameter family: file empty/whitelist, order missing,
  capture missing/not-of-order, image missing, reorder-set invalid, blank modality,
  unavailable template (fail-closed), history missing scope, history report missing /
  non-COMPLETED. The A0440-vs-A0400 split is stable: A0440 always says something about
  the report surface's enter-first/lock state; A0400 always says an argument names
  nothing usable. No controller invents a third shape; no literal HTTP 409/404 anywhere
  (the house HTTP-200 A-class envelope, errors spec — adjudicated in batches 2 and 4).

### 1c. Perms family coverage — NO endpoint missed
V63 seeds exactly 8 nodes (V63:37/46/55/64/73/82/91/100 = enter/draft/submit/abandon/
capture/paste/order/history). The landed surface is 15 endpoints across 3 controllers,
every one behind a seeded node (grep-verified 15/15 @PreAuthorize):
- UsReportController: enter :84, draft :96, submit :109, abandon :121, instance-read
  :135→`us:report:enter`, paste :149 / unpin :162→`us:report:paste`, reorder :176→
  `us:report:order`, history :194 / history-detail :209→`us:report:history`.
- UsCaptureController: upload :55 / list :67 / delete :79→`us:report:capture`.
- UsReportTemplateController: tree :57 / apply-content :71→`us:report:enter`.
The three reads without dedicated nodes (instance-read, template tree/apply) ride
`us:report:enter` and the detail rides `us:report:history` — the deviations reviewed and
approved in batches 3/4; the spec's family list names no read/template node either, so
the seeds and the spec agree. No un-permitted endpoint exists.

### 1d. Test-suite naming/idiom — CONSISTENT
`UsReport*ApiTests` for real-HTTP surfaces (lifecycle 19 / capture 10 / image 19 /
history 9 / template 8), `UsReport*Tests` for unit/migration suites (validator 16 /
round-trip 2 / schema 7 / perms 3), `UsReportFixtures` + the disjoint operator-clone
families (`itus3_`/`itus3b_`/`itus3c_`/`itus3d_`), hard-DELETE sweeps keyed on the USRPT
band, @MockBean Feign seams with fallback contract tests (`SettingRepTempApiFallbackContractTest`
mirrors the `SystemRoomApiFallbackContractTest`/`SystemUserApiFallbackContractTest`
precedents) and the Feign registration pin in `UsApplicationFeignRegistrationTests`. The
amended `UsWorklistMenuSeedTests` no-F assertion now requires the 诊断 page's live F
children to carry ONLY `us:report:*` (supersession comment in place) — coherent with V63.

## Part 2 — 挂账 dispositions

### (a) 双实现合并 (batch-4 reconcile flag) — RESOLVED, one implementation
The consolidation HAPPENED; verified end-to-end:
- The lifecycle anchor home CALLS the kernel two-arg overload — the only
  `computeOverRangeFlags` call site in main code
  (UsReportLifecycleServiceImpl.java:144-145, `computeOverRangeFlags(content,
  flagAnchor(stored, content))`).
- The kernel overload (committed by `24f8bea`, guarded by `13cc11d`) is a PURE
  positional computation with NO structure-selection logic of its own
  (ReportContentValidatorImpl.java:53-81; `isOverRange` :91-119 opens with the restored
  `measure == null` guard at :97-99).
- The anchor-SELECTION policy (`flagAnchor`/`sameStructure`) lives in exactly ONE home —
  the lifecycle impl (UsReportLifecycleServiceImpl.java:214-254). Repo grep: no second
  anchor/selection implementation anywhere in lumen-core/lumen-us main code.
- The batch-1 one-arg signature survives as a delegating overload
  (ReportContentValidatorImpl.java:48-50) — the never-modify rule honored by
  overloading, still exercised by the validator pins.
So: one computation (kernel), one selection (US service), zero duplication. The honest
trailing-anchor javadoc and the null-measure pin (`nullDocumentMeasuresNeverFlagOnBothFaces`)
are in the committed tree.

### (b) enter upsert DO-UPDATE branch `update_by` — STILL OPEN; severity MINOR, accept
Verified open: `acquireEnterLock`'s DO-UPDATE SET list carries
`lock_owner_uid/lock_at/status/update_time` but NOT `update_by`
(ReportInstanceMapper.java:49-53), while the three owner-only writes stamp
`update_by = #{operatorUid}` (:73, :93, :111 — the `ce86af3` fix).
**Judgment — it does not matter functionally.** The DO-UPDATE fires only on re-enter
(the guard admits free-or-own locks only); every subsequent state-changing write
(draft/submit/abandon) stamps update_by with the acting operator; the acting operator is
ALREADY recorded on the row by `lock_owner_uid` + `lock_at` (and `create_by` on the
insert branch). The only exposed face is an enter-with-no-follow-up-write leaving a
stale update_by beside a fresh update_time — an audit-cosmetic residue on an
already-operator-attributed row, not a missing identity trail.
**Disposition: accept as a recorded residual** — carry into verify.md as an accepted
observation. The optional one-liner (`update_by = EXCLUDED.lock_owner_uid` added to the
DO-UPDATE SET list) may ride any later commit that touches this mapper; it is NOT worth
gating the archive (no test pins the absence; adding it later is behavior-additive).

### (c) tasks 5.3 / 5.4 — correctly scoped as archive-time edits; exact texts
Both live as unchecked section-5 checklist items (tasks.md:40-41) and both were
explicitly assigned to the orchestrator side (batch-1 review Important#1: the backend
agent must not touch openspec/specs). Correct placement. The EXACT edits verify.md must
carry as archive commitments:

**5.3 — us-station no-F invariant supersession (2 lines, 1 file:**
`openspec/specs/us-station/spec.md`**):**
- :267 (Requirement: Menu and Perms Seed, the 诊断列表 C page clause) — currently
  "permission family, NO new F button nodes, sort 2)". Reword to carve out the report
  family, e.g.: "permission family, NO new `us:order` F button nodes (the report
  workflow's `us:report:*` family binds under this page via the exam-report
  capability's V63 seed, user ruling 2026-12-02), sort 2)".
- :286 (Scenario: Worklist page joins the US workstation tree, the THEN clause) —
  currently "`worklist`, perms `us:order:list`, no F children)". Reword to: "no
  `us:order` F children (the `us:report:*` family rides the exam-report delta)".
- Keep the V58 migration semantics intact (V58 itself seeds no F rows; V63 is the
  separate later migration — the text describes the CURRENT menu state, so the two
  lines must acknowledge the V63 family, not delete the no-F history). Add the usual
  `<!-- synced from: us-report-workflow-sev -->` marker per the two existing synced-from
  comments (:280, :288).

**5.4 — enter-skeleton wording alignment (1 scenario + 1 requirement, in the delta spec**
`openspec/changes/us-report-workflow-sev/specs/exam-report/spec.md`**):**
- :26-29 (Scenario: Entering the report page acquires the lock and starts the exam) —
  the THEN's "a report instance skeleton initialized from the order's exam-item template
  chain (content sections built from the template measures, empty values,
  findingsText/impression empty)" is superseded by the implemented semantics (batch-2
  deviation (a): no exam-item→template binding exists; ruling #9 makes the apply
  client-driven). Reword to: "a report instance skeleton carrying the EMPTY v1 content
  document (`{version:1, sections:[]}`, findingsText/impression unset)".
- :157-178 (Requirement: Template Aggregation for the Writing Surface) — merge the
  skeleton semantics: the applied template's sections arrive ONLY through the
  client-driven apply (the confirm-before-overwrite merge, ruling #9); the enter
  skeleton NEVER depends on the template Feign read. One sentence in the requirement
  body (or its apply scenario) suffices; the apply scenario's own wording
  (:173-178) already matches the implementation.
- Optional companion touch (not required by the archive flow): the coordination
  contract table row (openspec/coordination/us-report-workflow.md:40) says
  "不存在则按模板骨架初始化" — the same stale wording; one line.

## Part 3 — Spec L2 pre-check (7 Requirements → code → tests → gap)

| # | Requirement | Implementing code | Tests | Gap? |
|:--|:--|:--|:--|:--|
| 1 | Report Instance Lifecycle (5 scenarios) | UsReportLifecycleServiceImpl (enter/saveDraft/submit/abandon) + ReportInstanceMapper conditional SQL (acquireEnterLock/saveDraftLocked/signOnSubmit/releaseOnAbandon) + UsReportController + kernel state machine + stampExamStartIfAbsent | UsReportLifecycleApiTests 19 (all 5 scenarios + IN_EXAM entry, 首次置位 keep, owner re-enter, non-owner refusals, perm gates, post-grab recheck pins) | NONE — the enter-scenario skeleton WORDING is the queued 5.4 archive edit |
| 2 | Report Content Model (2 scenarios) | ReportContent/Section/Measure + KernelJsonbTypeHandler (autoResultMap) + assertContentVersion + verbatim saveDraftLocked | UsReportContentRoundTripTests 2 + UsReportContentValidatorTests 16 (version pin; null-measure guard both faces) + lifecycle draft pins (verbatim round-trip, unknown-version refusal, over-range envelope) | NONE — unit/normal read-only anchors hold on honest paths; the adversarial verbatim-persistence residual was adjudicated at batch-4 review (Minor#2), settled — not re-litigated here |
| 3 | Capture Staging Pool (2 scenarios) | UsCaptureServiceImpl (upload/list/delete) + UsCaptureController + FileUtils convention | UsReportCaptureApiTests 10 (免锁旁路 foreign-lock upload+list pin, survive-abandon-re-enter pin, whitelist, anonymous read-back, perm gates) | NONE |
| 4 | Report Image Paste and Ordering (3 scenarios) | UsReportImageServiceImpl (paste/unpin/reorder, lock-first) + cascade in UsCaptureServiceImpl.delete + partial unique index V62:60 | UsReportImageApiTests 19 (idempotent re-paste, appends, 补洞 renumber, exact-set reorder, cascade hole-free under held lock, interleave + twin-paste pins, perm gates) + capture cascade pins | NONE |
| 5 | Cross-Order History Read (2 scenarios) | UsReportHistoryServiceImpl (listHistory/readDetail, readOnly) + UsReportController /history + /history/{reportId} + V64 expression index | UsReportHistoryApiTests 9 (own-patUid all-modality newest-first, same-name exclusion, no-side-effect detail, missing-scope refusal, perm gates) | NONE |
| 6 | Template Aggregation (2 scenarios) | UsReportTemplateService/Impl + SettingRepTempApi (+fallback) + provider InternalRepTempController/RepTempService internal reads + InternalRepTempApiWebConfig (X-Internal-Key fail-closed) | UsReportTemplateApiTests 8 (tree pass-through, honest-empty degrade both bands, apply fail-closed both bands, blank-modality) + AuthRepTempInternalApiTests 4 + fallback contract 3 + Feign registration pin | NONE |
| 7 | Report Perms Seed (1 scenario) | V63__us_report_perms_seed.sql (8 nodes, ids 900-907, ON CONFLICT DO NOTHING, admin grant, setval tails) | UsReportPermsSeedTests 3 (first application, re-run no-op + operator-edit survival) + UsWorklistMenuSeedTests amendment | NONE |

**No requirement lacks implementing code or tests.** The only spec-vs-code tension is
the enter-skeleton wording, which is exactly tasks 5.4's queued archive edit — a wording
sync, not a missing implementation.

## Part 4 — Scope discipline — CLEAN
- Print: ZERO endpoints/mechanisms built; the only "print" hits are javadoc references
  to numberNo driving the FUTURE print layout (ruling #8 honored — tile entry only).
- No video/recording tables (V62 = exactly us_report/us_report_image/us_capture_file);
  no audit-chain fields (提交即签 terminal).
- Migrations: exactly V62/V63/V64 appended to the us ledger, V64 the live tail.
- The one additive mechanism beyond the brief — the numbering serialization row lock
  (batch-3 deviation (f)) — is the concrete duplicate-numberNo/paste-vs-cascade
  interleave fix, reviewed and approved. The YAGNI refusals held (no pre-enter-token
  column, no business size cap, no disk GC).
- No spec promise without implementation (table above); no feature beyond the spec.

## Non-blocking notes for verify.md
1. **N1 (accepted residual)**: the enter DO-UPDATE `update_by` gap — record as accepted
   (Part 2b); the one-liner may ride any later mapper-touching commit.
2. **N2 (archive commitments)**: tasks 5.3 and 5.4 must land at/before `/opsx:archive`
   with the exact texts in Part 2c; verify.md's L2 rows for Requirement 1 and the
   us-station Menu-and-Perms-Seed supersession should reference them.

## FINAL: **APPROVED**
Proceed to verify.md (tasks 5.1 reactor run in flight; L1 independently re-proven here
at HEAD `13cc11d`: `-pl lumen-us -am compile` exit 0). Focused-suite green evidence at
HEAD carries from the batch-4 final verification (validator 16 / history 9 / lifecycle
19 / template 8 / image 19 / capture 10 / round-trip 2 / schema 7 / perms 3, 0 fail /
0 err) — not re-run by this review (the parallel reactor run owns task 5.1).
