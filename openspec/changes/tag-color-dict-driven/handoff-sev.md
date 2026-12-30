# Handoff Brief — tagcolor-sev (backend batch, tasks 1.1–1.2)

Change: `tag-color-dict-driven` (openspec, phase applying, contract frozen).
You implement ONLY the backend batch: the 标记颜色 dictionary seed + live-dict palette validation. No frontend files, no endpoint/schema changes, no data migration.

## First reads (in order)

1. `openspec/changes/tag-color-dict-driven/proposal.md` + `design.md` (D1–D3 binding) + `tasks.md` (tasks 1.1–1.2; tick them in YOUR worktree copy when done)
2. `openspec/changes/tag-color-dict-driven/specs/exam-setting/spec.md` — the delta you implement to (note the deprecated three-color scenario kept for history)
3. `lumen-sev/lumen-system/src/main/resources/db/migration/V6__dict_seed_real.sql` — the dict seed discipline your migration follows (deterministic ids, ON CONFLICT guards, `public.` qualification, setval tails)
4. `lumen-sev/lumen-system/src/main/java/org/birdbro/lumen/system/setting/service/impl/BodyMapConfigServiceImpl.java` — `requirePalette` (line ~236) is what you rewire
5. Grep `lumen-system/src/test` for the BodyMapConfig + dict seed test classes pinning the current palette/catalogue state — those are your 1.1 red tests

## Task boundary (from tasks.md)

- 1.1 RED FIRST: pinned seed/schema tests for the new `tagColor` catalogue (deterministic ids, six detail rows BLUE/蓝 GREEN/绿 AMBER/琥珀 CYAN/青 PURPLE/紫 GOLD/金, NO red row, re-run no-op) + `requirePalette` refusal cases (a new dict value accepted; unknown refused with 「颜色必须来自标记颜色字典」-style message naming the dictionary; legacy three keep passing).
- 1.2 Add the seed migration (`V<next>__tag_color_dict.sql`, next free system-ledger version — check `flyway_schema_history` + the migration dir; NEVER reuse/renumber an applied migration) + switch `requirePalette` to live dict membership (join `public.dict_detail` to the `tagColor` catalogue, deleted=0). Verify: migration applies on the local test DB and re-runs as a row-count no-op; affected classes green.

## Hard disciplines

- JDK 11: `export JAVA_HOME=/Library/Java/JavaVirtualMachines/jdk-11.jdk/Contents/Home`; build from `lumen-sev/` (reactor), never `mvn -f <module>`.
- Flyway: migrations only; never modify an applied migration; never manual DDL.
- Dict tables live in `public.` (V6 precedent) — explicit `public.` qualification in every statement.
- Deterministic ids (dict-lookup-by-id-anchor ruling): catalogue id continues the existing catalogue id range; detail ids per the V6 offset convention — pin them explicitly.
- The live local test DB is docker `local-test-infra-postgres` (port 54329, db `lumen`, user `root`): verify apply + no-op via `docker exec local-test-infra-postgres psql -U root -d lumen -c "..."`. The MCP pg tools are readonly — do not write through them.
- Test sources never stay red across a session boundary — migration + test updates land in the same commit batch.
- Never modify existing public methods (additive only); comments only non-obvious facts; English-only files; English commit messages.
- Do NOT touch: anything under `lumen-web/`, other services' code, `exam_body_lesion_tag` schema, perms, endpoints.

## Escalate (ask the coordinator via `ask`) if

- the next ledger version collides with an existing migration
- `dict_detail` columns cannot carry the palette rows the way V6 rows do (schema surprise)
- a pinned test contradicts the delta spec (spec wins; report the conflict)

## worker_done report format

- Branch name + commit SHAs
- Files changed (paths + one-line purpose each)
- Test results: command, exit code, pass/fail counts, log path (quote only key failure lines)
- Migration no-op re-run proof (the two apply outputs)
- tasks.md 1.1–1.2 checkbox states in your worktree copy
- Open escalations (or "none")
