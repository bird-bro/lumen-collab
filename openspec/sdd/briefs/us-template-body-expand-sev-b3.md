# Brief — us-template-body-expand-sev · Batch 3 (backend, task 4.1)

Change: `openspec/changes/us-template-body-expand-sev` · Acceptance bar: the delta scenarios in
its `specs/exam-report/spec.md` requirement "Template Expand Keys for the Writing Surface" (both
scenarios). Batch 2 landed the internal read + `SettingRepTempApi.expandKeys` (lumen-feign) — read
`openspec/sdd/reports/us-template-body-expand-sev-b2.md` for the exact method signature before
wiring. Design D2/D3/D4 in the change's `design.md` are binding.

## Task 4.1 (RED→GREEN) — US expand-keys endpoint

- `UsReportTemplateService` interface + impl (additive method; class+method javadoc on the
  interface): given `orderId` + `modality`, return `List<Integer>`:
  1. load the order via `examOrderMapper.selectById(orderId)` (the lifecycle service's seam —
     unknown/deleted order → EMPTY list, never an error);
  2. collect the distinct non-null `itemId` values from `order.getExamItems()` (`ExamItemRef`,
     lumen-core — the print/history services show the access pattern);
  3. empty itemIds → empty list WITHOUT the Feign call;
  4. otherwise call the batch-2 Feign method; ANY degrade (failed/degraded R, exception) →
     empty list. Mirror the existing tree aggregation's degrade shape in
     `UsReportTemplateServiceImpl` (read it first — 失败降级空树 is the house pattern).
- `UsReportTemplateController`: `GET /api/v1/us/report-templates/expand-keys?orderId=&modality=`
  returning `List<Integer>` — same `@PreAuthorize("hasAuthority('us:report:enter')")` gate and
  javadoc style as the sibling tree/content reads. The literal path outranks the `/{id}/content`
  template (Spring exact-match precedence) — verify no ambiguity with the existing mappings.
- Extend `UsReportTemplateApiTests` (the @MockBean Feign-seam family): happy path returns the
  internal keys; unknown order → empty; empty items → no Feign call; Feign degrade/failure →
  empty; null/duplicate itemIds collapsed.

## HOUSE RULES (binding)

- **Never run mvnw / backend tests yourself.** The user runs them in IDEA. Record each new/changed
  test class + expected outcome (RED-first intent). Do not fabricate run results.
- Comments ≤3 lines, non-obvious facts only, English. `@author birdbro` in every NEW class header.
  No existing public method signature changes (new interface methods are additive). Touch NO files
  outside this brief's set. No `git add -A`.

## Commit

Pathspec-isolated over exactly your files, English message:

```
git add <files> && git commit <files> -m "feat(us): expand-keys endpoint for the writing surface"
```

## Report

Write `openspec/sdd/reports/us-template-body-expand-sev-b3.md` (<80 lines): what you implemented,
test-first evidence (class names + expected RED statements), files changed, self-review, concerns.
Status line: DONE | DONE_WITH_CONCERNS | BLOCKED | NEEDS_CONTEXT.
