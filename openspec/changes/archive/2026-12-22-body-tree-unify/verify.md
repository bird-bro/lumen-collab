---
verify:
  change: body-tree-unify
  date: 2026-12-22
  overall: PASS
  stacks:
    backend:
      L1: PASS
      L2: "31/31"
      L3: PASS
    lumen-web:
      L1: PASS
      L2: "31/31"
      L3: PASS
---

# Verification: body-tree-unify

## backend

| Layer | Status | Detail |
|:---|:---|:---|
| L1 build | PASS | compile rides the reactor run; exit=0; `logs/test-backend.log` |
| L2 spec | 31/31 | all live scenarios IMPLEMENTED (detail below) |
| L3 tests | PASS | `./mvnw test -q` full reactor; exit=0, zero failures; `logs/test-backend.log` |

## lumen-web

| Layer | Status | Detail |
|:---|:---|:---|
| L1 build | PASS | `pnpm build` exit=0 (batch-2 agent) + post-fix `tsc --noEmit` clean |
| L2 spec | 31/31 | same scenario set, frontend half |
| L3 tests | PASS | `pnpm test` — 48 files / 815 passed on the final web tree (`8d9738a`); no web changes since |

## Scenario alignment

| Requirement (capability) | Scenarios | Status | Evidence |
|:---|:---|:---|:---|
| Exam Body Group Columns (exam-setting, REMOVED) | 1 | IMPLEMENTED | V73 drops the table; `BodyTreeMergeMigrationTests` pins former groups as top-level nodes |
| Body Group and Body Endpoints (exam-setting, REMOVED) | 1 | IMPLEMENTED | `ExamBodyGroupController` deleted; endpoints 404; consumers moved |
| Body Endpoints (exam-setting, ADDED) | 2 | IMPLEMENTED | `ExamBodyController` list = whole forest; CRUD + `setting:body:*` gating unchanged; ExamBodyApiTests |
| Exam Body Columns (exam-setting, MODIFIED) | 4 | IMPLEMENTED | V73 merge convergence + pure up_id tree; `BodyTreeMergeMigrationTests` 3/3 + seed pins updated (`SettingSchemaSeedTests` 4/4); device fields carried |
| Exam Body Page with In-Page Group Management (web-system-console, MODIFIED) | 7 | IMPLEMENTED | tree editor (root/child create, blocked delete, refresh, centered columns, expanded forest, keyword prune); `exam-body-page.test.tsx` 12/12 |
| Exam Item Page (web-system-console, MODIFIED) | 11 | IMPLEMENTED | body-tree picker (any node), group filter retired, carried chrome/table/drawer scenarios; `exam-item-page.test.tsx` 15/15 |
| Template Folder Body Anchor Binding (web-system-console, MODIFIED) | 5 | IMPLEMENTED | binding tree picker (container = descendant coverage), null unbind, personal absence, echo; `rep-temp-page.test.tsx` 50/50 |

(3 of the 31 are deprecated-in-place scenario bodies preserved for history per the
house supersession pattern — each carries its superseded-by note.)

## Issues

- None blocking. Review-round fixes landed same-batch: V73 excludes `ut组_` fixture
  groups (ut-poisoning ruled unacceptable — Flyway applies inside routine suite
  boots), the false sibling-name-uniqueness SHALL amended out of the delta prose,
  the `rep_temp` DI comment reworded (commit "fix(setting): the body merge excludes
  ut fixture groups (review)").
- Process note: the implementer commit `782e7ca` was re-created as `b540851` after
  an index-contamination repair (an amend swept the parallel batch's staged files;
  content identical, the web fix correctly rides `8d9738a`).
