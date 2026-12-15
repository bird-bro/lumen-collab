# Brief — us-operation-log · Batch 1 (backend, tasks 1.1–1.3)

Change: `openspec/changes/us-operation-log` · Spec: `openspec/changes/us-operation-log/specs/us-operation-log/spec.md` (requirement "AMEND diff detail" — the two non-characterization scenarios are your acceptance bar). Design decisions 1–2 in `openspec/changes/us-operation-log/design.md` are binding.

## Task 1.1 (RED) — station test family

Locate the existing station order test family under `lumen-sev/lumen-us/src/test/java/org/birdbro/lumen/us/station/` and extend it with two cases against `RegistrationOrderServiceImpl.amend`:

1. amend changing 姓名 (patientSnapshot.name) + 申请医生 (ext.applyDoctor) writes the AMEND `us_order_operation_log` row whose `detail` names exactly those two fields as `字段: 旧值→新值` (semicolon-joined), no other fields.
2. amend whose patch values all equal the stored snapshot writes the AMEND row with `detail = null`.

**HOUSE RULE — never run mvnw / backend tests yourself.** The user runs backend tests in IDEA. Record the failing-first intent: list the exact test class/method names + the IDEA/mvnw command the user should run, and state expected RED (assertion on detail). Do not fabricate a RED run.

## Task 1.2 (GREEN) — diff builder

In `lumen-sev/lumen-us/src/main/java/org/birdbro/lumen/us/station/service/impl/RegistrationOrderServiceImpl.java`:

- Server-computed diff inside `amend` (server is truth): compare the STORED order against the INCOMING patch over exactly the ten editable dialog fields — 姓名 name / 性别 gender / 年龄 age / 影像号 patId / 门诊号 cardNo / 住院号 admissionNumber / 床位号 bedNumber (patientSnapshot) + 临床诊断 note / 申请科室 applyDept / 申请医生 applyDoctor (ext). Other amend payload members (examItems/roomId/bookingTime/emgFlag/applyTime/pregnancyStatus/gestationalWeeks) are pass-through — never in the diff.
- Each changed field renders `字段名: 旧→新`; changed fields joined `；`; unchanged omitted; no change → null.
- Overflow guard: each side of a value caps at 40 chars (append `…` when cut); the joined text truncates field-by-field to fit `detail varchar(255)` ending with `…`.
- Field labels: the dialog's Chinese names listed above. Gender: if a dict-label helper is already injectable/available in this service, resolve 1/2 codes to 男/女 for BOTH sides; otherwise keep the raw code — do not add new infrastructure.
- Wire the built diff into the existing AMEND `logOperation(...)` call (currently passes null detail, ~line 896). Do NOT touch any other write point or action token.
- Private helper in the same class; no new class, no public-method signature changes (overloading rule). Comments ≤3 lines, non-obvious facts only. `@author birdbro` only for NEW files (none expected).

## Task 1.3 — scope guard

`rg -n 'logOperation\(' lumen-us/src/main/java` — confirm every other call site's action token + detail argument is byte-unchanged vs `git diff`.

## Commit

Commit ONLY your files, pathspec-isolated (parallel session shares this worktree):
```
git add <your files> && git commit <your files> -m "feat(us): amend operation log records the changed-field diff"
```
English message. Do not `git add -A`, do not touch `.agents/` or other sessions' staged files.

## Report

Write `openspec/sdd/reports/us-operation-log-b1.md` (<80 lines): what you implemented, test-first evidence (test names + expected-RED statement, since you cannot run), files changed, self-review, concerns. Status line: DONE | DONE_WITH_CONCERNS | BLOCKED | NEEDS_CONTEXT.
