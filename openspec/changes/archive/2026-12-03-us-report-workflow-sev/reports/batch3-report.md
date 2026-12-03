# Batch 3 Report: 临时池与贴图 (tasks 3.1–3.4 incl. 3.1b)

Status: DONE. All deliverables in place, all tests green.

## What was done

- **3.1 capture staging pool** (`/api/v1/us/captures`, controller `UsCaptureController`,
  interface `UsCaptureService` + impl): `POST` (multipart `file` + `orderId`, PNG/JPG,
  浮窗抓帧与手动上传同源同端点), `GET ?orderId=` (creation order, id ascending) and
  `DELETE /{id}`. The 免锁旁路 iron rule holds END TO END: no code path in the pool
  service reads `us_report.lock_*` or gates on the order token - the foreign-lock-held
  pin proves operator C uploads AND lists while A holds the enter lock, token and lock
  pair untouched. Upload validation mirrors the org-logo CommonController D4 shape
  (non-empty file, extension whitelist png/jpg/jpeg case-insensitive, every rejection
  A0400, nothing persisted); a missing order refuses A0400 检查单不存在. Delete is
  HARD (the pool flows hard-delete per the V62 contract) and cascades.
- **3.1b report read** (`GET /api/v1/us/reports/{orderId}`, additive method
  `readInstance` on the batch-2 lifecycle service, controller behind `us:report:enter`):
  the batch-2-review Important#1 web-dependency face - content + paste list (numberNo
  ascending) + staging pool, NO lock side effects, readable at ANY status (pinned: a
  non-owner reads while A holds the lock, lock pair + token byte-unchanged; still
  readable after abandon). A never-entered order refuses with the missing-instance
  shape (nothing exists to read).
- **3.2 paste** (`POST …/images`, body `{captureFileId}`, perm `us:report:paste`):
  idempotent per the (capture_file_id, report_id) LIVE-row pair (V62's partial unique
  index) - the duplicate paste is a NO-OP answering 200 with the existing image; the
  index is the RACE backstop (`DuplicateKeyException` caught, the winner's row is the
  answer). New pastes append at max(numberNo)+1. Guards: the staged file must exist
  AND belong to the order (cross-order pastes refuse A0400 采图不属于该检查单).
- **3.3 unpin** (`DELETE …/images/{imageId}`): removes ONLY the image row (hard, the
  kernel mapper's raw delete) - the staged pool file survives (pinned: pool row alive +
  still listed after the unpin); the survivors renumber 1..N hole-free (补洞).
- **3.3 pool-delete cascade** (inside `UsCaptureService.delete`, one transaction):
  deleting a staged file that is already pasted removes its pasted image rows (across
  the one affected report) and renumbers the survivors 1..N without gaps - performed
  UNDER a held foreign lock in the pin (the cascade rides the 免锁 pool delete).
- **3.4 drag reorder** (`PUT …/images/order`, body: the imageId array in the NEW order,
  perm `us:report:order`): the submitted sequence rewrites numberNo 1..N in ONE
  transaction (only changed rows written, audit fills ride the entity route); the list
  must cover EXACTLY the report's live paste set (subset / unknown id / duplicate id
  each refuse A0400, nothing written - a partial batch would contradict the hole-free
  contract); 乱序 pin proves [i3,i1,i2] → 1,2,3 and the next read returns the new order.
- **Numbering serialization** (kernel, additive): `ReportInstanceMapper.selectOrderIdForUpdate`
  - a `SELECT … FOR UPDATE` row lock every numbering mutation (paste append, unpin
  renumber, reorder write-back, pool-delete cascade) takes inside its transaction, so
  two near-simultaneous pastes cannot both read the same max numberNo and a concurrent
  paste cannot interleave with a cascade renumber. It is a TRANSACTIONAL DB ROW LOCK,
  never a report-lock CHECK - it refuses nothing and touches no column, so the 免锁旁路
  stays honest (the pool delete still runs with any lock state).
- **Shared supports** (`service/support/`, REFACTOR extraction): `UsReportRefusals`
  (the batch-2 lockConflict shapes - missing instance / free lock / foreign-owner
  signed 编写-vs-签发 / wrong stage - one source of truth now backing the lifecycle AND
  the image writes), `UsReportImageNumbering` (nextNumberNo max+1, renumberCompacted
  1..N), `UsReportViews` (the batch-2 toView assembly - the identical response face for
  every report action). Public surfaces unchanged; the batch-2 lifecycle suite stayed
  green through the refactor (17/17).

