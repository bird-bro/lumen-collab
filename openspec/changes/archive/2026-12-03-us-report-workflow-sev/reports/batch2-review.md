# Batch 2 Review: us-report-workflow-sev tasks 2.1-2.6 (report lifecycle HTTP surface)

Commit: fe262e2 (single commit; no parallel-session files in scope — `git show fe262e2 --stat`
is 11 files, all batch-owned; working tree still byte-matches the commit for `lumen-sev/`)
Reviewer verdict: **APPROVED** — the five lifecycle Scenarios are implemented, the four
declared coordination points all verify TRUE against the codebase, and the committed code
is thin-glue over kernel mechanics exactly as the design intends. One Important finding
gates the WEB batch (not this commit, not the sev archive); five Minors are queued /
optional hardening.

## Part 1 - Spec compliance (five Scenarios + four coordination points)

### Scenario coverage (13 tests, all real-HTTP through the security chain)
- **Enter acquires the lock and starts the exam**: enter asserts the instance view
  (status/lockOwnerUid/lockAt/empty v1 skeleton), the order token IN_DIAGNOSIS, and the
  fresh start moment ±60s (UsReportLifecycleApiTests:167-219); IN_EXAM entry variant
  (:222-236); 首次置位 keep with a preset MPPS moment (:239-254).
- **Second enter refused with owner identity**: A enter → B enter → A0440 msg carries
  A's uid AND the formatted lock moment, `data` null, order token unchanged, lock still A,
  then A submits successfully (:282-327). The brief's exact double-operator sequence.
- **Draft autosave**: verbatim round-trip (value/findingsText/impression + stored jsonb
  version/sections count), three positional flags asserting both shapes
  (:332-375); unknown-version refusal with nothing persisted against a PRIOR good draft
  (:378-397); non-owner draft refusal (:400-417).
- **Submit signs and completes**: signedBy=operator, signedAt present, order COMPLETED +
  instance COMPLETED/signed_by/signed_at in one transaction (:422-450); non-owner refusal
  leaves both tokens and no sign stamp (:453-473).
- **Abandon releases back to the queue**: lock pair cleared, order REGISTERED, instance
  content + pool + pasted images survive, re-enter reopens the SAME row id, pool/paste
  lists surface with numberNo ascending despite out-of-order seed (:478-541); non-owner
  abandon refusal (:544-564).
- Perm gates: tokenless 203 + A0301 × 4 actions, nothing written (:568-591). Perm strings
  match V63 exactly (V63:37/46/55/64 vs UsReportController.java:57/69/82/94).

### Coordination point #1 — enter skeleton = empty `{version:1, sections:[]}`: SOUND
- The data model genuinely has NO exam-item → template binding (V62 us_report carries
  none; rep_temp is modality-scoped multi-template), and the template Feign read is
  batch 4 — a template-measures skeleton is unimplementable in batch 2.
- Ruling #9 (套用 = client-driven rebuild with confirm-before-overwrite) makes the client
  apply the section source of truth; server-side section construction would contradict
  "writing surface cannot add/remove sections" being template-editor-owned.
- The spec delta's enter-scenario THEN ("content sections built from the template
  measures") is unsatisfied AS WRITTEN — the reconciliation is properly queued as
  **tasks.md 5.4** (merge the skeleton semantics into Template Aggregation at archive).
- The coordination contract's `GET /api/v1/us/reports/{orderId}` instance read is,
  however, scheduled NOWHERE — see Finding 1 (Important).

### Coordination point #2 — lock conflict as house-envelope A0440: SOUND
- `ERROR_A0440("A0440", "用户操作异常")` is an EXISTING copied constant
  (ExceptionEnum.java:161) — nothing invented, per the brief's own 勿发明新码 instruction.
- GlobalExceptionHandler maps BusinessException to HTTP 200 + code envelope
  (framework/global/GlobalExceptionHandler.java:48-56); the errors spec pins business
  errors to the `{code,msg,data:null}` envelope and contains NO 409 mapping anywhere
  (repo-wide grep over openspec/specs + the change dir: the only "409" hits are the brief
  wording and the deviation note itself). "HTTP 409 形态" = the conflict SEMANTIC is the
  correct reading; a literal 409 would have violated the house transport.

### Coordination point #3 — predicate split (enter=full predicate; draft/submit/abandon=
### owner-only + IN_DIAGNOSIS): SOUND, and NECESSARY
- The kernel machine's edge table makes **REGISTERED → COMPLETED a legal forward edge**
  (ExamOrderStateMachineServiceImpl.java:58-60 — "forward edges stay permissive"). Had
  submit kept the IS-NULL free-lock arm, a REGISTERED order with a free-locked report row
  could be signed and completed outright — the unsigned-completion hole the report names.
