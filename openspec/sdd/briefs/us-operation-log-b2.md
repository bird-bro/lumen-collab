# Brief — us-operation-log · Batch 2 (web, tasks 2.1–2.3)

Change: `openspec/changes/us-operation-log` · Spec: `openspec/changes/us-operation-log/specs/us-operation-log/spec.md` (requirement "Diagnosis-page timeline drawer" — its two scenarios are your acceptance bar). Design decisions 3–5 in `design.md` are binding. Scope: ONLY `lumen-web/` (cross-domain ban — never touch `lumen-sev`).

## Current surface (all inside lumen-web)

- `src/pages/us/report/HistorySideRail.tsx` — the far-right icon rail. The 操作记录 entry already opens a right-side Drawer (320 wide, `closable={{placement:'end'}}` + `maskClosable={false}`) whose body is the placeholder `<Empty … description="操作时间线（后续提案接入）"/>`. Replace that body with the live timeline; keep the drawer shell exactly as is.
- `src/api/us-report.ts` — `listReportOperations(orderId): Promise<OrderOperationItem[]>` is ALREADY typed (`{id, action, detail: string|null, operatorName: string|null, operateTime: string}`); do not modify the API client.
- `src/pages/us/report/index.tsx` — renders `<HistorySideRail patientUid=… patientName=…/>`; add the `orderId` prop (the page's numeric orderId variable is already in scope there).

## Task 2.1 (RED) — vitest

Extend `src/test/us-report-page.test.tsx` (the file already mocks `@/api/us-report` — follow that idiom):
1. Clicking 操作记录 opens the drawer and calls `listReportOperations` with the page's orderId; with a mocked payload of ≥2 rows (one WITH detail, one without, payload ordered newest-first) the drawer renders rows newest-first, each = 动作中文名 + 操作者 + 时刻, the detail-bearing row shows its note as a secondary line, the detail-less row shows none.
2. Empty payload → the drawer shows 「暂无操作记录」 and nothing else (no fabricated rows).
3. An unknown action token (e.g. `FUTURE_THING`) renders the raw token (fallback, design decision 3).
Run the file: `cd lumen-web && pnpm vitest run src/test/us-report-page.test.tsx` — confirm the new tests FAIL before implementing.

## Task 2.2 (GREEN)

- `HistorySideRail` takes `orderId?: number`; on drawer open fetch per open (alive-flag guard, NO cache — design decision 4), render the timeline.
- `OPERATION_ACTION_LABELS` constant (frontend module): REGISTER 登记, AMEND 信息修改, CANCEL 取消登记, ENTER 进入诊断, REOPEN 修改报告, SAVE_DRAFT 保存草稿, SUBMIT 签发, ABANDON 放弃报告, PASTE 贴图, UNPIN 取消贴图, REORDER 贴图排序, CAPTURE 采集影像, DELETE_CAPTURE 删除采集, PRINT 打印; unknown token falls back to the raw token.
- Row = action label + operator display name (unresolved null → BLANK slot, never a dash/placeholder word — no-data-no-display iron law) + operateTime via dayjs `YYYY-MM-DD HH:mm` (zh-cn locale already registered in main.tsx); detail note = secondary gray line under the row.
- Keep implementations small and direct; follow the file's existing inline-style + design-token idioms; no new component file, no store; comments ≤3 lines non-obvious only.
- `index.tsx` passes `orderIdNum`.

## Task 2.3 — verify

`cd lumen-web && pnpm vitest run src/test/us-report-page.test.tsx` all green (existing 36 + new) AND `pnpm build` type-checks. Redirect output to a log file; report exit code + counts + log path, quote only key failure lines.

## Commit

Commit ONLY your files, pathspec-isolated (parallel session shares this worktree):
```
git add <your files> && git commit <your files> -m "feat(us-web): the operation log drawer renders the live timeline"
```
English message. Do not `git add -A`; do not touch `.agents/` or other sessions' staged files.

## Report

Write `openspec/sdd/reports/us-operation-log-b2.md` (<80 lines): what you implemented, RED + GREEN evidence (command + exit code + counts), files changed (commit SHA), self-review, concerns. Status line: DONE | DONE_WITH_CONCERNS | BLOCKED | NEEDS_CONTEXT.