## File-storage decision (the brief's required record)

The brief asked to reuse the existing upload convention if one exists - it does, and it
is adopted 1:1: the **org-logo-upload** convention (`lumen-system` CommonController +
`common/FileUtils.uploadFile` + framework WebMvcConfig adaptation #7). `UsCaptureServiceImpl`
composes `FileUtils.uploadFile(file, upload.capture + /yyyy/MM/dd, upload.home)`; the
stored value is the URL path `/profile/captures/<yyyy/MM/dd>/<uuid>.<ext>` (the disk
tree mirrors the URL tree under `upload.home`), fetched anonymously via the existing
`GET /profile/**` static mapping (perm-free by the copied SecurityConfig). Config added
to the committed lumen-us `application.yml`: `upload.home: ./upload` (portable default,
1:1 with lumen-system) + new key `upload.capture: /profile/captures` (the same
vocabulary as `upload.avatar`). NO business size cap: the endpoint's contract pins no
cap, so none is invented - the transport ceiling guards it instead (`spring.servlet.multipart.max-file-size:
5MB / max-request-size: 10MB`, copied 1:1 from the lumen-system block). The
`.gitignore` upload rule widened to `lumen-sev/*/upload/` (dev writes with a
lumen-us CWD). NO disk GC for deleted pool rows (v1 - staging leftovers survive; the
contract keeps no cleanup surface).

## TDD rounds

- 1 RED round, assertion-level: both suites written against the intended URL surface
  first - 25 failures + 1 error, all failing on the missing `/api/v1/us/captures` and
  `/api/v1/us/reports/{orderId}` (GET/images) surfaces (HTTP 404; the two suite-fixture
  corrections made during RED were test bugs only: a missing JdbcTemplate vararg and
  the A-token missing `us:report:enter`). → GREEN after the implementation (26/26).
- REFACTOR: extracted the three supports (refusal shapes / numbering / view assembly);
  the batch-2 lifecycle suite re-run green (17/17) proves the extracted shapes are
  byte-identical. One behavior delta inside the refactor: the view's pool list now
  orders explicitly by id ascending (batch 2 relied on unspecified natural order -
  the batch-2 tests pinned counts only, none pin pool order).

## Test counts

- New suites (both in `lumen-us/src/test/java/org/birdbro/lumen/us/report/`):
  `UsReportCaptureApiTests` **10 green** (upload row+bytes+anonymous read-back, jpg
  mime, whitelist/empty refusals, missing-order refusal, 免锁旁路 foreign-lock upload
  + list, per-order list in creation order, hard pool delete, cascade + hole-free
  renumber under a held lock, survive-abandon-re-enter, capture perm gates
  203/A0301 x3) and `UsReportImageApiTests` **16 green** (idempotent re-paste no-op,
  sequential appends + numberNo-ascending read, no-instance/foreign-owner/
  wrong-stage refusals, unknown/foreign capture refusals, unpin keeps pool file +
  补洞 renumber, unknown/foreign-report image refusals, out-of-order batch reorder,
  partial/unknown/duplicate reorder refusals, foreign-owner reorder, instance read at
  any status + lock-free non-owner read, read/image perm gates 203/A0301 x4).
- Amended test bases: `UsIntegrationTestBase` (+ per-JVM temp `upload.home` so the
  ONE shared context serves the capture uploads; the OrgLogoUploadTests storage
  precedent, shared instead of a dedicated context boot) and `UsReportFixtures`
  (+ `ensureOperatorClone`/`sweepOperator` - the base's A-clone mechanics generalized
  for each suite's second operator, `itus3c_`/`itus3d_` families).
- Full lumen-us module: **194 green** (168 + 26 new), 0 failures.
- Full reactor at batch end: **exit 0, 678 green** (common 4 / lumen-core 77 /
  lumen-system 338 / lumen-patient 65 / lumen-us 194).

## Deviations from the brief and why

- **(a) Image writes carry the owner+stage predicate (the batch-2 report-write guard
  family); the brief is silent on locks for paste/unpin/reorder.** Judgment: these
  mutate the report's FORMAL set - without the guard, any operator with
  `us:report:paste` could paste into or renumber a SIGNED (COMPLETED) report, mutating
  a signed medical record after 提交即签, or desync the surface another operator is
  actively editing (the exact hole batch-2's predicate split closed for draft/submit).
  So: owner + IN_DIAGNOSIS required, refusals ride the SAME conflict shapes (A0440
  missing-instance/编写/签发/不在诊断中 - now shared via `UsReportRefusals`). The pool
  endpoints stay fully lock-free per the spec Scenario; the pool-delete CASCADE is also
  lock-free (it is the pool's own integrity duty and the spec scenario carries no
  status qualifier), which makes the direct-unpin (stage-pinned) vs cascade-removal
  (unpinned) asymmetry deliberate and documented here.
- **(b) Reorder validates the submitted list covers EXACTLY the live paste set**
  (subset/unknown/duplicate → A0400): the scenario pins the happy path only, but a
  partial batch would either create holes (violating the same spec's numberNo-1..N
  contract) or silently drop images; the strict check makes the batch total by
  construction.
- **(c) Upload validates the order exists** (A0400 检查单不存在): without it a typo'd
  orderId creates pool rows nothing will ever list; one selectById closes it. The
  免锁旁路 is untouched (existence is not a lock check).
- **(d) The pool delete answers the house void-delete envelope code `204`** (data
  null) per the copied GlobalResponseAdvice - the SearchFilterController void-delete
  shape; pinned in the tests.
- **(e) The upload response is the pool item** (`CaptureFileItem` id/url/mime/fileName):
  the contract table names no response shape; the floating window appends the row
  without a re-list.
- **(f) Numbering serialization row lock added** (see above): the concrete failure it
  closes is a duplicate numberNo under two near-simultaneous pastes or a
  paste-vs-cascade interleave (a tie/ambiguous strip order); six lines in one kernel
  mapper method, no schema change. Flagged here rather than silently added.
- **(g) Shared-test-base edit** (`UsIntegrationTestBase` gains the temp `upload.home`):
  the capture surface needs a storage root in tests; sharing it keeps the ONE-context
  discipline (no dedicated boot per suite, the OrgLogoUpload dedicated-context shape
  not duplicated). All suites re-verified through the full reactor run.
- **(h) Pool list order made explicit** (id ascending) inside the view-assembly
  refactor - batch 2 left it to unspecified natural order; a deterministic listing is
  the pool contract the web float window renders. No batch-2 assertion affected.

## Files

- `lumen-sev/lumen-core/src/main/java/org/birdbro/lumen/core/report/mapper/ReportInstanceMapper.java`
  (additive: `selectOrderIdForUpdate` + javadoc)
- `lumen-sev/lumen-core/src/main/java/org/birdbro/lumen/core/report/mapper/ReportImageMapper.java`
  (additive: `hardDeleteById` / `hardDeleteByCaptureFileId`)
- `lumen-sev/lumen-core/src/main/java/org/birdbro/lumen/core/report/mapper/CaptureFileMapper.java`
  (additive: `hardDeleteById`)
- `lumen-sev/lumen-us/src/main/java/org/birdbro/lumen/us/report/controller/UsCaptureController.java` (new)
- `lumen-sev/lumen-us/src/main/java/org/birdbro/lumen/us/report/controller/UsReportController.java`
  (additive: GET instance read + paste/unpin/reorder, `@Autowired` field per the
  LogController additive-DI precedent - the batch-2 constructor byte-identical)
- `lumen-sev/lumen-us/src/main/java/org/birdbro/lumen/us/report/service/UsCaptureService.java`
  + `impl/UsCaptureServiceImpl.java` (new)
- `lumen-sev/lumen-us/src/main/java/org/birdbro/lumen/us/report/service/UsReportImageService.java`
  + `impl/UsReportImageServiceImpl.java` (new)
- `lumen-sev/lumen-us/src/main/java/org/birdbro/lumen/us/report/service/UsReportLifecycleService.java`
  (additive: `readInstance`)
- `lumen-sev/lumen-us/src/main/java/org/birdbro/lumen/us/report/service/impl/UsReportLifecycleServiceImpl.java`
  (readInstance + the support delegations)
- `lumen-sev/lumen-us/src/main/java/org/birdbro/lumen/us/report/service/support/`
  (`UsReportRefusals` / `UsReportImageNumbering` / `UsReportViews`, new)
- `lumen-sev/lumen-us/src/main/java/org/birdbro/lumen/us/report/dto/ReportImagePasteRequest.java` (new)
- `lumen-sev/lumen-us/src/main/resources/application.yml` (multipart ceiling + upload block)
- `lumen-sev/lumen-us/src/test/java/org/birdbro/lumen/us/UsIntegrationTestBase.java` (upload.home)
- `lumen-sev/lumen-us/src/test/java/org/birdbro/lumen/us/report/UsReportFixtures.java` (clone helpers)
- `lumen-sev/lumen-us/src/test/java/org/birdbro/lumen/us/report/UsReportCaptureApiTests.java` (new)
- `lumen-sev/lumen-us/src/test/java/org/birdbro/lumen/us/report/UsReportImageApiTests.java` (new)
- `.gitignore` (upload rule widened to `lumen-sev/*/upload/`)

---

## Review follow-ups (2026-12-03, coordinator NEEDS_FIXES: 2 Important + 2 Minor)

Commit: `fix(sev): the image review follow-ups (us-report-workflow-sev batch 3)`.

- **Important-1 — check-then-act closed**: paste/unpin/reorder took the owner+stage
  guard BEFORE the serialization `FOR UPDATE` - a paste in flight across a concurrent
  same-owner submit passed on the stale IN_DIAGNOSIS state and would mutate a signed
  report's paste set. All three methods now take `selectOrderIdForUpdate` FIRST and
  read the guard AFTER it (the batch-2 discipline: facts read after the grab; the pool
  delete already locked before its numbering mutations). Pinned RED-first by the
  interleave test `pasteRechecksTheGuardAfterTheSerializationRowLockHardens`
  (batch-2 Minor-3's mechanics): the holder connection takes the us_report row lock
  uncommitted, the in-flight paste blocks inside the FOR UPDATE, the concurrent
  same-owner submit flips us_report+exam_order to COMPLETED, the holder commits - the
  reproduced RED answered **200 with the image row inserted onto the signed report**;
  the fix refuses A0440 报告不在诊断中 with nothing persisted, the completion untouched.
- **Important-2 — the dead catch deleted**: the `DuplicateKeyException` "race backstop"
  was unreachable (the FOR UPDATE already serializes twin pastes) and misleading -
  PostgreSQL aborts the transaction on the statement error, so a "continue" branch
  could only 5xx. Deleted; race safety re-attributed to the FOR UPDATE row lock (the
  interface javadoc `UsReportImageService` updated; the impl class javadoc rewritten).
  Pinned by `twinPastesStayNoOpThroughTheSerializationRowLock` (5 rounds of concurrent
  twin pastes, fresh staged file per round): BOTH answer 200 (never a 4xx/5xx from a
  unique violation) and each round leaves exactly ONE row. Not RED-first by
  construction - the catch was dead code, so deletion is behavior-preserving; the pin
  guards the serialization path the deletion now relies on.
- **Minor-3 — the 3.1b never-entered read shape aligned**: `readInstance` threw the
  bare A0400 via buildView while the interface javadoc + `UsReportRefusals` promise the
  A0440 missing-instance shape. Now throws `UsReportRefusals.missingInstance` (A0440
  请先进入报告页). Pinned RED-first by
  `instanceReadRefusesANeverEnteredOrderWithTheMissingInstanceShape` (RED: A0400;
  GREEN: A0440).
- **Minor-4 — `readInstance` is `@Transactional(readOnly = true)`** (the three
  autocommit SELECTs ride one read-only transaction). Behavioral no-op - no RED pin.

TDD: 3 new pins written RED-first (2 failures reproduced the holes exactly; the
twin-paste pin green by construction) → GREEN. Suites re-run: UsReportCaptureApiTests
10 / UsReportImageApiTests 19 (+3) / UsReportLifecycleApiTests 17 - all green. Full
reactor **681 green, exit 0** (lumen-us 197 = 194 + 3).
