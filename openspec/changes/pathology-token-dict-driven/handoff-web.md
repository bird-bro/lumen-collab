# Handoff Brief — pathdict-web (frontend batch, tasks 2.1–2.2)

Change: `pathology-token-dict-driven` (openspec, phase applying, contract frozen).
You implement ONLY the frontend batch in `lumen-web/`: the pathology dialog's HP and four-screen option sets read the two result dictionaries instead of internal constants. No backend files.

## First reads (in order)

1. `openspec/changes/pathology-token-dict-driven/proposal.md` + `design.md` (D2/D4 binding) + `tasks.md` (tasks 2.1–2.2; tick them in YOUR worktree copy when done)
2. `openspec/changes/pathology-token-dict-driven/specs/endo-pathology/spec.md` — the delta you implement to (scenario「The pathology dialog options follow the dictionaries」)
3. `lumen-web/src/components/station/report/pathology-dialog.tsx` — the `ThreeState` unions + internal option constants you replace
4. `lumen-web/src/utils/dict-items.ts` — where `HP_RESULT_DICT_ID=1037`/`SCREEN_RESULT_DICT_ID=1036` land (the tagcolor batch's `TAG_COLOR_DICT_ID=1038` is the pattern)
5. `lumen-web/src/hooks/use-dict-items.ts` — the loader; dict rows expose `{code, value, tag}` (`tag` = the Chinese display label, seeded with the rows)
6. The dialog's test file (grep `src/test` for pathology-dialog) — your 2.1 red scenarios extend it

## Task boundary (from tasks.md)

- 2.1 RED FIRST: dialog test scenarios — HP and screen option sets render from dict fixtures (1037: NEGATIVE/阴, POSITIVE/阳, NOT_TESTED/未测; 1036: NEGATIVE/阴, POSITIVE/阳, NOT_CHECKED/未查 — token values + tag labels), a NEW dict value renders and saves, dict-load failure degrades to EMPTY option sets (no invented values, no crash).
- 2.2 Implement: the two dict-id anchors — `HP_RESULT_DICT_ID = 1037`, `SCREEN_RESULT_DICT_ID = 1036` (PM-pinned after the pivot; the V78 catalogues convert to the 1038 grammar: English token values + Chinese tag labels) — in `src/utils/dict-items.ts`; `ThreeState` widens to `string`; the dialog's HP/screen option sets render `useDictItems` rows in dict order with labels from `tag` (fallback to the raw value). Keep the dialog's props/contracts otherwise untouched. Verify: 2.1 green, affected suites green, `pnpm build` passes.

## Hard disciplines

- The nine-field pathology ruling is untouchable: same fields, same stored tokens, same permissions — only the option SOURCE changes.
- Dict-load failure degrades to empty option sets — never invented values, never a crash, never a blocked form.
- Unit tests mock the dict/API seams only; you run `pnpm test` (affected suites) and `pnpm build` yourself — both must pass.
- Comments only non-obvious facts; English-only files; English commit messages.
- Do NOT touch: anything under `lumen-sev/`, the tag-color dict 1038 consumers, `exam-body` page, backfill/PDF/archive code.

## Escalate (ask the coordinator via `ask`) if

- the dialog receives its option sets through props from a parent you cannot reach within scope (propose the wiring instead of inventing silently)
- the dict-items fixture shape cannot express the two-catalogue rows

## worker_done report format

- Branch name + commit SHAs
- Files changed (paths + one-line purpose each)
- Test results: commands, exit codes, pass/fail counts, log paths (quote only key failure lines)
- tasks.md 2.1–2.2 checkbox states in your worktree copy
- Open escalations (or "none")
