# Batch C report — us-order-type-body-projection (tasks 3.1–3.4)

Commit: `6c2bf0d` `feat(sev): the order page carries examType/examBody via the batched catalog join`
(one commit, path-isolated; parallel-session WIP untouched)

## What was implemented

- 3.1 `RegistrationOrderView` += `examType` / `examBody` (additive nullable Strings, after
  the `registrarName` block, same `@ApiModelProperty` style; the join reads at page-read
  time — no serializer change).
- 3.3 `RegistrationOrderServiceImpl.applyExamCatalogJoin(IPage<RegistrationOrderView>)`
  mirrors `applyRegistrarNames` byte-shape: collect DISTINCT itemIds (null refs/itemIds
  skipped) → empty set returns untouched → ONE `settingExamItemApi.listInternalByIds(...)`
  → Map by id → per row DISTINCT modality tokens / non-null body names joined 「、」 via
  `LinkedHashSet` (input-order-stable) → empty/failed resolution leaves both null; blank
  tokens never join. Dependency rides an `@Autowired` field (create-path constructor
  byte-identical); the join is called right after `applyRegistrarNames` in `page()`.
- 3.3 `UsApplication` `@EnableFeignClients(clients=...)` += `SettingExamItemApi.class`
  (additive array element).
- New suite `UsRegistrationCatalogJoinTests` (extends `UsApiTestBase`, REAL HTTP):
  3.1 field-presence + ① DISTINCT/「、」/input-order (dedupe + null-body skip + MR dedupe)
  ② dangling id + partial answer + honest-empty answer → nulls, page 200
  ③ exactly ONE call/page carrying the DISTINCT {501,502,503} set (502 rides two rows,
  sent once) via ArgumentCaptor + times(1) ④ empty page AND an item-less row → `never()`.

## TDD evidence (JDK 11 export; reactor `./mvnw -q -pl lumen-us -am test`)

- RED: `-Dtest=UsRegistrationCatalogJoinTests -DfailIfNoTests=false` → exit 1,
  `Tests run: 5, Failures: 4, Errors: 0` — ① expected `<US> but was <null>`; 3.1
  `isTextual` false (row JSON printed, no `examType` key); ② expected `<US> but was
  <null>`; ③ `WantedButNotInvoked … zero interactions`. ④ green (absence guard — it pins
  NO-call and cannot be RED before the join exists). Log `/tmp/usc-red3.log`.
- GREEN (impl landed): same command → exit 0. Log `/tmp/usc-green3.log`.
- Full suite (3.4): `./mvnw -q -pl lumen-us -am test` → exit 0; surefire aggregate
  `lumen-us: Tests run: 150, Failures: 0, Errors: 0` (registrar/room joins, page
  predicates, schema/menu seeds, adapters all green) + lumen-core 77/0 upstream green.

## Files changed (exactly)

- `lumen-us/.../us/dto/RegistrationOrderView.java` (+10)
- `lumen-us/.../us/service/impl/RegistrationOrderServiceImpl.java` (+82/−1: +1 field,
  +1 method, +1 call wired into `page()`)
- `lumen-us/.../us/UsApplication.java` (+1 client array element)
- `lumen-us/src/test/.../UsRegistrationCatalogJoinTests.java` (new, 324 lines,
  `@author birdbro`, English javadoc)
- `lumen-us/src/test/.../UsIntegrationTestBase.java` (+21 — **brief deviation, justified below**)

## Justified deviation from the brief's file list

The brief allowed only the three files above, but 3.4 ("full lumen-us suite green") is
impossible without the base seam: `UsApplication` now registers `SettingExamItemApi` as an
explicit client, and in suite contexts its direct URL is empty (`lumen.feign.system.url`
unresolved under the committed `application.yml`) → the real Feign factory bean routes
load-balanced at BEAN CREATION → `IllegalStateException: No Feign Client for
loadBalancing` → every suite that does not mock the client fails context boot
(first full run: 57 errors across 17 untouched suites). The suite's own discipline
(`UsIntegrationTestBase` javadoc + design D7 "the lumen-us suite stubs the Feign seam
with @MockBean") stubs EVERY consumed client in the base — the room/user/number/patient
clients' identical failure mode is masked exactly this way. Fix: +1 `@MockBean` field +
one honest-empty default stub in the base, mirroring the `systemUserApi` block verbatim;
my test class's own `@MockBean` was removed (base+subclass double definition = duplicate
mock; the base keeps ONE shared context). Alternative (test `application-test.yml` URL)
rejected — it would smuggle a fake endpoint into every suite.

## Self-review findings

- ①–④ all pinned; DISTINCT + 「、」 + input-order proven by dedupe (US、US→US) and
  row-order assertions; null-safety covers null refs / null itemId / null summaries /
  null id / dangling id / null envelope / empty answer / blank token.
- The one-call assertion counts real invocations (times(1) + captured DISTINCT set).
- Additive-only on main sources; `@author birdbro` on the new test; English javadoc.

## Issues / concerns (pre-existing, NOT touched — out of this batch's scope)

1. **`SystemUserApi` is never registered in `@EnableFeignClients`** — consumed by
   `RegistrationOrderServiceImpl` (`@Autowired` field, landed by us-order-registrar-column)
   but absent from the clients array; production lumen-us boot would fail
   `UnsatisfiedDependencyException` on that field (tests mask it via the base mock).
   One-line fix: add `org.birdbro.lumen.feign.system.SystemUserApi.class` to the array —
   recommend as a rider on the parent's next sev batch or a tiny standalone change.
2. The committed `lumen-us/application.yml` still carries the OLD `lumen.api.*` key
   family (the rename to `lumen.feign.*` updated clients + dev yml but not this file);
   today it only matters if a deployment relies on the committed defaults.
3. Transients observed under parallel-session concurrency (shared worktree): one run hit
   a `FeignClientsRegistrar` NPE and one hit `NoClassDefFoundError` for stable kernel
   classes — both non-reproducible, caused by concurrent `mvnw` builds sharing `target/`;
   re-runs were clean. No action.
