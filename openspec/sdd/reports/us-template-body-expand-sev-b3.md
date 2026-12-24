# Report — us-template-body-expand-sev · Batch 3 (task 4.1)

Status: DONE
Commit: 95325df `feat(us): expand-keys endpoint for the writing surface` (4 files, pathspec-isolated, pure additions)
Test runs: NOT run (house rule — user runs them in IDEA); no commands against the shared test server.

## What was implemented

- **Service** `UsReportTemplateService.listExpandKeys(Integer orderId, String modality)` — new
  additive interface method, class+method javadoc (degrade semantics on the interface, house shape).
- **Impl** `UsReportTemplateServiceImpl.listExpandKeys` (design D2/D4): `examOrderMapper.selectById`
  (additive-DI `@Autowired ExamOrderMapper` field, constructor byte-identical — the batch-1
  `examBodyService` precedent; `@TableLogic` makes selectById null for deleted rows too) →
  unknown/deleted order answers EMPTY; distinct non-null itemIds collected from `order.getExamItems()`
  via `LinkedHashSet` (null refs drop, duplicates collapse, first-seen order); empty collapsed set →
  EMPTY without the Feign call; otherwise `settingRepTempApi.listInternalExpandKeys(modality, itemIds)`;
  ANY degrade (null envelope, non-200 code, null data, thrown transport) → EMPTY + warn — mirrors the
  tree aggregation's 失败降级 shape. Modality rides verbatim, no blank-modality refusal (degrade-not-
  refuse, matching the batch-2 internal read; a blank modality naturally answers empty).
- **Controller** `UsReportTemplateController.expandKeys`: `GET /api/v1/us/report-templates/expand-keys
  ?orderId=&modality=` returning `List<Integer>`, `@PreAuthorize("hasAuthority('us:report:enter')")`,
  sibling javadoc/ApiOperation style. Path verified unambiguous: `/expand-keys` is single-segment;
  every existing template mapping (`/{id}/content`, `/personal/tree`, `/personal/{id}/content`) needs
  2+ segments and the root tree read is a different literal — no pattern overlap at all.

## Test-first evidence (expected RED, not run — user runs in IDEA)

- EXTENDED `UsReportTemplateApiTests` (the @MockBean Feign-seam family) — fixture plumbing first
  (`JdbcTemplate` + `UsReportFixtures.sweep` before/after hooks, the print-suite shape, `stamp()`
  helper), then 5 tests:
  - `expandKeysReturnTheInternalKeysForTheOrderItems` — seeded order (itemId 1024) + stubbed keys
    [901, 903] ride verbatim; Feign verified with `("US", [1024])`.
  - `expandKeysAnswerEmptyForAnUnknownOrderWithoutCallingSetting` — nonexistent id → 200 + EMPTY,
    `verify(never())` on the Feign seam.
  - `expandKeysAnswerEmptyWithoutCallingSettingWhenTheOrderCarriesNoItemIds` — `exam_items = []` AND
    all-refs-null variant → 200 + EMPTY, `verify(never())` both (brief rule 3: no Feign call).
  - `expandKeysDegradeToEmptyWhenTheSettingDomainIsDegradedOrUnreachable` — three degrade routes in
    one test: fallback 200+empty envelope, failed envelope (`R.ofFail A0500`), thrown transport →
    all 200 + EMPTY.
  - `expandKeysCollapseDuplicateAndNullItemIdsForTheFeignCall` — refs [null, 55, 55, 66] → Feign
    verified with exactly `[55, 66]` (`Mockito.argThat`).
  Expected RED before the impl: no `/expand-keys` mapping exists, so every call answers the framework
  404 body → all five fail on their `code == "200"` assertion.
- Test fixture shape: orders seeded via the existing `UsReportFixtures.seedOrder` (USRPT- sweep family,
  registered ids), exam_items variants set by jsonb UPDATE on the seeded row — sweep coverage intact.

## Files changed (all in commit 95325df)

- lumen-sev/lumen-us/src/main/java/org/birdbro/lumen/us/report/service/UsReportTemplateService.java
- lumen-sev/lumen-us/src/main/java/org/birdbro/lumen/us/report/service/impl/UsReportTemplateServiceImpl.java
- lumen-sev/lumen-us/src/main/java/org/birdbro/lumen/us/report/controller/UsReportTemplateController.java
- lumen-sev/lumen-us/src/test/java/org/birdbro/lumen/us/report/UsReportTemplateApiTests.java

## Self-review findings

- Delta scenarios: both covered — resolve-from-items (keys ride verbatim + collapsed ids ride Feign)
  and degrade-empty (unknown order / no item ids / fallback-empty / failed envelope / transport throw).
  The hit-rule semantics (ancestors ∪ child folders) live in the setting domain alone (D2, batch-2
  suite) — the US endpoint only mirrors the internal answer, by design.
- Naming: `listExpandKeys` overloads nothing (new method), no existing public signature touched,
  constructor byte-identical, no new files on the main side, comments ≤3 lines English (log messages
  follow the impl's existing Chinese house style).
- No overbuild: no perm-gate test row beyond the brief's five (same annotation as siblings), no new
  DTO (bare `List<Integer>`), no blank-modality refusal, no deleted-row re-check beyond @TableLogic.
- Compile risk (unverified — no build run per house rule): all new code mirrors existing patterns
  (`Mockito.argThat` lambda, `R.ofFail`, `CollUtil.isNotEmpty`, hutool `cn.hutool.core.collection`
  import). One judgment call flagged below.

## Issues / concerns

- Blank-modality refusal deliberately omitted: the brief's four-step flow names no modality guard and
  the spec's "it never errors the page" reads degrade-not-refuse; a blank modality rides Feign and
  answers empty (no public folder carries a blank modality). If the verify run wants the tree's A0400
  guard here too, it is a 4-line addition — flagged for the verify run only.
- `Mockito.reset` inside the degrade/collapse tests clears the @BeforeEach tree/content defaults for
  the remainder of each test — irrelevant (those tests never hit tree/content), same pattern the
  personal-save test already uses.
