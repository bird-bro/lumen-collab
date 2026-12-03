# Brief — Batch A: setting internal provider + feign contract (tasks 1.1–2.2)

Change: `us-order-type-body-projection` (see `design.md` D1–D4/D7; coordination
`openspec/coordination/us-worklist-ops-columns.md`). EVERY shape mirrors a LANDED
precedent — you are re-targeting the us-order-registrar-column pair at the exam-item
catalog. Additive-only: no existing method/class is edited or renamed.

## Tasks (from tasks.md — do 1.1→2.2 in order, TDD per task)

- 1.1 RED→GREEN: `ExamItemInternalSummary` DTO in `org.birdbro.lumen.setting.dto`
  (fields `{id, modality, bodyName}`, all nullable-friendly) + service contract
  `listInternalByIds(List<Integer> ids)` ADDED to
  `lumen-system/src/main/java/org/birdbro/lumen/setting/service/ExamItemService.java`
  (interface javadoc: missing/deleted ids OMITTED; dangling body binding → null
  bodyName; display-resolution D2 spirit).
- 1.2 GREEN: impl in `setting/service/impl/ExamItemServiceImpl.java` — batched item
  select (MyBatis-Plus `selectBatchIds`; `@TableLogic` auto-filters deleted), then ONE
  batched body select over the DISTINCT bound `bodyId`s for names
  (`ExamBody.name`). Precedents: the service impl's existing batch idioms.
- 1.3 RED→GREEN: `org.birdbro.lumen.setting.controller.InternalExamItemController`
  (`GET /api/v1/setting/internal/exam-items/list?ids=…` → `List<ExamItemInternalSummary>`)
  + `org.birdbro.lumen.setting.config.InternalExamItemApiWebConfig` (NEW setting-domain
  configurer; scope the interceptor to EXACTLY this path; REUSE
  `org.birdbro.lumen.manage.config.InternalKeyInterceptor` — same-jar import, no copy,
  no edit). Tests mirror the `AuthUserInternalApiTests` idiom (live/missing/deleted mix
  answers live rows only; keyless call refused before the controller body).
- 1.4 Existing setting suites stay green.
- 2.1 `org.birdbro.lumen.feign.system.ExamItemInternalSummary` + `SettingExamItemApi`
  (mirror `SystemUserApi` byte-shape: `name = "lumen-system-exam-items"`,
  `url = "${lumen.feign.system.url:}"`, same envelope/annotation style) +
  `SettingExamItemApiFallback` (honest empty list; javadoc: optional-for-correctness
  display projection).
- 2.2 `lumen-feign` compiles; the consumer seam accepts the type (no app-class edit in
  this batch — registration lands in Batch C).

## Mirror sources (READ these first — do not reinvent)

| What | Path (under `lumen-sev/`) |
|:--|:--|
| internal controller precedent | `lumen-system/.../manage/controller/InternalUserController.java` |
| internal configurer precedent | `lumen-system/.../manage/config/InternalUserApiWebConfig.java` |
| shared interceptor (reuse, don't touch) | `lumen-system/.../manage/config/InternalKeyInterceptor.java` |
| internal-surface test idiom | `lumen-system/src/test/.../manage/AuthUserInternalApiTests.java` |
| provider DTO precedent | `lumen-system/.../manage/dto/UserInternalSummary.java` |
| feign client + fallback precedent | `lumen-feign/.../feign/system/SystemUserApi.java` + `SystemUserApiFallback.java` |
| feign DTO precedent | `lumen-feign/.../feign/system/UserInternalSummary.java` |
| entities | `lumen-system/.../setting/entity/ExamItem.java` (modality/bodyId), `ExamBody.java` (name) |

## House rules

- `@author birdbro` header on EVERY new class; English javadoc; Apache-2.0 project style.
- Class+method javadoc on the INTERFACE; `@Service` on the impl (naming.md).
- Tests hit the SHARED test PG (docker 54329) — cleanup with hard DELETE, never soft
  delete; deterministic seed ids; do not invent new infra beyond the precedent's.
- TDD: run the new test FIRST, confirm RED (or the mirror-idiom's first GREEN if the
  behavior predates), then implement; quote command + exit code + counts, logs to a
  file under `/tmp/`.
- Build/test command prefix (foreground shells lose JAVA_HOME — Lombok crashes
  misleadingly without it):
  `cd /Users/birdbro/work/02-birdBro/00-github/lumenCollab/lumen-sev && export JAVA_HOME=/Library/Java/JavaVirtualMachines/jdk-11.jdk/Contents/Home`
  then `./mvnw -q -pl lumen-system -am test -Dtest=<TestClass>` (reactor builds FROM
  lumen-sev/, never `-f` from root). Full affected modules at the end: `-pl lumen-system,lumen-feign -am`.
- Commit the batch as ONE commit: `feat(sev): the setting internal exam-item catalog read + feign contract`
  (English subject+body; no Claude attribution line).

## Report

Write `<80 lines` to `openspec/sdd/reports/us-type-body-a.report.md` (what/TDD evidence
RED+GREEN commands+counts/files/self-review/issues), then reply with status
DONE | DONE_WITH_CONCERNS | BLOCKED | NEEDS_CONTEXT + one-line summary + report path.
