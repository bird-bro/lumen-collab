# Brief — us-order-query-extend-2 Batch 2 (frontend, tasks 2.1–2.3)

## Context

The backend batch (1.x) landed the widened contract: `roomId`/`patientSource` now bind as
comma-IN lists; six new params exist (`createTimeStart/End`, `reportDoc`,
`reportTimeStart/End`, `hisApplyTimeStart/End`, `hisApplyDoctor`, `hisApplyDept`).
The page query band already carries 8 wired fields in one flex-wrap row (the 2026-11-30
chrome: 18px labels/chips, no placeholder hints, no 更多条件 toggle — landed this session,
uncommitted). Your job: widen to the full 14-field fixed order + multi-selects + the client
type/serializer.

## Task

### Client (`lumen-web/src/api/us-orders.ts`)
- `UsOrderPageQuery`: `roomId?: number[] | null`, `patientSource?: string[] | null`, plus
  `createTimeStart/createTimeEnd`, `reportDoc`, `reportTimeStart/reportTimeEnd`,
  `hisApplyTimeStart/hisApplyTimeEnd`, `hisApplyDoctor`, `hisApplyDept` (strings; nulls ok).
  Update the interface doc-comment (the multi-select semantics + the hisApply* naming note).
- `serializeOrderQuery`: arrays join comma-style exactly like `status`
  (`if (query.roomId?.length) params.roomId = query.roomId.join(',')`, same for
  patientSource); the `texts` array gains the eight new keys (trim + drop blanks).

### Page (`lumen-web/src/pages/us/registration/index.tsx`)
- `WorkbenchFilters`: `roomId: number[]`, `patientSource: string[]` (arrays now), plus the
  eight new keys (ranges as '' strings, texts as '').
- The band's field order (fixed, user ruling): 检查时间 · 检查室 · 检查号 · 影像号 ·
  就诊卡号 · 患者姓名 · 来源 · 检查项目 · 登记时间 · 报告医生 · 报告时间 · 申请时间 ·
  申请医生 · 申请科室 — then 查询/重置, 我的查询 keeps marginLeft auto.
- 检查室/来源: `Select mode="multiple"` (keep size small, allowClear, width 180, aria-labels
  检查室条件/来源条件, placeholder 全部). onChange commits the ARRAY (empty array = no filter —
  serialize drops it).
- 登记时间/报告时间/申请时间: `DatePicker.RangePicker` size small, width 280, allowClear —
  NO default (only 检查时间 defaults to today); aria-labels 登记时间条件/报告时间条件/申请时间条件;
  onChange completes full-day bounds `YYYY-MM-DD 00:00:00` / `23:59:59` into the params
  (reuse the `onApplyRangeChange` completion idiom — generalize it for the three pairs or
  write a small shared helper; the 检查时间 behavior must stay byte-identical).
- 报告医生/申请医生/申请科室: `Input` size small width 180, NO placeholder, aria-labels
  报告医生条件/申请医生条件/申请科室条件.
- 重置: clears EVERYTHING incl. arrays to [] and the new keys to '' (extend the existing
  reset object).
- Meter parity: wherever the page composes `statusCounts({...})` (line ~545) and the list
  query (refreshAll line ~643) — BOTH ride the same filters state, so parity is structural;
  verify no key is dropped at either call site.
- Saved searches: `applySavedSearch` must NORMALIZE legacy scalars — a saved query with
  `roomId: 2` applies as `[2]`, `patientSource: '门诊'` as `['门诊']` (old saved searches
  predate the arrays). New saves persist arrays natively.

### Tests (`lumen-web/src/test/us-registration-page.test.tsx`)
TDD red first — extend the wide-query describes:
1. Fixed-order assertion extended to all 14 labels (document-order via compareDocumentPosition
   inside the query band — the existing test pins 8; grow it).
2. 检查室 multi-select: pick two rooms → the page query carries `roomId` as the array
   (the mock asserts the CLIENT query object — arrays, not the joined wire string; the
   serializer's join gets its own unit assertion via the serialized params if the client
   test seam exposes it — see how existing tests assert; do NOT over-build).
3. 来源 multi-select: pick two sources → `patientSource` array in the query; meter parity
   (the statusCounts call carries the same keys).
4. A new range pair (登记时间) commits full-day bounds into `createTimeStart/End`.
5. 报告医生/申请医生/申请科室 inputs ride into the query as text params.
6. 重置 clears arrays + new keys (extend the existing reset test).
7. Saved-search legacy normalization: a saved query with scalar `roomId: 2` applies as
   `[2]` (the applied page query carries the array).
Reuse the house recipes: `pickOption` for Select options, the `commitRange` mouseDown/focus/
type/Enter pattern for pickers, `userEvent` for multiple-select comboboxes
(jsdom picker memory: open→change→Enter commits; AutoComplete differs).

## Rules

- TDD strict: failing tests first, confirm RED, then implement, confirm GREEN.
- tsc --noEmit 0 errors + `pnpm exec vitest run src/test/us-registration-page.test.tsx`
  green (redirect to /tmp logs; report exit codes + counts only).
- Do NOT commit unrelated dirty files (WorkstationChip.tsx, lumen-core/* are another
  session's) — path-scope adds to `lumen-web/src/api/us-orders.ts`,
  `lumen-web/src/pages/us/registration/index.tsx`, `lumen-web/src/test/us-registration-page.test.tsx`
  only. English message, prefix `feat(us-web):`.
- The 18px chrome scale / no-placeholder rulings are ALREADY landed in the page — do not
  regress them; no new hex literals (token discipline).
- NEVER invent backend params beyond the eight listed; the report pair rides the params
  as plain filters (backend returns 0 rows truthfully — no frontend special-casing).

## Edge cases the tests must pin

- empty array = no filter key on the wire (serializer drops it; the query object may carry [])
- legacy scalar normalization in applySavedSearch
- the three new pickers default EMPTY (no date) while 检查时间 keeps its default-today
- 检查时间 byte-identical behavior (default today, presets, full-day completion)