- All three owner-only writes carry `lock_owner_uid = :me AND status='IN_DIAGNOSIS'
  AND deleted = 0` (ReportInstanceMapper.java:75/95/113), so a REGISTERED (post-abandon)
  or never-entered order cannot draft/submit/abandon; the free-lock arm exists only in
  the enter upsert's acquisition guard (ReportInstanceMapper.java:53). "放弃/提交用同一
  谓词" holds as the same predicate family — the right reading.
- Double submit is also closed: the second submit's owner matches but the instance stands
  COMPLETED, so the stage pin fails → honest lockConflict message.

### Coordination point #4 — start moment / abandon / submit lock pair: SOUND
- `exam_execution.start_time` is the kernel's 检查开始 home verbatim (V1 kernel DDL
  comments the column "-- 检查开始"; `order_id ... UNIQUE` makes the 1:1 selectOne safe);
  writing "到 order" literally would need a new order column, and `booking_time` is the
  fixed 检查时间 anchor that must never be repurposed. 首次置位 = stamp only when NULL and
  only on the actual forward transition; the preset-moment test proves the keep.
- Abandon → REGISTERED flat matches design decision 2 (放弃回 REGISTERED) and the
  requirement text (待诊断 token); the scenario's "pre-enter token" parenthetical is the
  walk-in gloss. The IN_EXAM-entered order also returns REGISTERED (no stored pre-enter
  token) — declared, acceptable for v1.
- Submit keeping the lock pair matches decision 1 (clearing sanctioned for 放弃 only);
  the stamps are inert because every later write is stage-pinned. The web-face note
  (badge gates on status, not lockOwnerUid) is recorded in the report.

### Remaining delta requirements touched by this batch
- Content Model via draft: version pin FIRST (validator A0400 naming content.version),
  then the stage-pinned write — "nothing is persisted" proven against a prior good draft.
- The abandon backward edge is written with the machine's own read-guard-updateById shape
  (selectById + status check + null-ignoring updateById) — verified the machine itself is
  literally read-guard-updateById (ExamOrderStateMachineServiceImpl.java:82-106), so the
  lifecycle is mirroring, not diverging from, house mechanics.

## Part 2 - Code quality

- Controller thinness: UsReportController is pure delegation — four methods, no business
  logic, @Api/@ApiOperation/@PreAuthorize per the RegistrationController family. DTOs
  never leak entities.
- Service form: interface UsReportLifecycleService (javadoc carries the recorded design
  1/2/3 decisions) + impl/UsReportLifecycleServiceImpl with @Service + @Transactional on
  all four lifecycle methods — one transaction each (lock pair + token + stamps together
  or not at all). naming.md service-package-layout compliant.
- DTO explicitness: all four DTOs carry the full Lombok combo (@Data @Builder
  @AllArgsConstructor @NoArgsConstructor). ReportInstanceView fields mirror
  ReportInstance 1:1 by name (id/orderId/status/content/lockOwnerUid/lockAt/signedBy/
  signedAt — verified against the entity), so `BeanUtil.copyProperties(src, dest, true)`
  is the sanctioned house idiom, not a shortcut; the two child lists assemble explicitly
  (images numberNo ASC via orderByAsc, captures creation order).
- Mapper: four ADDITIVE methods with unique names (no BaseMapper shadowing — the jsonb
  same-name hazard respected); ::jsonb cast on the raw-SQL route, typed handler stays on
  the entity-CRUD route; javadoc explains each predicate's semantics. Insert branch is
  safe against the DDL (create_time/update_time DEFAULT CURRENT_TIMESTAMP; create_by set
  explicitly).
- Test hygiene: operator B is a run-scoped `itus3b_` clone (distinct from the A family)
  minted through the same mechanics as the base, carrying the FULL us:report family so
  the refusals under test are lock conflicts, never perm denials; B's identity rows
  (log_info/user_role/user_info) are hard-DELETEd at @AfterAll. Fixture sweep is hard
  DELETE (children → kernel members → order) keyed on registered ids + the USRPT-
  accession/snapshot-name band, before each test AND after the class, never touching the
  registration suites' US3- keys. The double-paste fixture rides two staged files per
  the live-row pair uniqueness — the GREEN-side fixture iteration is honestly reported.
- One hygiene nit (not a finding): `sweepOperatorBResidue` builds SQL by string
  concatenation, but the account is an internal `itus3b_` + millis constant — no
  injection surface.

## Part 3 - TDD evidence

- Report: 1 RED round, assertion-level — 12 failures + 1 error, all 404 on the missing
  `/api/v1/us/reports/**` family. Plausible: with no controller, every test's first
  surface assertion fails (the tokenless 203 in the perm test passes at the entry point,
  then the A0301 assertion fails) — consistent with 12F + 1E.
- Counts check out: 13 @Test methods verified in the file (5 scenarios + IN_EXAM entry +
  首次置位 keep + owner re-enter + version refusal + non-owner draft/submit/abandon +
  perm gates); lumen-us 164 = 150 (batch 1) + 13 + 1 parallel-session suite; reactor
  4+77+338+65+164 = 648.
