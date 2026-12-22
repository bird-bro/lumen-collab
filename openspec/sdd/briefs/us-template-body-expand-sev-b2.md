# Brief — us-template-body-expand-sev · Batch 2 (backend, tasks 3.1–3.3 + sweep fix)

Change: `openspec/changes/us-template-body-expand-sev` · Acceptance bar: the delta scenarios in
its `specs/exam-setting/spec.md` requirement "Template Expand Keys (Internal)" (all three
scenarios). Design D4/D5 in its `design.md` are binding. Batch 1 (commit 86f4fa3) already landed:
`rep_temp.body_id` + validation + console echo — build on it, do not re-read whole specs.

## Task 3.1 (RED→GREEN) — expand-keys computation + internal endpoint

- New interface method on `RepTempService` (class+method javadoc on the interface, impl in
  `RepTempServiceImpl`): given `modality` + a list of exam item ids, return the DISTINCT public
  folder ids (flag=0, type=1, modality match, not deleted) to expand:
  1. anchor set = the items' non-null `exam_item.body_id` values ∪ each body's `exam_body.up_id`
     ancestor chain (visited-set the walk; dangling item ids and missing bodies are skipped);
  2. hit folders = `body_id` ∈ anchor set;
  3. expanded = hit folders ∪ their `up_id` folder-ancestor chain ∪ their immediate child
     folders (flag=0). No hits / empty input → empty list, never an error.
- Endpoint on `InternalRepTempController`: `GET /expand-keys?modality=&itemIds=` (itemIds
  comma-separated — follow the controller's existing param/permit annotation style exactly; the
  sibling reads are the pattern).
- New `RepTempExpandKeysInternalApiTests` (family style of the batch-1
  `RepTempBodyAnchorApiTests`): hit-by-own-body, hit-by-ancestor-body (folder bound to a PARENT
  body, item on the child body), folder-ancestor + immediate-child inclusion, dangling-item skip,
  no-hit empty, empty itemIds empty, modality mismatch ignored.

## Task 3.2 — permit-all pin

- Join the expand-keys path to the same internal machine-read permit-all mechanism the sibling
  rep-temps internal reads use, and extend `InternalPermitAllConfigTests` so the pin enumerates
  the new path (permit-all lifeline rule: a missing pin = the Feign read dies silently).

## Task 3.3 — Feign client

- `SettingRepTempApi` + `SettingRepTempApiFallback` (lumen-feign): new GET
  `/api/v1/setting/internal/rep-temps/expand-keys` → `R<List<Integer>>`; the fallback answers the
  DEGRADED empty-list form exactly the way the sibling read fallbacks do (read them first; the US
  caller in batch 3 translates degrade → empty). Extend the fallback/consumer test the same way
  the existing rep-temps Feign tests do.

## Sweep-order fix (review follow-up from batch 1 — required here)

- `SettingIntegrationTestBase` deletes `exam_body` (~line 340) BEFORE `rep_temp` (~line 349).
  Move the `rep_temp` delete ABOVE the `exam_body` delete so an anchored test row stranded by a
  hard JVM kill can never FK-fail later sweeps. Re-order only — do not touch any other sweep
  line; run no commands against the shared server.

## HOUSE RULES (binding)

- **Never run mvnw / backend tests yourself.** The user runs them in IDEA. Record each new/changed
  test class + expected outcome (RED-first intent). Do not fabricate run results.
- Comments ≤3 lines, non-obvious facts only, English. `@author birdbro` in every NEW class header.
  No existing public method signature changes (new interface methods are additive; overload, never
  edit, existing ones). Touch NO files outside this brief's set. No `git add -A`.

## Commit

Pathspec-isolated over exactly your files, English message:

```
git add <files> && git commit <files> -m "feat(setting): internal expand-keys read for template folders"
```

## Report

Write `openspec/sdd/reports/us-template-body-expand-sev-b2.md` (<80 lines): what you implemented,
test-first evidence (class names + expected RED statements), files changed, self-review, concerns.
Status line: DONE | DONE_WITH_CONCERNS | BLOCKED | NEEDS_CONTEXT.
