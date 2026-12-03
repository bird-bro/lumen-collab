# Tasks — us-order-type-body-projection

> TDD: every build task pairs with its failing test first (the design D7 seams).
> Verification runs from `lumen-sev/` (reactor; explicit JDK 11 — see repo memory).

## 1. lumen-system — the setting internal catalog provider

- [x] 1.1 RED: `ExamItemInternalSummary` DTO (`org.birdbro.lumen.setting.dto`, `{id, modality, bodyName}`) + the service contract `listInternalByIds` on the setting exam-item service interface (javadoc: display-resolution D2 spirit; missing/deleted ids OMITTED; dangling body → null bodyName)
- [x] 1.2 GREEN: impl — batched item select (MP `@TableLogic` filters deleted) + ONE batched body select over the distinct `bodyId`s; dangling body binding → null `bodyName`
- [x] 1.3 RED→GREEN: `InternalExamItemController` (`/api/v1/setting/internal/exam-items/list?ids=…`) + `InternalExamItemApiWebConfig` (new setting-domain configurer reusing `manage.config.InternalKeyInterceptor`, scoped to exactly this path) + the `security.permit-all` entry for the one path in `application.yml` (the internal-users family precedent; design D1's outside-JWT-gates mechanism) — test: live/missing/deleted id mix answers live rows only; keyless call refused before the controller body (the internal-user test idiom)
- [x] 1.4 Console exam-item family untouched: the existing setting page tests stay green (run the lumen-system suite)

## 2. lumen-feign — the consumer contract

- [x] 2.1 `ExamItemInternalSummary` (`org.birdbro.lumen.feign.system`) + `SettingExamItemApi` (`name = "lumen-system-exam-items"`, `url = "${lumen.feign.system.url:}"`, `@GetMapping("/api/v1/setting/internal/exam-items/list")`) + `SettingExamItemApiFallback` (honest empty list; javadoc: optional-for-correctness display projection) — mirrors `SystemUserApi` byte-shape; registered on the same scan surface (no config edit)
- [x] 2.2 The Feign seam compiles and registers: `lumen-feign` builds; the consumer suite's `@MockBean` seam accepts the new client type

## 3. lumen-us — the page read join

- [x] 3.1 RED: `RegistrationOrderView` += `examType` / `examBody` (additive nullable Strings) — assertion via the page read (no serializer change expected; plain fields)
- [x] 3.2 RED: `applyExamCatalogJoin` scenarios in the service test (`@MockBean` seam): ① multi-item rows aggregate DISTINCT values with 「、」 (order-stable, one value never duplicated); ② dangling/deleted itemIds + feign empty → null fields, page never fails; ③ exactly ONE catalog call per page carrying the DISTINCT itemId set; ④ empty-set page (legacy rows) triggers NO call
- [x] 3.3 GREEN: `applyExamCatalogJoin(IPage<...>)` called after `applyRegistrarNames` in `page()`; distinct-id collection from the rows' refs; per-row aggregation; `@Autowired` field DI (constructor stays byte-identical)
- [x] 3.4 The registrar-join + room-join + page predicates regressions stay green (run the lumen-us suite)
- [x] 3.5 RIDER (Batch C discovery): register `SystemUserApi.class` in the `UsApplication` clients array — the latent prod-boot breaker (the only registration surface lacked the @Autowired consumer; masked by the @MockBean seams + the stale running instance). Reflection guard test `UsApplicationFeignRegistrationTests` (RED asserted absent → GREEN); commit 8fd7b9c

## 4. Verify

- [x] 4.1 Full reactor build + the affected suites green (lumen-system, lumen-feign, lumen-us); log to file, report exit code + counts
- [x] 4.2 L2 spec check: the delta scenarios hold against the running service (page rows carry examType/examBody; the internal list answers live items; keyless refused)
- [x] 4.3 `/opsx:verify` → verify.md; then user API verification (the web change builds against the REAL projected rows)
