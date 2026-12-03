# Batch 2 Report: 生命周期 HTTP 面 (tasks 2.1–2.6)

Status: DONE. All deliverables in place, all tests green.

## What was done

- **2.1 enter** (`POST /api/v1/us/reports/{orderId}/enter`): the decision-1 lock
  predicate implemented as ONE idempotent statement — `acquireEnterLock` upserts the
  skeleton instance (insert branch: status IN_DIAGNOSIS, empty content document
  `{version:1, sections:[]}`, create_by = the entering operator) and grabs the lock via
  the `ON CONFLICT (order_id) DO UPDATE ... WHERE us_report.lock_owner_uid IS NULL OR =
  EXCLUDED...` guard (插行与抢锁幂等合并); 0 rows = conflict. In the same transaction the
  kernel state machine moves REGISTERED/IN_EXAM → IN_DIAGNOSIS and the exam-start
  moment stamps `exam_execution.start_time` (首次进报告页置位 — only when NULL; a
  pre-existing MPPS moment stays). Owner re-enter is idempotent (same row, lock
  refreshed); a terminal/cancelled order refuses through the machine VERBATIM (A0400)
  and the throw rolls the lock grab back. Response: the instance view (content /
  paste list numberNo ascending / staging pool).
- **2.2 second enter**: the non-owner enter surfaces the lock-conflict envelope —
  code **A0440**（用户操作异常, an EXISTING ExceptionEnum constant — no invented code）
  with the owner uid + the lock acquisition moment in `msg`, `data` null (the errors
  spec's error format); order token unchanged, lock still A.
- **2.3 draft** (`PUT …/draft`): the body IS the content document. Version pin FIRST
  (kernel `assertContentVersion` — unknown version refuses A0400 naming the field,
  nothing persisted), then `saveDraftLocked` — the full content write carrying its OWN
  owner+stage predicate (`lock_owner_uid = :me AND status='IN_DIAGNOSIS'`), refreshing
  `lock_at` (the autosave keeps the held lock fresh). Response:
  `{report, overRangeFlags}` — the flags are the batch-1 validator's positional
  verdicts (one per measure, document order), computed from the submitted document's
  range normals, never persisted.
- **2.4 submit** (`POST …/submit`): `signOnSubmit` stamps
  status=COMPLETED/signed_by/signed_at behind the same owner+stage predicate, then the
  state machine moves IN_DIAGNOSIS → COMPLETED — one transaction. Non-owner refuses
  with the identical 2.2 shape.
- **2.5 abandon** (`POST …/abandon`): `releaseOnAbandon` clears the lock pair and
  mirrors REGISTERED behind the same predicate; the order token then moves
  IN_DIAGNOSIS → REGISTERED — the ONE sanctioned backward edge (design decision 2:
  放弃回 REGISTERED), written with the machine's own read-guard-updateById mechanics
  inside the same transaction (the machine's forward-only table cannot express it; a
  diverged order throws and rolls the release back). Instance (content included), pool
  and pasted images all SURVIVE — re-enter reopens the SAME row.
- **2.6 controller/service glue**: `org.birdbro.lumen.us.report` — controller
  (`/api/v1/us/reports/**`, four actions behind the V63 family `us:report:
  enter/draft/submit/abandon`, `RegistrationController` annotation/response/error
  conventions) + interface `UsReportLifecycleService` / `impl/UsReportLifecycleServiceImpl`
  (naming.md service-package-layout); DTOs with explicit fields
  (`ReportInstanceView`/`ReportImageItem`/`CaptureFileItem`/`ReportDraftResult`;
  `BeanUtil.copyProperties(src, dest, true)` for the same-name scalars, the two child
  lists assembled explicitly).

## TDD rounds

- 1 RED round, assertion-level: the full 13-test suite written against the intended
  URL surface first — 12 failures + 1 error, ALL failing as HTTP 404 on the missing
  `/api/v1/us/reports/**` family (the right reason). → GREEN after the implementation;
  two test-fixture iterations only (a seeded double-paste hit the
  `(capture_file_id, report_id)` live-row pair uniqueness — two images need two staged
  files; pool-count assertion aligned).

## Test counts

- New: `UsReportLifecycleApiTests` **13 green** — the five spec scenarios + owner
  re-enter idempotence + IN_EXAM entry + 首次置位 keep + version refusal + non-owner
  draft/submit/abandon refusals + perm gates (203/A0301 × 4 actions).
- Full reactor at batch end: **exit 0** (common 4 / lumen-core 77 / lumen-system 338 /
  lumen-patient 65 / lumen-us 164 — 648 total, the lumen-us delta is +13 new +1
  parallel-session suite).

## Deviations from the brief and why

- **(a) Enter skeleton = the EMPTY content document** (the brief/spec say "按 exam-item
  模板链初始化骨架（content sections 空值）/ content sections built from the template
  measures"): there is NO exam-item → template binding in the data model (rep_temp is
  modality-scoped, multi-template) and the template Feign read is batch 4 — the
  template-measures-built enter skeleton is unimplementable in batch 2. The
  implemented design follows the accepted UI ruling #9 chain: sections arrive through
  the CLIENT-driven template apply (「套用 = 按模板重建节区（覆盖前确认）」, the
  prototype's operator log shows an explicit apply action), so enter seeds the empty
  `{version:1, sections:[]}` document and brief-batch4 already states 报告实例进页骨架
  不依赖 Feign. **Verify-time attention**: the lifecycle scenario's skeleton wording
  should be reconciled with the Template Aggregation requirement at archive.
- **(b) "HTTP 409 形态" = the conflict SEMANTIC in the house envelope, not a literal
  409**: the errors spec pins business errors to HTTP 200 + A-class code envelopes
  (GlobalExceptionHandler is the copied transport — the house never emits literal 409s,
  and no 409 mapping exists in the errors spec family). The conflict carries owner
  identity + lock moment in `msg` (data null per the errors spec). Code = **A0440**
  (用户操作异常 — the A-class family head of the order-state-conflict subcodes; the
  closest existing constant; nothing invented).
- **(c) The lock predicate splits by arm**: enter uses the FULL decision-1 predicate
  (`IS NULL OR = :me` — acquisition, merged with the insert); draft/submit/abandon use
  the OWNER-ONLY arm, additionally stage-pinned to IN_DIAGNOSIS. Rationale: the IS
  NULL arm on submit would let a free-locked REGISTERED order be completed outright
  (the machine's forward-permissive REGISTERED→COMPLETED edge — an unsigned completion
  hole); "放弃/提交用同一谓词" is honored as the same predicate FAMILY.
- **(d) 检查开始时刻 write target = `exam_execution.start_time`** (the kernel
  aggregate's 检查开始 home, created at registration): the brief says "写…到 order" but
  the order DOCUMENT carries no start column — `booking_time` is the FIXED 检查时间
  anchor (us-walkin-exam-anchor ruling: the worklist queries it directly; never
  repurposed). 首次置位 semantics per design decision 2.
- **(e) Submit does NOT clear the lock pair** (abandon does): decision 1 sanctions
  clearing only for 放弃; a COMPLETED report's lingering lock stamps are inert (every
  write is stage-pinned). Flag for the web face: the lock badge should gate on status,
  not on lockOwnerUid presence.
- **(f) Abandon returns REGISTERED flatly** (decision 2's literal 放弃回 REGISTERED;
  the brief's 解锁回 REGISTERED) — the spec scenario's "pre-enter token" parenthetical
  matches the walk-in case; an IN_EXAM-entered order also returns to REGISTERED (no
  stored pre-enter token exists). If IN_EXAM orders must return to IN_EXAM, that needs
  a design addition (e.g. a pre-enter-token column) — not built (YAGNI).
- **(g) Draft refreshes `lock_at`** on every autosave (the conditional write's
  freshness touch) — additive, no storage change.

## Files

- `lumen-sev/lumen-core/src/main/java/org/birdbro/lumen/core/report/mapper/ReportInstanceMapper.java`
  (additive: the four lifecycle conditional-SQL methods + javadoc)
- `lumen-sev/lumen-us/src/main/java/org/birdbro/lumen/us/report/controller/UsReportController.java`
- `lumen-sev/lumen-us/src/main/java/org/birdbro/lumen/us/report/service/UsReportLifecycleService.java`
- `lumen-sev/lumen-us/src/main/java/org/birdbro/lumen/us/report/service/impl/UsReportLifecycleServiceImpl.java`
- `lumen-sev/lumen-us/src/main/java/org/birdbro/lumen/us/report/dto/` (4 DTOs)
- `lumen-sev/lumen-us/src/test/java/org/birdbro/lumen/us/report/UsReportFixtures.java`
- `lumen-sev/lumen-us/src/test/java/org/birdbro/lumen/us/report/UsReportLifecycleApiTests.java`

---

## Review follow-ups (2026-12-03, coordinator APPROVED with three Minors)

Commit: `fix(sev): the lifecycle review follow-ups (us-report-workflow-sev batch 2)`.

- **Minor-1 — status-aware foreign-owner refusal**: the foreign-owner branch of the
  lock-conflict shape now checks the instance status — a signed report (COMPLETED/
  PRINTED, the 提交即签 chain) refuses with 「报告已由操作员 {owner} 签发，不可重复操
  作」 instead of the in-progress 编写 shape. Pinned by
  `nonOwnerRefusalOnACompletedReportNamesTheSignature` (RED first: the old message
  said 编写 on a COMPLETED report).
- **Minor-2 — `update_by` on the conditional writes**: `saveDraftLocked` /
  `signOnSubmit` / `releaseOnAbandon` now stamp `update_by = #{operatorUid}`. Pinned
  by update_by assertions folded into the draft/submit/abandon tests (RED first: NULL
  stamps). Observation (NOT changed, scoped to the review's three): the enter upsert's
  DO-UPDATE branch (owner re-enter) still writes without `update_by` — flag for a
  future pass if the audit column matters there.
- **Minor-3 — post-grab order re-check**: enter's order read MOVED AFTER the lock grab
  (the grab is the enter serialization point). Pinned by an interleave test that
  holds the us_report row lock uncommitted, flips the order to COMPLETED while the
  re-enter blocks inside the upsert, then commits — the old code returned 200 with
  the instance pinned IN_DIAGNOSIS on a COMPLETED order (reproduced RED); the fixed
  code refuses through the machine verbatim (A0400 非法状态迁移: COMPLETED →
  IN_DIAGNOSIS) and rolls the grab back. Two deterministic contract guards join it:
  a COMPLETED-order enter refuses with nothing persisted, and a missing-order enter
  rolls the phantom instance insert back (the upsert now precedes the existence read).

TDD: 4 new/extended pins RED first (2 failures + 3 errors incl. the reproduced race)
→ GREEN 17/17. Full lumen-us module 168 green; full reactor **652 green, exit 0**.
