# Handoff Brief — pathdict-sev (backend batch, tasks 1.1–1.2)

Change: `pathology-token-dict-driven` (openspec, phase applying, contract frozen).
You implement ONLY the backend batch: the two result-vocabulary dictionary seeds + live-dict validation in the pathology domain. No frontend files, no endpoint/schema changes, no data migration.

## First reads (in order)

1. `openspec/changes/pathology-token-dict-driven/proposal.md` + `design.md` (D1–D3 binding) + `tasks.md` (tasks 1.1–1.2; tick them in YOUR worktree copy when done)
2. `openspec/changes/pathology-token-dict-driven/specs/endo-pathology/spec.md` — the delta you implement to
3. `lumen-sev/lumen-system/src/main/resources/db/migration/V80__tag_color_dict.sql` + `V81__tag_color_dict_labels.sql` — the seed + label discipline you follow (labels seeded WITH the rows; note V81's IS DISTINCT FROM guard idiom)
4. `lumen-sev/lumen-system/src/main/java/org/birdbro/lumen/system/setting/mapper/DictTagColorMapper.java` — the mapper pattern to generalize (do NOT modify it; add a NEW mapper)
5. `lumen-sev/lumen-endo/src/main/java/org/birdbro/lumen/endo/report/service/impl/PathologyServiceImpl.java` — `HP_TOKENS`/`SCREEN_TOKENS` + `validateToken(s)` (lines ~47-50, 171+) are what you rewire
6. Grep `lumen-endo/src/test` for the PathologyService test classes pinning the token sets — your 1.1 red tests

## Task boundary (from tasks.md)

- 1.1 RED FIRST: pinned tests for the two result catalogues (1039 HP结果: NEGATIVE/阴性, POSITIVE/阳性, NOT_TESTED/未测 as details 1039001-1039003; 1040 筛查结果: NEGATIVE/阴性, POSITIVE/阳性, NOT_CHECKED/未查 as details 1040001-1040003; `tag` labels seeded WITH the rows; re-run no-op) + `validateTokens` refusal cases (a NEW dict value accepted per catalogue, unknown refused with a dictionary-naming message, legacy values keep passing).
- 1.2 Add the seed migration (`V<next>__pathology_result_dict.sql`, next free system-ledger version — check `flyway_schema_history` + the migration dir; NEVER reuse/renumber an applied migration) and rewire `validateTokens` through a NEW generic dict-membership mapper (`countLiveDictValue(caId, value)` — @Select JOIN, enable+deleted guards on BOTH tables, the DictTagColorMapper pattern WITHOUT touching that mapper). Catalogue ids 1039/1040 as named constants in the pathology service. Verify: migration applies on the local test DB and re-runs as a row-count no-op; affected `lumen-endo` classes green.

## Hard disciplines

- JDK 11: `export JAVA_HOME=/Library/Java/JavaVirtualMachines/jdk-11.jdk/Contents/Home`; build from `lumen-sev/` (reactor), never `mvn -f <module>`.
- Flyway: migrations only; never modify an applied migration; never manual DDL. Dict rows in `public.` — explicit qualification.
- Deterministic ids: catalogue ids 1039/1040 (live max 1038), detail ids catalogue_id*1000+n (1039001-03, 1040001-03) — pin explicitly per the dict-lookup-by-id-anchor ruling.
- `tag` display labels seed WITH the rows (V81 lesson — never an empty label needing backfill).
- The live local test DB is docker `local-test-infra-postgres` (port 54329, db `lumen`, user `root`): verify apply + no-op via `docker exec local-test-infra-postgres psql -U root -d lumen -c "..."`. The MCP pg tools are readonly — do not write through them.
- Test sources never stay red across a session boundary — migration + test updates land in the same commit batch.
- Never modify existing public methods (additive only; the existing `validateToken(String, String, Set)` may stay and gain dict-backed callers, or an internal overload — your call within the delta); comments only non-obvious facts; English-only files; English commit messages.
- Do NOT touch: anything under `lumen-web/`, the tag-color dict 1038 + `DictTagColorMapper`, `exam_report_pathology` schema, the backfill transaction/PDF archive/operation-log behavior, endpoints/perms.

## Escalate (ask the coordinator via `ask`) if

- the next ledger version collides with an existing migration
- the pathology service tests reveal a validation seam the delta does not describe (report the conflict; spec wins)
- 1039/1040 turn out occupied on the live DB (they were free at PM verification time; re-check)

## worker_done report format

- Branch name + commit SHAs
- Files changed (paths + one-line purpose each)
- Test results: command, exit code, pass/fail counts, log path (quote only key failure lines)
- Migration no-op re-run proof (the two apply outputs)
- tasks.md 1.1–1.2 checkbox states in your worktree copy
- Open escalations (or "none")
