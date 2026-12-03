# Report — us-order-type-body-projection Batch A (tasks 1.1–2.2)

Status: DONE_WITH_CONCERNS (one concern: the `application.yml` permit-all line —
required by design D1, absent from the brief's literal file list; details below).
Commit: `a37a9ae` on `dev-US` — `feat(sev): the setting internal exam-item catalog read + feign contract`
(10 files, 505 insertions, 0 deletions).

## What was implemented

- 1.1 `ExamItemInternalSummary` (`org.birdbro.lumen.setting.dto`, `{id, modality,
  bodyName}`, Lombok `@Data @Builder @AllArgsConstructor @NoArgsConstructor`) + the
  contract `List<ExamItemInternalSummary> listInternalByIds(List<Integer> ids)` ADDED
  to `ExamItemService` (interface javadoc: missing/deleted ids OMITTED; dangling body
  binding → null bodyName; D2 display-resolution spirit). Mirrors
  `UserInternalSummary` / `UserInfoService.listInternalByIds`.
- 1.2 Impl ADDED to `ExamItemServiceImpl`: `CollUtil.isEmpty` guard →
  `examItemMapper.selectBatchIds(ids)` (`@TableLogic` auto-filters deleted) → ONE
  batched `examBodyMapper.selectBatchIds(distinct bodyIds)` (the impl's own
  `assembleVOs` idiom) → per-row builder projection; dangling body → null bodyName.
- 1.3 `InternalExamItemController` (`GET /api/v1/setting/internal/exam-items/list?ids=…`)
  + `InternalExamItemApiWebConfig` (new `setting/config` package; reuses
  `manage.config.InternalKeyInterceptor` by same-jar import — no copy, no edit;
  interceptor scoped to exactly the one path) + the `application.yml`
  `security.permit-all` entry (see Concern). Tests: new
  `AuthExamItemInternalApiTests` (3 tests) mirroring `AuthUserInternalApiTests`:
  service-contract proof (live/deleted/dangling/missing mix), keyed endpoint proof
  (live/deleted/missing → live rows only), keyless refusal → 401 envelope.
- 1.4 Existing suites green (full lumen-system module suite run).
- 2.1 `org.birdbro.lumen.feign.system`: `ExamItemInternalSummary` (wire DTO),
  `SettingExamItemApi` (`@FeignClient(name = "lumen-system-exam-items",
  url = "${lumen.feign.system.url:}")`, `@GetMapping` on the internal path), 
  `SettingExamItemApiFallback` (honest empty list; optional-for-correctness javadoc).
  All mirror `SystemUserApi` byte-shapes.
- 2.2 `lumen-feign` builds in the reactor run; no app-class/`lumen-us` edit
  (registration lands in Batch C per the brief).

## TDD evidence

All runs: `cd lumen-sev && export JAVA_HOME=…/jdk-11.jdk/Contents/Home && ./mvnw
-q -pl lumen-system -am test -Dtest=AuthExamItemInternalApiTests -DfailIfNoTests=false`
(reactor from lumen-sev/, explicit JDK 11).

1. RED (task 1.1): exit 1 — testCompile failure, `AuthExamItemInternalApiTests.java:
   [21,37] 找不到符号 ExamItemInternalSummary` (log `/tmp/batch-a-red-1.log`).
2. Mid (1.1/1.2 contract+impl landed): exit 1 — `Tests run: 3, Failures: 2`:
   service-contract test GREEN (1.2 proven); both HTTP tests RED exactly as
   predicted — keyed call answered `203 认证失败` from the JWT chain (not 200),
   keyless call answered 200/203 instead of 401 (log `/tmp/batch-a-mid.log`). This
   RED is also the hard evidence that the permit-all entry + controller are required.
3. GREEN (1.3 controller+configurer+permit-all landed): exit 0 — surefire report
   `tests="3" failures="0" errors="0"` (log `/tmp/batch-a-green.log`).
4. Final (1.4 + 2.2): `./mvnw -pl lumen-system,lumen-feign -am test` → exit 0,
   BUILD SUCCESS — lumen-system `Tests run: 338, Failures: 0, Errors: 0, Skipped: 0`
   (includes `AuthExamItemApiTests` 8/8 — console family untouched), lumen-feign
   compiled (log `/tmp/batch-a-final.log`).

## Files changed (all under lumen-sev/)

New (7):
- `lumen-system/src/main/java/org/birdbro/lumen/setting/dto/ExamItemInternalSummary.java`
- `lumen-system/src/main/java/org/birdbro/lumen/setting/controller/InternalExamItemController.java`
- `lumen-system/src/main/java/org/birdbro/lumen/setting/config/InternalExamItemApiWebConfig.java`
- `lumen-system/src/test/java/org/birdbro/lumen/setting/AuthExamItemInternalApiTests.java`
- `lumen-feign/src/main/java/org/birdbro/lumen/feign/system/ExamItemInternalSummary.java`
- `lumen-feign/src/main/java/org/birdbro/lumen/feign/system/SettingExamItemApi.java`
- `lumen-feign/src/main/java/org/birdbro/lumen/feign/system/SettingExamItemApiFallback.java`

Edited (3 — ALL purely additive, `git diff` shows 55 insertions / 0 deletions /
0 modified lines):
- `ExamItemService.java` (+20: the contract) — the brief's sanctioned contract-additive edit
- `ExamItemServiceImpl.java` (+29: the impl) — the brief's sanctioned impl edit
- `application.yml` (+6: the permit-all entry) — NOT in the brief's literal file list (see Concern)

## Self-review

- Every task checkbox implemented to its WHEN/THEN; nothing extra (no chunking, no
  extra config, no serializer changes).
- naming.md: `@author birdbro` on every new class; interface javadoc on the
  `ExamItemService` method; `@Service` stays on the untouched impl; English javadoc
  (Chinese only in the `@ApiOperation` value, mirroring `InternalUserController`'s
  byte-shape); kebab-case n/a (Java classes).
- Shared-PG hygiene: timestamped fixtures with the registered `ut_exi_`/`ut_exb_`
  prefixes (the `@AfterAll` sweep targets them), hard DELETEs only (body row is
  hard-deleted mid-test to manufacture the dangling binding; items hard-deleted in
  `finally`), no new infra beyond the precedent's.
- Additive-only verified by git: zero removed lines; the never-modify rule holds
  (no existing method signature or body touched).

## Concern (the one deviation from the brief's literal text)

The brief's self-review line allows only the two contract-additive Java edits among
existing files, but the batch additionally inserts ONE entry into
`lumen-system/src/main/resources/application.yml` `security.permit-all`:
`/api/v1/setting/internal/exam-items/list`. This is forced by design D1 ("the
provider … sits OUTSIDE the JWT gates"): the framework's `AnonymousPathCustomizer`
makes that yml list the ONLY mechanism for JWT-gate exemption — without the entry,
the mid-run RED shows every keyed call dying in the JWT chain with the `203` envelope
before the `X-Internal-Key` interceptor ever runs. The landed user-family precedent
carries exactly this entry shape (`/api/v1/system/internal/users/list`, same file,
same list). Judgment call: the design decision governs the brief's checklist
wording; the edit is additive config (6 lines), recorded here and in the commit body.
No other deviation.

## Issues / notes for later batches

- Batch C consumes `SettingExamItemApi.listInternalByIds` — the fallback's honest
  empty list + null `bodyName`/raw modality semantics are exactly what D5's join
  expects.
- The mid-run RED (`203` envelope) is filed as evidence in case the L2 verify
  (task 4.2) wants to re-prove the gate: keyless → 401 via the interceptor; keyed →
  200 envelope.
