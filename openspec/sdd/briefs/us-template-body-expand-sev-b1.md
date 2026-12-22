# Brief — us-template-body-expand-sev · Batch 1 (backend, tasks 1.1–2.1)

Change: `openspec/changes/us-template-body-expand-sev` · Acceptance bar: the delta scenarios in
its `specs/exam-setting/spec.md` (requirements "Template Folder Body Anchor" + the MODIFIED
"Report Template Columns" / "Report Template Endpoints" blocks). Design D1/D6 in its `design.md`
are binding. Read those three files first — nothing else under openspec/.

## Task 1.1 (RED) — V71 migration + migration test

- New `lumen-sev/lumen-system/src/main/resources/db/migration/V71__rep_temp_body_anchor.sql`:
  nullable `body_id integer REFERENCES exam_body (id)` on `rep_temp`. Follow the exact
  schema-qualification + formatting conventions of V68/V69 in the same directory. BEFORE naming
  V71, re-check `ls .../db/migration | sort -V | tail -3` — a parallel session may have taken V71;
  if taken, take the next free number and say so in the report.
- New migration test following the house pattern (read `RepTempContentV3MigrationTests.java`
  first): assert the column exists, is nullable, carries the FK to `exam_body`, and re-applies
  as a no-op.

## Task 1.2 (RED→GREEN) — entity + requests + validation

- `RepTemp` entity: add nullable `bodyId` (Integer) in the existing field/javadoc style.
- The create/update request DTOs behind `RepTempController` POST / `PUT /{id}` (find the exact
  classes; `TempUpdateRequest` exists): add optional `bodyId`. No existing public method
  signature changes (additive fields only; overloading rule).
- Service validation in `RepTempServiceImpl` (additive private helper + checks):
  - `bodyId` accepted ONLY on folder rows: flag=0 AND type=1. A template row (flag=1) or private
    row (type=2) sending non-null `bodyId` → content-free reject, no row mutated.
  - The value must reference an ENABLED `exam_body` of the ROW's modality; unknown / disabled /
    other-modality → content-free reject.
  - null `bodyId` unbinds (full-replace PUT semantics — clearing is a normal update).
- New `RepTempBodyAnchorApiTests` in the family style of `AuthRepTempApiTests` /
  `RepTempContentApiTests` (read one first): bind-echo, clear, template-row refusal,
  private-row refusal, wrong-modality refusal, disabled-body refusal, unknown-id refusal.

## Task 2.1 — console read echo

- The CONSOLE face's tree-node DTO and page-row DTO (the classes behind `RepTempController`
  `/api/v1/setting/rep-temps/tree` and `/page`; NOT the internal `RepTempInternalNode`): add
  `bodyId` + `bodyName` — NULL on unbound rows; template rows carry neither.
- `bodyName` resolves server-side from `exam_body.name` (display-resolved; reuse whatever body
  lookup the setting domain already has — do not add new infrastructure).

## HOUSE RULES (binding)

- **Never run mvnw / backend tests yourself.** The user runs them in IDEA. In the report record
  each new/changed test class + the expected outcome (RED-first intent for new assertions). Do
  not fabricate run results.
- Comments ≤3 lines, non-obvious facts only, English. `@author birdbro` in every NEW class
  header. Do not modify existing public method signatures.
- Touch NO files outside this brief's set (parallel sessions share this worktree). No `git add -A`.

## Commit

Pathspec-isolated over exactly your files, English message:

```
git add <files> && git commit <files> -m "feat(setting): rep_temp body-part anchor for template folders"
```

## Report

Write `openspec/sdd/reports/us-template-body-expand-sev-b1.md` (<80 lines): what you implemented,
test-first evidence (class names + expected RED statements), files changed, self-review, concerns.
Status line: DONE | DONE_WITH_CONCERNS | BLOCKED | NEEDS_CONTEXT.
