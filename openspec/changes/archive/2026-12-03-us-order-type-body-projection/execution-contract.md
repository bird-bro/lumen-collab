# Execution Contract

> Auto-generated compact bridge from planning artifacts.
> Do not duplicate full proposal/spec/design/tasks content here; cite source paths and line refs.
> Review AI-marked sections before applying. guard.sh checks contract existence + freshness.

## Source Map

- Proposal: `proposal.md`
- Specs: `specs/*/spec.md`
- Design: `design.md`
- Tasks: `tasks.md`

## Intent Lock

- **Change name**: us-order-type-body-projection
- **Problem to solve**:
The US wide tables need 检查类型/检查部位 columns before 检查项目 (user ask 2026-12-02,
the RCP diagnose-list column order), but the order read carries only the jsonb item refs
`{itemId, itemName, modality}` — no exam-type aggregation and no body part at all. The
frontend chose the **backend projection** (user ruling: 后端投影 over a client-side
catalog map): the page rows must carry the resolved display values so the UI consumes
row facts and never joins the item catalog itself (no lumen-us catalog table access —
per-service DB).

<!-- AI: summarize the above into 1-2 sentences -->
- **In scope**:

- **Out of scope**:
<!-- AI: extract 'Out of scope' items from the scope section above -->

## Approved Behavior

<!-- AI: review and confirm these verification scenarios -->
- `specs/api/spec.md`
5:### Requirement: Internal Exam-Item Catalog Read
18:#### Scenario: The internal list answers live items with resolved body names
26:#### Scenario: The internal family stays machine-facing
- `specs/us-station/spec.md`
5:### Requirement: Order Page Catalog Projection
15:#### Scenario: The page rows carry the exam type and body part
24:#### Scenario: An unresolvable item degrades to a null projection
33:#### Scenario: The catalog lookup is one batched call per page


## Design Constraints

- **Architecture/Decisions**:
- **D1 Provider (lumen-system, setting domain)**: new
  `org.birdbro.lumen.setting.controller.InternalExamItemController` at
  `GET /api/v1/setting/internal/exam-items/list?ids=…` answering
  `List<ExamItemInternalSummary>`. New `org.birdbro.lumen.setting.config.InternalExamItemApiWebConfig`
  scopes the interceptor to exactly this path. The interceptor REUSES the existing
  `org.birdbro.lumen.manage.config.InternalKeyInterceptor` (same-jar import — no copy,
  no edit; the manage family stays untouched). Console exam-item endpoints untouched.
- **D2 Provider read**: new setting service method `listInternalByIds(List<Integer> ids)`
  on the exam-item service family: batched item select (logic-delete auto-filtered by
  the MP `@TableLogic`), then ONE batched body select over the distinct bound
  `bodyId`s for the display names. A dangling body binding → null `bodyName`; missing/
  deleted item ids are simply ABSENT from the answer (the omission IS the degrade).
- **Technical constraints**:
<!-- AI: fill from proposal Constraints -->

## Task Batches

<!-- AI: review task batching; adjust goals/inputs/outputs per batch -->
8:- [x] 1.1 RED: `ExamItemInternalSummary` DTO (`org.birdbro.lumen.setting.dto`, `{id, modality, bodyName}`) + the service contract `listInternalByIds` on the setting exam-item service interface (javadoc: display-resolution D2 spirit; missing/deleted ids OMITTED; dangling body → null bodyName)
9:- [x] 1.2 GREEN: impl — batched item select (MP `@TableLogic` filters deleted) + ONE batched body select over the distinct `bodyId`s; dangling body binding → null `bodyName`
10:- [x] 1.3 RED→GREEN: `InternalExamItemController` (`/api/v1/setting/internal/exam-items/list?ids=…`) + `InternalExamItemApiWebConfig` (new setting-domain configurer reusing `manage.config.InternalKeyInterceptor`, scoped to exactly this path) + the `security.permit-all` entry for the one path in `application.yml` (the internal-users family precedent; design D1's outside-JWT-gates mechanism) — test: live/missing/deleted id mix answers live rows only; keyless call refused before the controller body (the internal-user test idiom)
11:- [x] 1.4 Console exam-item family untouched: the existing setting page tests stay green (run the lumen-system suite)
15:- [x] 2.1 `ExamItemInternalSummary` (`org.birdbro.lumen.feign.system`) + `SettingExamItemApi` (`name = "lumen-system-exam-items"`, `url = "${lumen.feign.system.url:}"`, `@GetMapping("/api/v1/setting/internal/exam-items/list")`) + `SettingExamItemApiFallback` (honest empty list; javadoc: optional-for-correctness display projection) — mirrors `SystemUserApi` byte-shape; registered on the same scan surface (no config edit)
16:- [x] 2.2 The Feign seam compiles and registers: `lumen-feign` builds; the consumer suite's `@MockBean` seam accepts the new client type
20:- [x] 3.1 RED: `RegistrationOrderView` += `examType` / `examBody` (additive nullable Strings) — assertion via the page read (no serializer change expected; plain fields)
21:- [x] 3.2 RED: `applyExamCatalogJoin` scenarios in the service test (`@MockBean` seam): ① multi-item rows aggregate DISTINCT values with 「、」 (order-stable, one value never duplicated); ② dangling/deleted itemIds + feign empty → null fields, page never fails; ③ exactly ONE catalog call per page carrying the DISTINCT itemId set; ④ empty-set page (legacy rows) triggers NO call
22:- [x] 3.3 GREEN: `applyExamCatalogJoin(IPage<...>)` called after `applyRegistrarNames` in `page()`; distinct-id collection from the rows' refs; per-row aggregation; `@Autowired` field DI (constructor stays byte-identical)
23:- [x] 3.4 The registrar-join + room-join + page predicates regressions stay green (run the lumen-us suite)
24:- [x] 3.5 RIDER (Batch C discovery): register `SystemUserApi.class` in the `UsApplication` clients array — the latent prod-boot breaker (the only registration surface lacked the @Autowired consumer; masked by the @MockBean seams + the stale running instance). Reflection guard test `UsApplicationFeignRegistrationTests` (RED asserted absent → GREEN); commit 8fd7b9c
28:- [x] 4.1 Full reactor build + the affected suites green (lumen-system, lumen-feign, lumen-us); log to file, report exit code + counts
29:- [x] 4.2 L2 spec check: the delta scenarios hold against the running service (page rows carry examType/examBody; the internal list answers live items; keyless refused)
30:- [x] 4.3 `/opsx:verify` → verify.md; then user API verification (the web change builds against the REAL projected rows)

## Test Obligations

<!-- AI: identify behaviors requiring failing-test-first from scenarios above -->
- **Behaviors requiring failing-test-first**: 
- **Required edge cases**: 
- **Regression-sensitive areas**: 

## Execution Mode

- **Mode**: `Inline` | `Batch Inline` | `SDD`
- **Selection rationale**: <!-- AI: choose based on task count and complexity -->

## Verification Dimensions

| Dimension | Status | Findings |
|:--|:--|:--|
| Completeness | Pending | - |
| Correctness | Pending | - |
| Coherence | Pending | - |

**Overall**: Pending

## Review Gates

- **Mandatory review points**: 
- **Blocking categories**: 

## Escalation Rules

- **When to rewind to proposing**: new scope appears; key design assumption wrong; interfaces change materially
- **When NOT to continue**: contract intent lock no longer matches proposal scope
