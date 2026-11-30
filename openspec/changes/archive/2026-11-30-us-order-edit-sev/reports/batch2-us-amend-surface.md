# Batch 2 report — US amendment surface (us-order-edit-sev, tasks 2.1-2.3)

## What was implemented

- `RegistrationAmendRequest` DTO (lumen-us/dto): desk-owned facts ONLY — `examItems`
  (ExamItemRef list, tokens verbatim), `roomId` (required), `bookingTime` (nullable),
  `emgFlag`, `ext` (UsRegistrationExt block). NO identity fields — the missing fields
  ARE the contract (identity keys bind to nothing; Jackson drops them).
- `RegistrationOrderService.amendOrder` — NEW interface method, javadoc on the
  interface; impl carries the logic:
  - room gate = the create path's SAME `requireValidRoom` shared private step
    (fail-CLOSED Sentinel throw semantics inherited), OUTSIDE any transaction;
  - ONE host transaction (`transactionTemplate.execute`): slot dance ONLY for
    non-null `bookingTime` — requireFutureBooking (DB clock) → config `FOR UPDATE`
    → `resolveSlotWindow` → count with `.ne(ExamOrder::getId, orderId)` SELF-EXCLUSION
    (design D2, kernel validator signature untouched) → `validatePreregistration` —
    then the kernel `examOrderAmendmentService.amend` (REQUIRED, joins the tx) and the
    ext 1:1 full-replace;
  - ext upsert: wrapper-EXPLICIT sets for all 8 business columns (null CLEARS — the
    kernel bookingTime lesson), empty patch entity so meta-fill stamps `update_by`,
    insert when the row is absent (order_id = PATH id, never the body's), audit
    columns stripped like the create path's B3 Minor-1 twin; null ext block = no write;
  - refreshed `RegistrationOrderView` built AFTER the tx closes (room-name directory
    read never holds a tx) via the existing `toView` + a new sibling `applyRoomName`
    (same degraded bands as the page's `applyRoomNames`).
- Controller `PUT /api/v1/us/orders/{id}` gated `us:order:update` (seeded F-node — no
  menu migration, no V-number). Additive DI: the new kernel dependency rides an
  `@Autowired` field (LogController precedent) — the create-path constructor stays
  byte-identical.
- Batch-1 review minors absorbed: one EntryCategoryPolicy javadoc sentence (lumen-us
  create path keeps inline stamps; the amend path makes the single home real) + two
  lumen-core test pins (`nullEmgFlagStampsTheCreatePathDefaultZero`,
  `missingOrderRefuses`).
- Deliberate non-injection note: `EntryCategoryPolicy` is NOT injected host-side — the
  kernel amend consumes it (batch 1); nothing host-side re-derives the category.

## TDD evidence

- RED: `export JAVA_HOME=…jdk-11… && ./mvnw test -pl lumen-us -am -q
  -Dtest=UsRegistrationAmendApiTests -Dsurefire.failIfNoSpecifiedTests=false`
  → EXIT=1, `Tests run: 10, Failures: 10, Errors: 0` — every failure the expected
  missing-endpoint shape: `{"status":404,"error":"Not Found","path":"/api/v1/us/orders/<id>"}`.
  (Two earlier compile-error runs were test-file syntax bugs, not RED evidence; fixed
  before the real RED run. Log: reports/batch2-test.log)
- GREEN: same command → EXIT=0, `Tests run: 10, Failures: 0, Errors: 0`
  (surefire txt; `-q` suppresses the console summary).
- lumen-core after minors: `./mvnw test -pl lumen-core -am -q
  -Dtest=ExamOrderAmendmentServiceTests …` → EXIT=0, `Tests run: 6, Failures: 0`
  (4 original + 2 new). Log: reports/batch2-core-test.log
- Neighbor regression (shared impl/controller edited): UsRegistrationApiTests +
  UsRegistrationRoomTests → EXIT=0, 36/36 + 6/6. Log: reports/batch2-neighbors-test.log

## Files changed (commit a17f0f1, 7 files, +981)

- lumen-us: `dto/RegistrationAmendRequest.java` (new), `service/RegistrationOrderService.java`,
  `service/impl/RegistrationOrderServiceImpl.java`, `controller/RegistrationController.java`,
  `test/…/UsRegistrationAmendApiTests.java` (new, 10 tests)
- lumen-core: `service/support/EntryCategoryPolicy.java` (javadoc),
  `test/…/ExamOrderAmendmentServiceTests.java` (+2 tests)

## Shared-worktree handling (important for the reviewer)

The worktree carries the parallel us-order-query-extend session's UNCOMMITTED hunks in
`RegistrationOrderServiceImpl.java` (appendWideConditions: roomId condition +
COALESCE anchor). A path-scoped `git add` would have contaminated the commit, so the
impl was staged hunk-wise: full diff split, the two foreign hunks dropped,
`git apply --cached` of the filtered patch. Verified post-commit: the committed blob
has 11 matches for my symbols, 0 for `COALESCE`; the residual worktree diff is exactly
their two hunks, untouched for their session to commit.

## Self-review findings

- Spec scenario coverage: all five ADDED scenarios have tests (happy+ext update and
  insert; status gate + items guard verbatim with nothing persisted; room refusals
  incl. the fail-CLOSED dead read; slot family verbatim + capacity self-exclusion +
  same-window re-save; 清约 no-dance + slot freed; 补约 re-derivation; identity keys
  inert; tokenless 203 / perm-less A0301).
- Test-suite fixes during GREEN worth knowing: (1) the fluent body builder had a
  leading-comma bug — roomId-first bodies were invalid JSON (A0427); (2) the happy-path
  fixture initially created its order WITHOUT ext, so the ext assertions rode the
  INSERT branch (update_by null) — the fixture now carries an ext row so the happy
  path exercises the UPDATE branch and the insert branch has its own test.
- Sweep discipline: fixtures reuse the EXISTING families only (`us3%` jsonb names,
  `US3-` accessions, the STUB_UID band, `UR3` slot configs) — no new prefix family,
  so no UsRegistrationSweepTests backfill was needed. Hard-delete sweep per class.
- Brief deviation (mechanical only): `-pl lumen-us` needed `-am` — the reactor-only
  rule (CLAUDE.md) resolves sibling modules through the aggregator.

## Issues / concerns

- Null-ext-block semantics (amend body without `ext`) = ext row untouched — a
  contract corner the spec does not pin; the web drawer always sends the block.
  Flag for the web batch if it wants explicit clear-on-null instead.
- ext row soft-deleted before an amend would insert-conflict (PK) — unreachable in
  any current flow (nothing soft-deletes ext rows); not defended (HERO).
