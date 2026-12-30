# Handoff Brief — tagcolor-web (frontend batch, tasks 2.1–2.2)

Change: `tag-color-dict-driven` (openspec, phase applying, contract frozen).
You implement ONLY the frontend batch in `lumen-web/`: the tag-color swatch strip reads the dictionary instead of the hard-coded three-swatch constant. No backend files, no endpoint changes.

## First reads (in order)

1. `openspec/changes/tag-color-dict-driven/proposal.md` + `design.md` (D1/D4 binding) + `tasks.md` (tasks 2.1–2.2; tick them in YOUR worktree copy when done)
2. `openspec/changes/tag-color-dict-driven/specs/web-system-console/spec.md` — the delta you implement to (the Lesion Tag Editor requirement, dict palette + EIS swatches + no red)
3. `lumen-web/src/pages/setting/exam-body/index.tsx` — the body-map modal's palette strip (the `PALETTE.map(...)` swatch block) you make dict-driven; the offset-ring swatch grammar stays
4. `lumen-web/src/components/station/report/lesion-tag-picker.tsx` — `COLOR_TOKENS` + `tagColor(token, color)` helper you extend (neutral fallback for unknown values)
5. `lumen-web/src/utils/dict-items.ts` — where `TAG_COLOR_DICT_ID` lands next to `MODALITY_DICT_ID`; `useDictItems` is the loader
6. `lumen-web/src/test/exam-body-page.test.tsx` — the current swatch scenarios you extend (RED FIRST for 2.1)

## Task boundary (from tasks.md)

- 2.1 RED FIRST: exam-body page test scenarios — swatch strip renders the dict palette (dict-items fixture: BLUE/GREEN/AMBER/CYAN/PURPLE/GOLD), a NEW dict value's swatch selects and saves (e.g. 青/CYAN), no red swatch, dict-failure degrades to a neutral swatch face.
- 2.2 Implement: `TAG_COLOR_DICT_ID` in `src/utils/dict-items.ts` (deterministic catalogue id — the sev seed pins it; coordinate the exact id via the change's exam-setting delta: catalogue code `tagColor`); `LesionTagColor` widens `'BLUE'|'GREEN'|'AMBER'` → `string` in `src/api/setting-bodymap.ts`; `COLOR_TOKENS` gains cyan/purple/gold (+ neutral fallback ink for unmapped values) in `lesion-tag-picker.tsx`; the modal palette strip renders `useDictItems(TAG_COLOR_DICT_ID)` rows in dict order, keeping the EIS offset-ring swatch (aria-label stays the dict LABEL so tests click 青/蓝 by name). Verify: 2.1 green, affected suites green, `pnpm build` passes.

## Hard disciplines

- Additive-first on the body-map modal; the EIS swatch grammar (20px round swatch, offset ring in the swatch's own hue, aria-pressed) is pinned by the delta — do not restyle it into a filled button.
- Unknown/unmapped dict values render the neutral fallback ink — never invent colors; dict-load failure degrades to the neutral face and never blocks the form.
- Report-side consumers (`tagColor` helper, sketch dots in `sketch-panel.tsx`) must keep working for the widened value domain — extend, do not narrow.
- Unit tests mock API/dict seams only (`vi.mock('@/api/...')`, dict-items mock); you run `pnpm test` (affected suites) and `pnpm build` yourself — both must pass.
- Comments only non-obvious facts; English-only files; English commit messages.
- Do NOT touch: anything under `lumen-sev/`, router/menu-paths, report components other than `lesion-tag-picker.tsx` token map.

## Escalate (ask the coordinator via `ask`) if

- the sev seed's catalogue id is not yet visible in the change artifacts (you need the exact `TAG_COLOR_DICT_ID` number — check the sev brief/migration in the change dir first; if absent, ask)
- the dict-items fixture shape cannot express the palette rows (schema surprise)

## worker_done report format

- Branch name + commit SHAs
- Files changed (paths + one-line purpose each)
- Test results: commands, exit codes, pass/fail counts, log paths (quote only key failure lines)
- tasks.md 2.1–2.2 checkbox states in your worktree copy
- Open escalations (or "none")
