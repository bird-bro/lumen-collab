# Batch 3 Review: us-report-workflow-sev tasks 3.1–3.4 incl. 3.1b (capture staging pool + report images + instance read)

Commit: 6679a9a (single commit — `git show 6679a9a --stat` is 22 files, all batch-owned plus the
batch report; parallel-session files NOT in scope; working tree byte-matches the commit for `lumen-sev/`)
Reviewer verdict: **NEEDS_FIXES** — all six pool/image Scenarios and the 3.1b read are implemented,
pinned, and re-verified green at HEAD (10+16+17 across the three report suites, 0 fail / 0 err), and
the four scrutinized deviations verify sound EXCEPT two Important correctness findings in the
image-write service (a guard TOCTOU that re-opens the very "signed report cannot mutate its paste
set" invariant deviation (a) claims, and a PG-invalid race backstop advertised in the paste contract).
Both are small local fixes; the two Minors are shape/hygiene. No spec Scenario is unmet.

## Part 1 — Spec compliance (six pool/image Scenarios + the 3.1b read)

### Scenario coverage (26 new tests, real-HTTP through the security chain)
- **Staging capture bypasses the report lock**: C (second run-scoped operator, `itus3c_`) uploads AND
  lists while A holds the enter lock; row create_by=C, order token IN_DIAGNOSIS unchanged, lock pair
  stays A (UsReportCaptureApiTests.java:196-232). No code path in `UsCaptureServiceImpl` reads
  `us_report.lock_*` — the 免锁旁路 iron rule holds end to end.
- **Staging files survive abandon and re-enter**: pool lists post-abandon; re-enter surfaces the same
  pool row in `captures` (UsReportCaptureApiTests.java:332-356).
- **Pasting is idempotent per staging file**: duplicate paste answers 200 with the EXISTING row id,
  one live row via the V62 partial unique index (UsReportImageApiTests.java:107-141; index verified
  at V62__us_report_domain.sql:60 `WHERE deleted = 0`). Appends at max+1 pinned with out-of-order
  paste order and numberNo-ascending read (:144-175).
- **Drag reorder persists the batch sequence**: [i3,i1,i2] → 1,2,3 in one tx, next read returns the
  new order (UsReportImageApiTests.java:386-427); subset/unknown/duplicate each refuse A0400 with
  nothing written (:430-466) — deviation (b) verified sound and house-consistent (A0400, same family
  as 采图不存在/贴图不存在).
- **Deleting a pasted staging file cascades**: pool delete under a HELD lock answers 204, capture row
  and its pasted image gone, survivors 1..N hole-free, read endpoint mirrors (UsReportCaptureApiTests.java:280-327).
- **Unpin keeps the staging file**: image row hard-gone, pool row alive and still listed
  (UsReportImageApiTests.java:265-292); 补洞 renumber pinned (:295-323).
- **3.1b instance read** (coordination contract table row `GET /api/v1/us/reports/{orderId}` —
  batch-2-review Important#1's unscheduled face, now closed): content + paste list numberNo ascending
  + pool at IN_DIAGNOSIS and after abandon; a NON-OWNER reads while A holds the lock with lock pair +
  token byte-unchanged (UsReportImageApiTests.java:490-560). Gated `us:report:enter` (V63 seeds no
  dedicated read node; the family list in the spec names none either — consistent).
- Perm gates: capture 203/A0301 × 3 (UsReportCaptureApiTests.java:361-386), read/paste/unpin/reorder
  203/A0301 × 4 (UsReportImageApiTests.java:565-597). Perm strings match V63 exactly (V63:73/82/91).

### Declared deviations scrutinized
- **(a) owner+IN_DIAGNOSIS guard family on image writes — SOUND in principle, with one hole
  (Finding 1).** The spec's image scenarios carry no lock qualifier, but the paste set is the report's
  formal document; without the guard any `us:report:paste` holder could mutate a SIGNED report after
  提交即签 — contradicting the lifecycle requirement's owner-only draft/submit semantics (提交即签).
  The pool stays fully lock-free (spec-mandated), and the cascade-on-pool-delete is correctly
  UNpinned (the spec scenario carries no status qualifier; gating the pool delete would breach the
  免锁旁路). The direct-unpin (stage-pinned) vs cascade-removal (unpinned) asymmetry is deliberate
  and coherent. No conflict with any ruling (#4 两段式, #5, #15).
- **(b) reorder requires the exact live set — SOUND.** The spec pins only the happy path, but a
  partial batch would create holes violating the same requirement's 1..N contract or silently drop
  images. Error shape A0400, house-consistent.
- **(c) upload validates order existence — SOUND.** One selectById; existence is not a lock check.
- **(d) void-delete 204 envelope — VERIFIED.** `void` return → GlobalResponseAdvice null branch →
  `R.ofSuccess()` (framework/global/GlobalResponseAdvice.java:49-54) whose no-arg form sets
  `code = 204` (common/core/R.java:65-68) — the SearchFilterController shape as claimed.
- **(e) upload response = the pool item** — the contract table names no response shape; fine.
- **(f) FOR UPDATE serialization — transactional and deadlock-free, with two ordering defects
  (Findings 1 and 2).** Every caller is `@Transactional`; the lock target is the single
  `us_report` row by order_id (`ReportInstanceMapper.selectOrderIdForUpdate`, additive, name-unique).
  Lock ordering is uniformly us_report-row-first → image-rows-second across paste/unpin/reorder/
  cascade; lifecycle enter/submit/abandon take the same row's lock only via their conditional UPDATE
  and never touch image rows — no cycle exists. The pool delete takes the lock FIRST then reads
  (UsCaptureServiceImpl.java:137-140), so a committed concurrent paste is always included in the
  cascade's `pasted` read.
- **(g) per-JVM temp `upload.home` in the shared test base — one-context discipline PRESERVED.**
  It is a dynamic property on `UsIntegrationTestBase` (UsIntegrationTestBase.java:74-82, :188-190),
  inherited by every suite in the ONE shared context; the OrgLogoUploadTests dedicated-boot shape
  was NOT duplicated; the focused re-run booted cleanly with all suites.
- **(h) explicit pool list order (id ascending)** — a real (if latent) batch-2 gap; no batch-2
  assertion pinned pool order (UsReportLifecycleApiTests pins counts only, :194/:686).

### Storage convention 1:1 — VERIFIED
`UsCaptureServiceImpl.upload` mirrors `lumen-system` CommonController D4 shape line-for-line
(non-empty → extension whitelist case-insensitive on the ORIGINAL filename → A0400, nothing
persisted; the business cap correctly NOT invented — the endpoint contract pins none): CommonController.java:64-88
vs UsCaptureServiceImpl.java:80-107. `FileUtils.uploadFile(file, prefix + /yyyy/MM/dd, home)` same call form
(CommonController.java:78-79). Config touch minimal: only `upload.home`/`upload.capture` keys + comment
in lumen-us application.yml (the multipart 5MB/10MB ceiling copied 1:1 from lumen-system's block,
lumen-system application.yml:31-38, and stated in the comment); NO framework change needed —
WebMvcConfig reads `upload.home` generically (WebMvcConfig.java:39-54) and SecurityConfig already
permits GET /profile/** (SecurityConfig.java:109). Disk tree mirrors URL tree; upload-row → anonymous
read-back pinned byte-count-exact (UsReportCaptureApiTests.java:137-145). `.gitignore` widening is the
minimal 1-line `lumen-sev/*/upload/`.

## Part 2 — Code quality
- naming.md: interface + `impl/` pairs (`UsCaptureService`/`UsReportImageService` + impls), stateless
  collaborators in `service/support/` (UsReportRefusals / UsReportImageNumbering / UsReportViews),
  `@author birdbro` on every new class, English-only. Same-package `{@link}`s FQN'd where required.
- Lombok pairing: `ReportImagePasteRequest` carries `@Data @Builder @AllArgsConstructor
  @NoArgsConstructor` (the memory-room rule); kernel entities already paired.
- Mapper additive: `hardDeleteById` ×2 / `hardDeleteByCaptureFileId` / `selectOrderIdForUpdate` —
  no name shadows a `BaseMapper` statement (batch-2 same-name hazard clear); the deleted javadoc
  "NO custom methods yet" honestly rewritten.
- Hard-DELETE discipline: all removals physical via raw SQL; fixture sweep hard-deletes
  us_report_image / us_capture_file / us_report before the kernel rows, operator clones swept
  (`itus3c_`/`itus3d_` families disjoint from `itus3_`/`itus3b_`).
- Hutool: FileUtil.extName / CollUtil.isEmpty / BeanUtil.copyProperties(src, dest, true) / DateUtil —
  house idiom held; no hand-rolled equivalents.
- Additive DI on `UsReportController` (`@Autowired` field per the LogController precedent, batch-2
  constructor byte-identical) — documented in javadoc.
- REFACTOR extraction (`UsReportRefusals`/`UsReportViews`) is behavior-preserving for the lifecycle
  suite — verified by the re-run (17/17 green, surefire XML below); the pool-order delta is the only
  face change and no batch-2 pin contradicts it.

## Part 3 — TDD evidence
- Counts verified against the surefire XML at HEAD: UsReportCaptureApiTests tests=10, errors=0,
  failures=0; UsReportImageApiTests tests=16/0/0; UsReportLifecycleApiTests tests=17/0/0 — exactly the
  report's 10+16+17 (grep found no `@Disabled`; the raw `grep -c @Test` overcounts via `@TestInstance`).
- RED 25 fail + 1 err: historical, not re-provable post-hoc; plausible (all 26 target only the new
  surfaces; the two disclosed RED-phase corrections are test-side). Accept as declared.
- Focused re-run at HEAD (this review): `mvnw -pl lumen-us -am test -Dtest='UsReportCaptureApiTests,
  UsReportImageApiTests,UsReportLifecycleApiTests'` → exit 0, 43 tests green (log /tmp/batch3-review-run.log).
  The lifecycle 17/17 confirms the "byte-identical refactor" claim. Module-194 / reactor-678 claims
  are consistent with these counts and were not re-run (nothing smelled wrong).

## Findings

1. **Important — the image-write guard is check-then-act: the owner+IN_DIAGNOSIS read happens BEFORE
   the serialization FOR UPDATE, re-opening the hole deviation (a) exists to close.**
   `UsReportImageServiceImpl.paste` reads the guard first (UsReportImageServiceImpl.java:67) then takes
   the row lock (:69); same in `unpin` (:106 vs :108) and `reorder` (:124 vs :129). A paste/unpin/
   reorder whose guard SELECT lands before a concurrent same-owner submit/abandon commits passes on
   stale state, then waits on the FOR UPDATE, then mutates the paste set of a COMPLETED (signed) or
   reopened report — exactly the "signed report cannot mutate its paste set" invariant deviation (a)
   declares, broken by the same operator's own concurrent actions (double-fire paste + 完成, a retried
   request racing the submit). This also breaks the house discipline batch 2 itself set: enter moves
   the order-fact read AFTER the grab because "the pre-grab state can be stale"
   (UsReportLifecycleServiceImpl.java:92-97), and the pool delete already locks first
   (UsCaptureServiceImpl.java:137). Fix: move `reportInstanceMapper.selectOrderIdForUpdate(orderId)`
   ABOVE `requireOwnerInDiagnosis` in all three methods (READ COMMITTED re-snapshots the guard's
   SELECT after the lock is held; lifecycle predicate fairness is unaffected — the foreign-owner
   refusal still fires off the fresh row). Three-line reorder, no test change required.

2. **Important — the DuplicateKeyException "race backstop" cannot deliver its promise on PostgreSQL;
   delete it and re-word the claim.** UsReportImageServiceImpl.java:91-97 catches the unique-violation
   and continues the SAME transaction, but on PG any statement ERROR aborts the transaction
   (subsequent commands fail 25P02) — the follow-up `viewOf` SELECTs would 5xx, not answer the
   promised no-op-200 (Spring holds no per-statement savepoint here). Today the branch is unreachable
   (every paste serializes on the FOR UPDATE, so the twin's `existing` read sees the committed row and
   skips the insert), which makes it dead code advertising a guarantee it cannot keep — dangerous
   because interface javadoc (UsReportImageService.java:31 "the live-row partial unique index is the
   backstop"), the impl comment, the commit message, and the batch report all point future readers at
   the index as the concurrency guard. Fix: drop the try/catch (an unexpected violation then surfaces
   as an honest rollback/500) and re-attribute the race safety to the FOR UPDATE serialization in
   those four texts.

3. **Minor — the 3.1b never-entered read refusal does not match its own declared shape.**
   `readInstance` delegates to `buildView`, which throws A0400 "报告实例不存在: order X"
   (UsReportLifecycleServiceImpl.java:228-230 → :237-243), while the added interface javadoc
   (UsReportLifecycleService.java:109) and the batch report both promise "the missing-instance shape" —
   i.e. `UsReportRefusals.missingInstance` = A0440 "报告实例不存在（请先进入报告页）"
   (UsReportRefusals.java:34-37), the same shape the paste path answers for the IDENTICAL condition and
   the suite pins there (UsReportImageApiTests.java:184-187). No test pins the read refusal either way.
   Fix: one line — have `readInstance` throw `UsReportRefusals.missingInstance(orderId)` on the null
   instance (aligning the face), plus one pin assertion; or, if A0400 is preferred for reads, correct
   javadoc + report.

4. **Minor — `readInstance` runs without a transaction.** The view's three SELECTs (instance / images /
   captures) each autocommit separately (UsReportLifecycleServiceImpl.java:227-230); a concurrent
   pool-delete cascade commit landing between them can surface a transient images-vs-captures
   mismatch in the web's one read. Fix: `@Transactional(readOnly = true)` on the new method (new code —
   never-modify rule not implicated; the sibling lifecycle callers already run transactional).

## Verdict

NEEDS_FIXES — scoped to Findings 1 and 2 (both in `UsReportImageServiceImpl`, both local, both
test-preserving under the existing suites). Findings 3 and 4 are one-liners the fix commit can ride
along. The six spec Scenarios, the 3.1b read, the perms, and the storage convention all verify TRUE;
after the fix commit the batch is ready for verify.md without re-review of the untouched surfaces.

---

## Re-verification (2026-12-03, fix commit 118c84e — "the image review follow-ups")

Reviewer verdict: **APPROVED** — all four findings verified fixed in the code; the three
report suites re-run at HEAD (exit 0): capture 10 / image 19 (+3) / lifecycle 17, 0 fail /
0 err (surefire XML), matching the claimed counts; the reactor-681 claim is consistent with
these counts and the clean `-am` build. Single commit, 5 files, all batch-owned plus the
report append; working tree byte-matches for `lumen-sev/`.

1. **Important-1 (check-then-act) — FIXED in all THREE methods.** `selectOrderIdForUpdate`
   now precedes `requireOwnerInDiagnosis` in paste (UsReportImageServiceImpl.java:70-71),
   unpin (:104-106), and reorder (:122-124) — facts read after the grab, the batch-2
   discipline. The interleave pin `pasteRechecksTheGuardAfterTheSerializationRowLockHardens`
   (UsReportImageApiTests.java:145-204) is a faithful RED reproduction: the holder
   connection takes the us_report row lock uncommitted, the async real-HTTP paste blocks
   deterministically (pg_stat_activity `wait_event_type='Lock'` polling, no sleep guessing),
   the same-owner completion flips us_report+exam_order on the holder and commits — the
   pre-fix ordering would answer 200 with the image inserted onto the signed report; the
   fixed code refuses A0440 不在诊断中 with nothing persisted and the completion untouched
   (all asserted). GREEN verified in the re-run.
2. **Important-2 (dead PG-invalid catch) — FIXED fully.** The try/catch and the
   `DuplicateKeyException` import are deleted (UsReportImageServiceImpl.java:96); the race
   claim is re-attributed to the FOR UPDATE serialization in BOTH the interface javadoc
   (UsReportImageService.java:29-33 — "RACE SAFETY rides the serialization row lock … the
   pair index stays the idempotence KEY") and the impl class javadoc; repo grep finds no
   remaining backstop/DuplicateKeyException reference in the report domain. The 5-round
   concurrent twin-paste pin `twinPastesStayNoOpThroughTheSerializationRowLock`
   (UsReportImageApiTests.java:206-241) asserts both twins 200 and exactly one row per
   round — the report honestly notes this pin is behavior-preserving-guard, not RED-first
   (correct: the catch was dead code), guarding the serialization path the deletion relies on.
3. **Minor-3 (read refusal shape) — FIXED, exact shape.** `readInstance` now throws
   `UsReportRefusals.missingInstance(orderId)` (UsReportLifecycleServiceImpl.java:229-232) —
   the A0440 "报告实例不存在（请先进入报告页）" shape UsReportRefusals.java:34-37 defines, the
   same shape the paste path answers for the identical condition; pinned by
   `instanceReadRefusesANeverEnteredOrderWithTheMissingInstanceShape`
   (UsReportImageApiTests.java:591-604, A0440 + 请先进入报告页). `buildView`'s bare-A0400
   branch now serves only the post-write lifecycle paths (instance guaranteed present there).
4. **Minor-4 (read-only tx) — FIXED and effective.** `@Transactional(readOnly = true)` on
   `readInstance` (UsReportLifecycleServiceImpl.java:228) — the method is invoked through
   the Spring proxy from the controller, so the single-tx view assembly is real; the three
   SELECTs now share one snapshot. Verified by the re-run (the readOnly boundary boots and
   the read pins stay green).

Non-gating observation (no action required): the interleave pin's readiness probe
(`query LIKE '%FOR UPDATE%'` against pg_stat_activity) could match a FOREIGN concurrent
waiter under a parallel session sharing the test server, which in that rare case only
weakens the RED reproduction (the flip may commit before the paste's guard read) — the
fixed-code assertions remain correct either way (the paste is still serialized behind the
holder's lock, and every green-run assertion holds), so the suite cannot false-fail; noted
for awareness given the known parallel-session discipline.

Batch 3 is now ready for verify.md against the six pool/image Scenarios + the 3.1b read.
