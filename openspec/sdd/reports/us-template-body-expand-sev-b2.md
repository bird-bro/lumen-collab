# Report — us-template-body-expand-sev · Batch 2 (tasks 3.1–3.3 + sweep fix)

Status: DONE
Commit: 288febb `feat(setting): internal expand-keys read for template folders` (11 files, pathspec-isolated)
Test runs: NOT run (house rule — user runs them in IDEA); no commands against the shared test server.

## What was implemented

- **3.1** `RepTempService.listInternalExpandKeys(modality, itemIds)` (new additive interface
  method, class+method javadoc) + impl in `RepTempServiceImpl` (design D4): empty input → empty;
  anchor set = items' non-null `exam_item.body_id` ∪ `exam_body.up_id` ancestor chain
  (visited-set walk, `ExamItemMapper.selectBatchIds` — @TableLogic omits dangling/deleted items);
  hits = public folders (modality + type=1 + flag=0, not deleted) with `body_id` ∈ anchors; expanded
  = hits ∪ their `up_id` folder-ancestor chain (public folders only, dead end stops) ∪ immediate
  child folders (same public/modality filter); DISTINCT + ascending, never an error.
  Additive DI: `@Autowired ExamItemMapper examItemMapper` (constructor byte-identical, the
  batch-1 `examBodyService` field precedent).
- Endpoint `InternalRepTempController.expandKeys`: `GET /expand-keys?modality=&itemIds=`
  with `@RequestParam("itemIds") List<Integer>` — exactly the sibling `InternalExamItemController`
  param style (Spring binds comma-separated / empty string → list). No `requireModality` (degrade,
  not refuse — matches `listInternalTree`).
- **3.2** `application.yml` permit-all entry `/api/v1/setting/internal/rep-temps/expand-keys`
  (+1-line comment) + pin assertion in `InternalPermitAllConfigTests.usMachineReadFamiliesStayPermitAll`.
- **3.3** `SettingRepTempApi.listInternalExpandKeys` (GET `/api/v1/setting/internal/rep-temps/expand-keys`
  → `R<List<Integer>>`) + `SettingRepTempApiFallback` answering the DEGRADED empty-list form with the
  warning log, same shape as the tree fallback. No Feign registration change (existing clients-array entry).
- **Sweep fix** `SettingIntegrationTestBase.doSweepResidue`: `rep_temp` delete moved ABOVE `exam_body`
  (anchored stranded rows can never FK-fail later sweeps); re-order only, other lines untouched.

## Test-first evidence (expected RED, not run — user runs in IDEA)

- NEW `RepTempExpandKeysInternalApiTests` (7 tests = the three delta scenarios' full face):
  `hitByOwnBodyAnswersTheBoundFolder`, `hitByAncestorBodyCoversTheChildBodyItems`,
  `folderAncestorChainAndImmediateChildFoldersRide` (grandchild folder + child template must NOT ride),
  `danglingItemIdsAreSkippedNeverErrored`, `noAnchorHitAnswersTheEmptyList`,
  `emptyItemIdsAnswerTheEmptyList` (`?itemIds=` → `data` is a real empty array),
  `otherModalityFoldersNeverRideTheExpansion` (cross-modality folder only reachable by direct seed).
  Expected RED before 3.1 impl: every call 404s (no endpoint) → all fail on the 200-code assertion.
- EXTENDED `InternalPermitAllConfigTests.usMachineReadFamiliesStayPermitAll` (+ expand-keys pin).
  Expected RED before the yml entry: contains() = false.
- EXTENDED `SettingRepTempApiFallbackContractTest.expandKeysFallbackAnswersTheDegradedEmptyList`.
  Expected RED before 3.3: test-source compile break (interface/fallback lack the method).
- Sweep fix: no test (AfterAll safety net; the brief forbids running commands against the shared
  server, so a stranding simulation is out of scope — verified by inspection).

## Files changed (all in commit 288febb)

- lumen-sev/lumen-system/src/main/java/org/birdbro/lumen/system/setting/service/RepTempService.java
- lumen-sev/lumen-system/src/main/java/org/birdbro/lumen/system/setting/service/impl/RepTempServiceImpl.java
- lumen-sev/lumen-system/src/main/java/org/birdbro/lumen/system/setting/controller/InternalRepTempController.java
- lumen-sev/lumen-system/src/main/resources/application.yml
- lumen-sev/lumen-feign/src/main/java/org/birdbro/lumen/feign/system/SettingRepTempApi.java
- lumen-sev/lumen-feign/src/main/java/org/birdbro/lumen/feign/system/SettingRepTempApiFallback.java
- lumen-sev/lumen-system/src/test/java/org/birdbro/lumen/system/setting/RepTempExpandKeysInternalApiTests.java (new)
- lumen-sev/lumen-system/src/test/java/org/birdbro/lumen/system/setting/InternalPermitAllConfigTests.java
- lumen-sev/lumen-system/src/test/java/org/birdbro/lumen/system/setting/SettingIntegrationTestBase.java
- lumen-sev/lumen-system/src/test/java/org/birdbro/lumen/system/setting/RepTempBodyAnchorApiTests.java
- lumen-sev/lumen-us/src/test/java/org/birdbro/lumen/us/SettingRepTempApiFallbackContractTest.java

## Self-review findings

- Delta scenarios: all three covered (resolve-through-body-tree incl. parent-body hit + ancestor/
  child chain; degrade-empty incl. dangling/no-hit/empty-input; machine-facing pin). Feign mirror
  matches the sibling degraded-empty semantics; batch-3 caller translates degrade → empty.
- Naming: kebab-case files, `listInternalExpandKeys` overloads nothing (new method), no existing
  public signature touched; only my 11 files in the commit; `openspec/sdd/progress.md` (harness-owned)
  left uncommitted.
- No overbuild: no modality re-validation (degrade not refuse), no new DTO, no index/migration,
  mapper-direct reads mirror `ExamItemServiceImpl.listInternalByIds` house style.
- One scope judgment: `RepTempBodyAnchorApiTests` javadoc said "the class sweep deletes bodies
  first" — made false by the sweep fix; corrected the 2-line parenthetical (same batch, truthfulness).

## Issues / concerns

- None blocking. Idea-jar note: the 7 new tests need the shared test server (`AUTH_TEST_*` env),
  same as batch-1's anchor suite; `?itemIds=` empty-string binding relies on Spring's
  StringToCollectionConverter (empty → empty list) — if it ever 400s instead, the empty-input
  scenario should switch to an absent-param contract decision (flagged for the verify run only).
