# Brief: us-same-name-date-query — Frontend batch (tasks 2.1 + 2.2 + 2.3)

You are implementing tasks 2.1–2.3 of OpenSpec change `us-same-name-date-query` (frontend batch).

## Read first (compact set — nothing else)
- `openspec/changes/us-same-name-date-query/tasks.md` (tasks 2.1, 2.2, 2.3 are your contract)
- `openspec/changes/us-same-name-date-query/specs/web-us-station/spec.md` (behavior + scenarios; the 4 NEW same-name scenarios at the bottom are your acceptance set)
- `openspec/changes/us-same-name-date-query/design.md` (decision D6 binds you)
- Working dir: `lumen-web/` (repo root one level up). Scope: ONLY `lumen-web/`. NEVER touch `lumen-sev/` or `openspec/specs/`.

## Code map (verify by reading)
- `src/api/us-report.ts` — `listReportHistory` + `ReportHistoryItem`
- `src/pages/us/report/HistorySideRail.tsx` — rail buttons (Badge dot on 同名), the page-entry prefetch effect (~line 446: `listReportHistory({ name: patientName })`), shared `listBody` for the 历史/同名 drawers
- `src/test/us-report-page.test.tsx` — existing same-name/history cases (independent selections, compare counts) — these MUST be updated to the new behavior in this batch

## What to build
- **2.1** `listReportHistory` query type gains `bookingStart?`/`bookingEnd?` (yyyy-MM-dd strings); `ReportHistoryItem` gains `bookingTime: string | null`.
- **2.2** In `HistorySideRail.tsx`:
  - Delete the 同名检查 `Badge dot` (plain icon; 历史检查 keeps its dot) and delete the page-entry same-name prefetch (history prefetch + dot stay).
  - The 同名 drawer becomes a MANUAL date-window query: opens on an empty `unqueried` state — hint text prompting date selection, a day-granularity `RangePicker` (dayjs, `YYYY-MM-DD`), a 查询 button DISABLED until both days are picked. No request fires on open.
  - Clicking 查询 fetches `listReportHistory({ name: patientName, bookingStart, bookingEnd })`; loading state on the button while in flight; empty result renders exactly 「该时间段内无同名检查」 (no-data-no-display: plain text, no decorative empty state).
  - Same-name rows' time column shows `bookingTime` labeled 检查时间; history rows keep `signedAt` labeled 诊断时刻 (per-panel time column in the shared renderer).
  - Patient switch resets the same-name panel to `unqueried` (results cleared, picked dates cleared, picks cleared — extend the existing patient-scope reset effect).
  - Everything else untouched: 540-width drawers, whole-row checkboxes, per-panel 对比（n） button counting displayed-row picks, compare modal mechanics, 操作记录.
- **2.3** Regression: full `pnpm build` + `pnpm test` exit 0.

## Rules (project, binding)
- TDD for real: add/adjust the vitest cases FIRST (no same-name dot / open fires no request / manual query carries picked window params / empty-result message / patient-switch reset), run them to confirm RED, implement, confirm GREEN. You RUN pnpm yourself (frontend rule) — record RED/GREEN commands + exit codes.
- Vitest/jsdom gotchas: pickers need Enter-to-commit or overlay interaction patterns (see existing test idioms in the repo); beware cached-state ghosts between cases; use fixed dates far from month end.
- AntD 5 + design tokens (no ad-hoc hex); comments only non-obvious facts, English; no new dependencies; no mock layer — tests stub the API client at the `@/api/us-report` seam (existing pattern).
- The backend contract is spec-frozen; you build against its shape, not a running backend.

## Commit
One commit, English message, subject prefix `fix(us-web):`. No push.

## Report
Write `openspec/sdd/reports/us-same-name-date-query-frontend.md` (<80 lines): what you implemented; RED/GREEN evidence (command + exit code + case counts); files changed; self-review findings; anything pending. Then reply with status DONE|DONE_WITH_CONCERNS|BLOCKED|NEEDS_CONTEXT + one-line summary + report path.
