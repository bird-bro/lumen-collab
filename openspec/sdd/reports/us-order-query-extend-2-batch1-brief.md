# Brief — us-order-query-extend-2 Batch 1 (backend, tasks 1.1–1.3)

## Task

Widen `GET /api/v1/us/orders` + `/status-counts` (TDD: red → green):
1. 检查室 `roomId` `Integer` → `List<Integer>` (IN-set; comma binding; empty/absent = no filter)
2. 来源 `patientSource` `String` → `List<String>` (IN over `patient_snapshot->>'patientSource'`)
3. NEW 登记时间 `createTimeStart`/`createTimeEnd` (`Date`, `@DateTimeFormat yyyy-MM-dd HH:mm:ss`) bounding `create_time`
4. NEW 报告医生 `reportDoc` (String contains) + 报告时间 `reportTimeStart`/`reportTimeEnd` — **truthful-empty placeholders**: when ANY report param is present the predicate is an honest FALSE (no order carries a report yet; NEVER a no-op). Fixed param names; the report-workflow change swaps the predicate later.
5. NEW 申请时间 `hisApplyTimeStart`/`hisApplyTimeEnd` (`Date`) — regex-guarded date-level cast of `us_registration_ext.apply_time` (varchar free text): `apply_time ~ '^\d{4}-\d{2}-\d{2}' AND SUBSTRING(apply_time FROM 1 FOR 10)::date BETWEEN {start}::date AND {end}::date` — malformed/blank rows silently exclude; the cast never errors. Param family `hisApply*` (the `applyTime*` names are TAKEN by the 检查时间 anchor).
6. NEW 申请医生 `hisApplyDoctor` + 申请科室 `hisApplyDept` (String contains/LIKE) over the ext columns.
7. All compose AND-wise with status/keyword; the status-count meter narrows with EVERY new key (ONE shared builder).

## Where

- DTO: `lumen-us/src/main/java/org/birdbro/lumen/us/dto/RegistrationOrderPageQuery.java` (the two type widenings + six new fields; update the class javadoc)
- Predicate builder: `lumen-us/src/main/java/org/birdbro/lumen/us/service/impl/RegistrationOrderServiceImpl.java` — `appendWideConditions` (line ~541) is THE shared builder (page via `wideQueryWrapper` + meter via `statusCounts`); extend it. The ext table reach = `EXISTS (SELECT 1 FROM us_registration_ext e WHERE e.order_id = exam_order.id AND ...)` (the exam-items EXISTS idiom at line ~568; `us_registration_ext.order_id` is the 1:1 PK — V2__us_registration_ext.sql).
- Tests: `lumen-us/src/test/java/org/birdbro/lumen/us/UsRegistrationApiTests.java` (+ `UsRegistrationRoomTests` for the room shape; base `UsIntegrationTestBase`). Extend the existing compose test family; fixtures seed ext rows via the create/amend bodies (`ext.applyDept/applyDoctor/applyTime` — the UI writes `applyTime` like `2026-11-26 14:32`; seed BOTH a well-formed `2026-11-26 14:32:00` and a malformed value for the cast-exclusion case).

## Rules

- TDD strict: failing tests first (1.1), confirm RED, then implement (1.2), confirm GREEN. Red flag = implementing before the test fails.
- JDK 11: `export JAVA_HOME=/Library/Java/JavaVirtualMachines/jdk-11.jdk/Contents/Home`. Build from `lumen-sev/` ONLY (reactor rule): `./mvnw -pl lumen-us -am test -q > /tmp/us-batch1-test.log 2>&1`. Redirect output; report exit code + counts + key failure lines only.
- NEVER modify existing public method signatures beyond the spec'd DTO type widening (in-repo callers update with it). Hutool first (StrUtil/CollUtil). `@author birdbro` on new files.
- Test sweep: shared test library — hard-DELETE fixtures your tests create (no soft-delete), follow the existing base-class fixture family.
- Commit at batch end: path-scoped `git add` of ONLY `lumen-sev/lumen-us/src/...` files you touched (the worktree has UNRELATED dirty files — never `git add -A`/`git add .`), English message, subject prefix `feat(us-sev):`.
- The API delta (task 1.3 first half) is DONE BY THE ORCHESTRATOR — do not touch `openspec/`.

## Edge cases the tests must pin

- single scalar `roomId=2` binds (one-element set — wire compat); `roomId=1,2` IN; empty = all; null-room rows excluded under a non-empty set
- `patientSource` IN incl. the snapshot-key match; empty = all
- report filter over any row set ⇒ 0 rows (truthful-empty)
- malformed `apply_time` (`not-a-date`) + blank ⇒ excluded, no SQL error; well-formed in-range ⇒ match; out-of-range ⇒ no match
- meter parity: one assertion that statusCounts carries the same new keys (e.g. room IN-set narrows the meter identically)