- Re-run: NOT performed — nothing smells wrong. The test file matches the claimed
  coverage exactly, the code paths behind each assertion were read and hold, and the
  shared-DB parallel-session discipline argues against an unnecessary second run.

## Findings

1. **Important (gates the WEB batch, not this commit) — the contract-table instance read
   `GET /api/v1/us/reports/{orderId}` is scheduled in NO brief and NO task.** The
   coordination doc lists it (us-report-workflow.md:41, 读实例 with paste list + pool),
   but brief-batch2 puts it neither in scope nor out-of-scope, brief-batch3 covers only
   the captures GET, brief-batch4 only templates/history/detail, and tasks.md 3.x/4.x
   have no task for it. The sev delta itself doesn't require a GET scenario (details
   defer to sev spec), and owner re-enter is idempotent enough to serve as read — but if
   the web change builds against the contract table it will call a 404. Fix before the
   web batch starts: EITHER add the endpoint to a batch 3/4 brief (cheap: buildView read
   behind a us:report perm) OR annotate the coordination contract row that enter-as-read
   supersedes it. Orchestrator-side doc edit; no code change required now.

2. **Minor (one-line doc fix) — brief-batch4.md:6 carries a stale claim.** "(报告实例进页
   骨架不依赖 Feign——Batch 2 已按 exam-item 模板链初始化)" contradicts the implemented
   reality (empty-document skeleton, batch2-report deviation a). The batch-4 implementer
   reading the brief would be misled. Fix: reword to "Batch 2 已按空 content 文档初始化
   （套用=客户端驱动，tasks 5.4 归档对齐）".

3. **Minor (queue to batch 4) — draft over-range flags compute from the SUBMITTED
   document's normals, not the template normals.** Design decision 3 and the spec
   scenario say 读模板 normals / "from the template normals"; the template Feign read is
   batch 4, so the document's embedded normals are the only in-reach source today. Flags
   never block and are advisory, so the interim is safe, but a client echoing tampered
   normals gets tampered verdicts. Queue: when batch 4 lands, switch the flag source (or
   pin normals server-side) and note it in tasks.md 4.1 / the coordination doc.

4. **Minor (UX/semantics) — the foreign-owner lockConflict message is misleading for
   terminal reports.** Submit leaves the lock pair in place (sanctioned), so a non-owner
   enter/draft/submit on a COMPLETED report answers "报告正被操作员 X 编写（自 …）"
   (UsReportLifecycleServiceImpl.java:214-217) for a report nobody is editing. Fix when
   convenient: in lockConflict, check instance status first and emit a status-appropriate
   message (e.g. 报告已完成) for COMPLETED/PRINTED.

5. **Minor (narrow race, house-shared) — enter's machine-skip reads the order BEFORE the
   lock grab.** UsReportLifecycleServiceImpl.java:104 conditions the machine transition
   on a status read taken before acquireEnterLock (:99). If A's abandon commits between
   B's read and B's upsert, B grabs the freed lock and skips the transition, leaving
   order REGISTERED with instance IN_DIAGNOSIS (and B could later submit via the legal
   REGISTERED→COMPLETED edge). Same race class the machine's own read-guard-updateById
   carries, millisecond window. Cheap hardening: re-read/re-check the order status after
   the lock grab before skipping the transition.

6. **Minor (audit nit) — raw-SQL lifecycle writes never stamp update_by.** The three
   conditional UPDATEs set update_time but not update_by (MetaObjectConfig fills don't
   reach the @Update route), so draft/submit/abandon rows carry no operator trail.
   Fix: `update_by = #{operatorUid}` in saveDraftLocked/signOnSubmit/releaseOnAbandon.

## Verification evidence (independent checks run during this review)

- `git show fe262e2 --stat`: 11 files, 1745 insertions; no sibling-session files;
  `git diff fe262e2 -- lumen-sev/` empty (working tree = commit).
- A0440: ExceptionEnum.java:161 (existing OPS constant); GlobalExceptionHandler returns
  HTTP 200 for BusinessException; no 409 mapping exists anywhere in openspec/specs/.
- Machine edge table: REGISTERED→COMPLETED legal (forward-permissive) — confirms the
  free-lock-arm hazard the owner-only split closes; machine mechanics = read-guard +
  null-ignoring updateById, mirrored by abandon.
- Perm strings: V63:37/46/55/64 == controller @PreAuthorize values.
- us_report.order_id is a FULL column UNIQUE (V62:33) — the upsert's ON CONFLICT
  (order_id) target infers it; exam_execution.order_id UNIQUE 1:1 (V1 kernel:46) —
  selectOne in stampExamStartIfAbsent safe; start_time DDL comment is literally
  "-- 检查开始" (V1 kernel:47).
- SecurityUtils.getUserId throws A0301 when principal missing — belt-and-braces behind
  the perm gate, as the impl claims.
- Test count arithmetic and the 13 @Test methods verified by reading the suite.
