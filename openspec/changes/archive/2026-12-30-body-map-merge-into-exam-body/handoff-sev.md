# Handoff Brief — bodymap-sev (backend batch, tasks 1.1–1.3)

Change: `body-map-merge-into-exam-body` (openspec, phase applying, contract frozen).
You implement ONLY the backend batch. No frontend files, no report-side code, no API contract change, no schema (DDL) change — this is a menu-data migration + pinned-test batch.

## First reads (in order)

1. `openspec/changes/body-map-merge-into-exam-body/proposal.md` + `design.md` + `tasks.md` (tasks 1.1–1.3 are your scope; tick them in YOUR worktree copy when done)
2. `openspec/changes/body-map-merge-into-exam-body/specs/exam-setting/spec.md` (the delta you implement to) and `specs/web-system-console/spec.md` (context)
3. `lumen-sev/lumen-system/src/main/resources/db/migration/V77__body_map_menu_seed.sql` — the seed your migration re-homes; copy its discipline verbatim (content-only anchors, NOT EXISTS guards, explicit `system.` qualification, admin auto-grant carry, setval tails)
4. `.claude/rules/naming.md` (menu/perms families live in the RoleService domain)
5. Grep `lumen-system/src/test` for `bodymap` and for the tests that pin the V77 menu layout — those are your 1.1 red tests.

## Task boundary (from tasks.md)

- 1.1 Update pinned seed/menu tests to the NEW layout (4 `setting:bodymap:*` F rows under the 检查部位 menu, no standalone C row); confirm they FAIL before the migration (red).
- 1.2 Add `V<next>__body_map_menu_merge.sql` (next free system-ledger version — check `system.flyway_schema_history` max version AND the migration dir; never reuse or renumber an applied migration):
  - UPDATE the 3 F rows (perms `setting:bodymap:{create,update,delete}`) `up_id` → the C row whose `component = 'setting/exam-body/index'`
  - INSERT one new F row 示意图配置 (perms `setting:bodymap:list`) under the same 检查部位 menu, admin auto-granted — the retiring C row carried the `list` perm anchor; without this row non-admin roles could never be granted the list gate
  - DELETE the C row whose `component = 'setting/body-map/index'` + its `role_menu` rows
  - every statement content-anchored and re-running as a row-count no-op
- 1.3 Run the affected `lumen-system` test classes → green.

Design decision D3 in `design.md` is binding. Read design.md before writing SQL.

## Hard disciplines

- JDK 11: `export JAVA_HOME=/Library/Java/JavaVirtualMachines/jdk-11.jdk/Contents/Home`; build from `lumen-sev/` (reactor), never `mvn -f <module>`.
- Flyway: migrations only; never modify an applied migration; never manual DDL. This migration touches ONLY `system.menu_info` / `system.role_menu` data.
- The live local test DB is docker `local-test-infra-postgres` (port 54329, db `lumen`, user `root`). Verify apply + re-run no-op via `docker exec local-test-infra-postgres psql -U root -d lumen -c "..."`. The MCP pg tools are readonly — do not try them for writes.
- Test sources must never stay red across a session boundary — the migration and the test updates land in the same commit batch.
- Never modify existing public methods (additive only); comments only non-obvious facts; English-only files; English commit messages.
- Do NOT touch: anything under `lumen-web/`, report/endo services, `src/api` contracts, `exam_body_map`/`exam_body_lesion_tag` schemas, existing applied migrations.

## Escalate (ask the coordinator via `ask`) if

- the 检查部位 C row (`component = 'setting/exam-body/index'`) cannot be found in any fresh-DB state your tests construct
- the next ledger version collides with an existing migration
- a pinned test contradicts the delta spec (spec wins; report the conflict)

## worker_done report format

- Branch name + commit SHAs
- Files changed (paths + one-line purpose each)
- Test results: command, exit code, pass/fail counts, log path (quote only key failure lines if any)
- Migration no-op re-run proof (the two apply outputs)
- tasks.md 1.1–1.3 checkbox states in your worktree copy
- Open escalations (or "none")
