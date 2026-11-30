# Brief — Batch 1: Kernel amendment service (us-order-edit-sev, tasks 1.1–1.3)

> Full context: change dir `openspec/changes/us-order-edit-sev/` (design.md D1/D2/D5
> are authoritative; specs/exam-workflow-kernel/spec.md = the ADDED Order Amendment
> requirement). Read ONLY those + the files cited below.

## Tasks (TDD — failing test FIRST per task, confirm RED, then GREEN)

1. **1.1** Amendment tests FIRST: a REGISTERED order amends — items full-replaced
   with modality tokens, bookingTime/roomId/emgFlag stamped, `registration_type`
   re-derives (NULL→WALK_IN, future→PRE_REGISTERED), `accession_no`/`patient_uid`/
   snapshot untouched, audit stamps updated.
2. **1.2** Status-gate tests FIRST: non-REGISTERED statuses (IN_EXAM/IN_DIAGNOSIS/
   COMPLETED/PRINTED/CANCELLED) refuse 仅已登记状态可修改 with nothing persisted;
   empty items refuse 检查项目不能为空.
3. **1.3** Implement `ExamOrderAmendmentService` + impl — one transaction; the
   create-branch derivation invoked, not copied.

## Design facts (do not re-derive)

- New service pair `org.birdbro.lumen.core.service.ExamOrderAmendmentService` +
  `service/impl/ExamOrderAmendmentServiceImpl` — ADDITIVE ONLY: no existing service
  changes (never-modify rule). Interface carries the javadoc, impl carries
  `@Service`/`@Transactional` (house service+impl layout).
- Entity `org.birdbro.lumen.core.entity.ExamOrder`: fields `bookingTime`,
  `registrationType` (enum `ExamRegistrationType`: WALK_IN / PRE_REGISTERED, stamped
  SERVER-SIDE), `roomId`, `emgFlag` (Integer), `accessionNo`, `patientUid`, jsonb
  items. The snapshot is a jsonb member — the amendment writes NONE of it.
- Refusal pattern: `throw new BusinessException(ExceptionEnum.ERROR_A0400, "<中文>")`
  (`org.birdbro.common.exception.BusinessException` — see
  `ExamOrderRegistrationServiceImpl:78` for the create-path precedent). The
  仅已登记状态可修改 / 检查项目不能为空 messages ride the same pattern.
- The create path derives the entry category from bookingTime future-ness — find it
  in `ExamOrderRegistrationServiceImpl` (the WALK_IN/PRE_REGISTERED derivation) and
  INVOKE the same logic (extract nothing that changes existing public methods; if
  the derivation is a private step, replicate via a shared package-private/static
  helper in a support class or call an existing public seam — additive only).
- The amendment service method signature (suggested, adjust if the impl flows
  better): `ExamOrder amend(Long orderId, List<ExamItemRef> items, Long roomId,
  Date bookingTime, Integer emgFlag)` — the host passes ALREADY-VALIDATED room/slot
  facts (validation is host-side, batch 2; the kernel service does NOT validate
  slots or rooms). bookingTime NULL is legal (清约). `@Transactional(REQUIRED)` so it
  joins the host's transaction.
- Audit stamps ride the existing MyBatis-Plus auto-fill — do not hand-set
  update_by/update_time.

## Test conventions (lumen-core)

- Follow `src/test/java/org/birdbro/lumen/core/` — `KernelIntegrationTestBase` /
  `KernelTestEnv` / the fake ports (`FakeNumberIssuerPort`,
  `FakePatientRegistryPort`); `ExamSlotCapacityServiceTests` +
  `PreRegistrationFlowTests` show the aggregate assertions style. Name the new test
  class `ExamOrderAmendmentServiceTests` (or follow the closest precedent).
- Assert the FULL mutation set per scenario (facts replaced + invariants intact).

## Environment discipline

- EVERY mvnw invocation: `export JAVA_HOME=/Library/Java/JavaVirtualMachines/jdk-11.jdk/Contents/Home`
  first (foreground shells lose it; newer JDK = Lombok TypeTag crash that looks like
  a broken refactor). Build/test from `lumen-sev/` (reactor), scoped:
  `./mvnw test -pl lumen-core -q` style runs for this batch; redirect output to
  `openspec/changes/us-order-edit-sev/reports/batch1-test.log`.
- **git: PATH-SCOPED ADDS ONLY** (`git add <your own explicit files>`) — the worktree
  carries UNTRACKED files from parallel sessions (other changes' dirs, prototypes);
  never `git add -A`/`git add .` at repo root. Commit message in ENGLISH, subject
  prefix e.g. `feat(kernel): order amendment service ...`. Commit only your own files.
- Do NOT touch lumen-us in this batch (batch 2 owns the host surface).

## Report

Write `openspec/changes/us-order-edit-sev/reports/batch1-kernel-amendment.md`:
what you implemented; TDD evidence (RED/GREEN commands + exit codes + counts, key
failure lines only); files changed; self-review findings; concerns. Under 80 lines.
Then report status DONE/DONE_WITH_CONCERNS/BLOCKED/NEEDS_CONTEXT (≤15 lines).
