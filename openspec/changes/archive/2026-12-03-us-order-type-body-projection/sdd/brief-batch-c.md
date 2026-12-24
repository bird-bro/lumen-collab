# Brief — Batch C: lumen-us page-read join (tasks 3.1–3.4)

Change: `us-order-type-body-projection`. Depends on Batch A (DONE): the feign contract
`org.birdbro.lumen.feign.system.SettingExamItemApi.listInternalByIds(List<Integer> ids)`
→ `R<List<ExamItemInternalSummary>>` (`{id, modality, bodyName}`; fallback = honest empty
list) EXISTS. Design D5–D7 govern. The join mirrors `applyRegistrarNames` EXACTLY.

## Tasks (TDD per task)

- 3.1 RED: `RegistrationOrderView` += `examType` / `examBody` (additive nullable
  Strings, javadoc: 检查类型/检查部位 display projections — catalog-joined read-time,
  null = unresolvable). Assert through the page read (plain fields; no serializer
  change expected).
- 3.2 RED: `applyExamCatalogJoin` scenarios in the service test (the `@MockBean`
  SettingExamItemApi seam — mirror how the suite stubs `SystemUserApi`):
  ① multi-item rows aggregate DISTINCT resolved values with 「、」 (input-order-stable;
  one value never duplicated);
  ② dangling/deleted itemIds + feign empty answer → null fields, page never fails;
  ③ exactly ONE catalog call per page carrying the DISTINCT itemId set (duplicates
  across rows collapse);
  ④ a page with NO item refs triggers NO call.
- 3.3 GREEN: `applyExamCatalogJoin(IPage<RegistrationOrderView>)` called right after
  `applyRegistrarNames` in `page()`:
  1. collect DISTINCT itemIds from the rows' `examItems` refs (null refs skipped);
  2. empty set → return untouched;
  3. ONE `settingExamItemApi.listInternalByIds(itemIds)` → Map by id;
  4. per row: `examType` = DISTINCT modality tokens joined 「、」; `examBody` = DISTINCT
     non-null body names joined 「、」;
  5. empty/failed resolution → both stay null.
  The dependency rides an `@Autowired` field (the `systemUserApi` additive-DI precedent —
  the create-path constructor stays byte-identical).
  ALSO: `UsApplication` `@EnableFeignClients(clients = {...})` gains
  `SettingExamItemApi.class` (additive array element — the SystemRoomApi precedent).
- 3.4 The registrar/room joins + page predicates regressions stay green (full lumen-us
  suite).

## Mirror sources

| What | Path (under `lumen-sev/`) |
|:--|:--|
| the join precedent | `lumen-us/.../us/service/impl/RegistrationOrderServiceImpl.java` → `applyRegistrarNames` (~line 496) |
| additive-DI precedent | same file — `@Autowired private ...SystemUserApi systemUserApi;` (~line 166) |
| view fields | `lumen-us/.../us/dto/RegistrationOrderView.java` (add `examType`/`examBody` after `registrarName` block, same javadoc style) |
| feign registration precedent | `lumen-us/.../us/UsApplication.java` `@EnableFeignClients(clients = {...})` (~line 56) |
| consumer test seam | the lumen-us suite's existing `@MockBean(SystemUserApi.class)` usages (grep the test tree) |
| feign contract (read-only) | `lumen-feign/.../feign/system/SettingExamItemApi.java` + `ExamItemInternalSummary.java` (Batch A output) |

## House rules

- `@author birdbro` headers on NEW classes only; English javadoc; additive-only — the
  ONLY pre-existing files touched are `RegistrationOrderView.java` (+2 fields),
  `RegistrationOrderServiceImpl.java` (+1 method +1 field +1 call),
  `UsApplication.java` (+1 client in the array). Nothing else.
- Aggregation uses 「、」 and DISTINCT in input order (LinkedHashMap/LinkedHashSet).
- TDD: RED first (quote command + exit + counts, logs to /tmp files).
- Build/test prefix (JDK 11 export REQUIRED — Lombok crashes without it):
  `cd /Users/birdbro/work/02-birdBro/00-github/lumenCollab/lumen-sev && export JAVA_HOME=/Library/Java/JavaVirtualMachines/jdk-11.jdk/Contents/Home`
  then `./mvnw -q -pl lumen-us -am test -Dtest=<TestClass>` (reactor from lumen-sev/).
- Shared test PG (54329): hard DELETE cleanup, deterministic ids, parallel-suite-safe.
- Commit the batch as ONE commit: `feat(sev): the order page carries examType/examBody via the batched catalog join`
  (English; no attribution line).

## Report

Write ≤80 lines to `openspec/sdd/reports/us-type-body-c.report.md` (what/TDD evidence
RED+GREEN/files/self-review/issues), then reply Status (DONE | DONE_WITH_CONCERNS |
BLOCKED | NEEDS_CONTEXT) + one-line summary + report path.
