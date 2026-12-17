# Execution Contract

> Auto-generated compact bridge from planning artifacts.
> Do not duplicate full proposal/spec/design/tasks content here; cite source paths and line refs.
> Review AI-marked sections before applying. guard.sh checks contract existence + freshness.

## Source Map

- Proposal: `proposal.md`
- Specs: `specs/*/spec.md`
- Design: `design.md`
- Tasks: `tasks.md`

## Intent Lock

- **Change name**: us-same-name-date-query
- **Problem to solve**:
The same-name drawer auto-queries ALL same-name reports on page entry (pure name match) and the rail button shows a red dot fed by that prefetch. Same-name patients are plentiful, so the dot carries no signal, and the unconditional full-list fetch is wasted load. The doctor needs a bounded, on-demand read: pick a date window, then query.

<!-- AI: summarize the above into 1-2 sentences -->
- **In scope**:
- Backend `lumen-us`: history read gains optional `bookingStart`/`bookingEnd` window params (mode-agnostic, inclusive day bounds on `booking_time`) + additive `bookingTime` row field.
- Frontend `lumen-web`: same-name rail button loses its red dot; same-name name-prefetch deleted; drawer becomes a pick-and-go date-window query (unqueried empty state, house preset family, `bookingTime` rows, patient-switch reset).
- Frontend rollout (user ruling 2026-12-17): shared `date-presets.ts` preset family re-points registration/worklist/logs/report; logs gains date pick-and-go (registration/worklist already fired on filter change — no code change there).

