# Handoff Brief — bodymap-web (frontend batch, tasks 2.1–2.3)

Change: `body-map-merge-into-exam-body` (openspec, phase applying, contract frozen).
You implement ONLY the frontend batch in `lumen-web/`. No backend files, no `src/api/` contract changes, no report-side components.

## First reads (in order)

1. `openspec/changes/body-map-merge-into-exam-body/proposal.md` + `design.md` (D1/D2/D4 binding) + `tasks.md` (tasks 2.1–2.3 are your scope; tick them in YOUR worktree copy when done)
2. `openspec/changes/body-map-merge-into-exam-body/specs/web-system-console/spec.md` — the delta you implement to
3. `lumen-web/CLAUDE.md` (no mock layer, real-backend-first, TDD) + `.claude/rules/naming.md`
4. `lumen-web/src/pages/setting/body-map/index.tsx` — the page being retired; its per-body editor (base-map upload/remove, tag table, 540 tag drawer with click-to-pick coordinate) migrates into the 检查部位 page
5. `lumen-web/src/pages/setting/exam-body/index.tsx` + its existing test (grep `src/test` for exam-body)

## Task boundary (from tasks.md)

- 2.1 RED FIRST: add failing scenarios to the exam-body page test — 示意图 action opens the drawer for the row's body (`vi.mock('@/api/setting-bodymap')` at the seam, never a runtime mock layer), base-map upload/remove flows, tag create/edit/delete inside the drawer.
- 2.2 Implement the merged editor in `src/pages/setting/exam-body/index.tsx`: 示意图 row action (gated `setting:bodymap:list`) on every node, 540-wide drawer (mask=false, close top-right, per drawer rulings) carrying base-map upload/replace/移除底图 + tag table; the tag editor opens as a SECOND-LEVEL drawer (existing 540 form family); parallel-fetch `listBodyMaps(modality)` beside `listExamBodies`.
- 2.3 Retire the standalone page: delete `src/pages/setting/body-map/`, the `/setting/body-maps` route in `src/router.tsx`, the `'setting/body-map/index'` mapping in `src/routes/menu-paths.ts`, and `src/test/body-map-page.test.tsx`.

## Hard disciplines

- Additive-first on the 检查部位 page: its existing behaviors (tree editor, keyword filter, body CRUD drawer, refresh affordance) stay byte-stable — compose, do not rewrite.
- AntD 5 tokens, never ad-hoc hex; 空值渲染空白 (no data → blank, no placeholder words); no red as primary color; tag palette stays BLUE/GREEN/AMBER only.
- Unit tests stub API client modules at the seam only (`vi.mock('@/api/...')`); you run `pnpm test` (affected suites) and `pnpm build` yourself — both must pass; report exit codes.
- Keep `src/api/setting-bodymap.ts` untouched (the API client survives; only the page retires).
- Comments only non-obvious facts; English-only files; English commit messages.
- No dev server needed; no UI prototype (existing-page edit — prototype rule does not apply).

## Escalate (ask the coordinator via `ask`) if

- the existing exam-body test structure cannot absorb the drawer scenarios without redesign (propose the shape instead of inventing silently)
- retiring the route/mapping breaks an import you cannot resolve within scope

## worker_done report format

- Branch name + commit SHAs
- Files changed (paths + one-line purpose each)
- Test results: commands, exit codes, pass/fail counts, log paths (quote only key failure lines if any)
- tasks.md 2.1–2.3 checkbox states in your worktree copy
- Open escalations (or "none")