- **Out of scope**:
- Pagination on the same-name list; date control on the 历史 drawer; changes to same-name panel scope (pure-name query incl. own patient's other reports) or compare/selection mechanics; pre-existing spec tension on own-report exclusion.

## Approved Behavior

<!-- AI: review and confirm these verification scenarios -->
- `specs/exam-report/spec.md`
5:### Requirement: Cross-Order History Read
22:#### Scenario: History lists this patient's completed reports
28:#### Scenario: Same-name query returns other patients sharing the name
34:#### Scenario: Booking window bounds the result inclusively
41:#### Scenario: Absent booking params keep current behavior
47:#### Scenario: Rows carry the booking time
- `specs/web-us-station/spec.md`
5:### Requirement: History Compare Side Rail
40:#### Scenario: Checking history rows enables the compare drawer
47:#### Scenario: Hiding and restoring report panels
54:#### Scenario: Measure sections render per panel
62:#### Scenario: 贴图 thumbnails preview per panel
68:#### Scenario: 插入 appends the picked report's prose pair
75:#### Scenario: 替换 overwrites behind confirm
83:#### Scenario: Write-back hides without an editable surface
89:#### Scenario: Same-name opens without querying
96:#### Scenario: Manual query sends the picked window
103:#### Scenario: Same-name empty result
108:#### Scenario: Patient switch resets the same-name panel


## Design Constraints

- **Architecture/Decisions**:
- **D1 — Extend the existing endpoint, not a new one.** The read model is identical; a dedicated endpoint or client-side filtering duplicates it (client-side filtering also re-creates the unbounded fetch this change removes). Alternative rejected: new `/reports/same-name` endpoint.
- **D2 — Params `bookingStart`/`bookingEnd`, `yyyy-MM-dd` day granularity, inclusive.** The server expands to `[start 00:00:00, end 23:59:59]` against `booking_time`. Day granularity matches how a doctor remembers "when the exam happened" and keeps the picker simple. Invalid formats fail param binding into the framework's standard error shape — no dedicated error code.
- **D3 — Window applies mode-agnostically.** The mapper adds one `booking_time BETWEEN` predicate regardless of mode; the 历史 drawer simply never sends the params. Less special-casing than a same-name-only filter, and the contract stays "when present, restrict".
- **D4 — Rows gain `bookingTime`; the same-name panel displays 检查时间, the history panel keeps 诊断时刻.** The displayed time must match the filter anchor or the picked window won't line up with what rows show (user approved this pairing). `bookingTime` is additive; history rows are untouched.
- **D5 — Backend layering under the never-modify rule.** Controller: the existing handler gains the two optional `@RequestParam` values in place (Spring cannot overload one mapping; adding optional params is wire-compatible). Service interface: NEW overload `listHistory(patUid, name, bookingStart, bookingEnd)`; the existing 2-arg method delegates with nulls and is never edited. Mapper: same — the window predicate rides the existing query additively (no mapper-method "overload by name" hazard — the new parameters join the existing statement's signature).
- **D6 — Frontend state machine: `unqueried → queried`.** Opening the drawer renders the empty state (hint + picker + disabled 查询); only a click fires `listReportHistory({ name, bookingStart, bookingEnd })`. The same-name prefetch effect and the same-name `Badge dot` are deleted; the history prefetch/dot stay. Patient switch (existing patient-scope effect) additionally clears same-name results + picked dates back to `unqueried`. The shared row renderer grows a per-panel time column: sameName → `bookingTime` labeled 检查时间, history → `signedAt` labeled 诊断时刻. Selection/compare mechanics per panel are untouched (independent picks ruling stands).
- **D7 — Param naming precedent.** camelCase query params (`patUid` precedent), `booking{Start,End}` after the column they filter. First date-window query in the repo — later date filters copy this shape.
- **Technical constraints**:
- Wire-compatible only: additive optional params + additive response field (proposal Impact).
- Never-modify rule: service interface gains an overload; mapper statement gains params in its signature (no same-name mapper "overload").
- Backend-first: frontend builds against the real backend, no mock layer; frontend tasks gate on the backend contract compiling (tests from IDEA only — mvnw never run by the agent, tests never block progress).
- First date-window query in the repo — `bookingStart`/`bookingEnd` camelCase `yyyy-MM-dd` becomes the naming precedent (design D7).

## Task Batches

<!-- AI: review task batching; adjust goals/inputs/outputs per batch -->
5:- [ ] 1.1 `GET /us/reports/history` gains optional `bookingStart`/`bookingEnd` (`yyyy-MM-dd`): controller handler optional params, service NEW overload `listHistory(patUid, name, bookingStart, bookingEnd)` (2-arg delegates with nulls, never edited), mapper window predicate `booking_time BETWEEN [start 00:00:00, end 23:59:59]` applied mode-agnostically. Tests in `UsReportHistoryApiTests`: window bounds inclusive (first/last day hit, day-before/day-after excluded), absent-params regression. Verify: suite green from IDEA (mvnw never run by agent; tests never block progress).
6:- [ ] 1.2 `ReportHistoryItem` (backend DTO) gains `bookingTime`; the history query selects the order's `booking_time`. Test asserts returned rows carry bookingTime in both modes. Verify: same suite green from IDEA.
10:- [ ] 2.1 `src/api/us-report.ts`: `listReportHistory` query type gains `bookingStart?`/`bookingEnd?`; `ReportHistoryItem` gains `bookingTime: string | null`. Verify: `pnpm build` (tsc) exits 0.
11:- [ ] 2.2 `HistorySideRail.tsx`: delete the same-name `Badge dot` + the page-entry name prefetch (history prefetch/dot stay); same-name drawer renders the unqueried empty state (hint + day-granularity RangePicker + 查询 disabled until both days picked); 查询 fetches `listReportHistory({ name, bookingStart, bookingEnd })`; empty result shows 「该时间段内无同名检查」; patient switch resets results/dates/picks to unqueried; same-name rows' time column shows `bookingTime` labeled 检查时间, history rows keep `signedAt` labeled 诊断时刻. Tests in `us-report-page.test.tsx`: no same-name dot / open fires no request / manual query carries the picked window params / empty-result message / patient-switch reset. Verify: vitest green.
12:- [ ] 2.3 Regression: `pnpm build` + full `pnpm test` exit 0.
16:- [ ] 3.1 Real-backend pass (pnpm dev proxy, no mock layer): open 同名检查 → empty state, no auto request; query a window → rows fall inside it and show 检查时间; 历史 drawer unchanged. Verify: user confirms in browser.

## Test Obligations

<!-- AI: identify behaviors requiring failing-test-first from scenarios above -->
- **Behaviors requiring failing-test-first**:
- Booking window bounds inclusive (exam-report scenarios "Booking window bounds the result inclusively" / "Absent booking params keep current behavior" — `UsReportHistoryApiTests`)
- Rows carry bookingTime (exam-report "Rows carry the booking time" — same suite)
- Same-name drawer: open fires no request / manual query carries the picked window params / empty-result message / patient-switch reset / no same-name dot (web-us-station scenarios — `us-report-page.test.tsx`)
- **Required edge cases**: same-day window (00:00:00 / 23:59:59 bounds); only one day picked → 查询 stays disabled; invalid date param → framework binding error shape (no dedicated code, D2)
- **Regression-sensitive areas**: 历史 drawer untouched (dot, prefetch, 诊断时刻 rows); compare selection mechanics (independent picks ruling); history endpoint behavior without params

## Execution Mode

- **Mode**: `SDD`
- **Selection rationale**: 6 tasks across two modules (lumen-us backend + lumen-web frontend) with a cross-module dependency (frontend builds on the backend contract) — outside Inline (≤3 tasks) and Batch Inline (same module).

## Verification Dimensions

| Dimension | Status | Findings |
|:--|:--|:--|
| Completeness | Pending | - |
| Correctness | Pending | - |
| Coherence | Pending | - |

**Overall**: Pending

## Review Gates

- **Mandatory review points**: 
- **Blocking categories**: 

## Escalation Rules

- **When to rewind to proposing**: new scope appears; key design assumption wrong; interfaces change materially
- **When NOT to continue**: contract intent lock no longer matches proposal scope
