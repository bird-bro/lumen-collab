# Brief — us-registration-wide-web Batch 1: 查询区两层重排 (tasks 1.1–1.3)

Change: `openspec/changes/us-registration-wide-web` (SDD, frontend only). Work from repo root;
all edits under `lumen-web/`. Do NOT commit (the coordinator commits after review).

## Task (tasks.md §1)
- 1.1 Red: `lumen-web/src/test/us-registration-page.test.tsx` — the wide state renders the 常驻 row
  (检查时间 RangePicker defaulting to today / 患者姓名 / 检查号 + 查询/重置) with 我的查询 + 更多条件
  pinned right; expanding 更多条件 reveals 影像号/患者类型/检查室/检查项目/就诊卡号; the range picker
  completes full-day bounds into the query params.
- 1.2 Green: rebuild the `mode === 'wide'` filter branch in
  `lumen-web/src/pages/us/registration/index.tsx` as ONE white band with two rows; add the
  `presets` RangePicker; wire `roomId` into the page/count query types (`lumen-web/src/api/us-orders.ts`).
- 1.3 重置 restores the default-today range (the compact datenav shared date state untouched).

## Design (design.md D1/D2, binding)
- **D1**: one `DatePicker.RangePicker` (date granularity, `allowClear` off), `presets` =
  今天/昨天/近7天/近30天, default today; on change write `00:00:00`/`23:59:59` bounds into the
  EXISTING `filters.applyTimeStart`/`applyTimeEnd` (params keep their names — the backend
  anchors `COALESCE(booking_time, create_time)`, landed by us-order-query-extend; the frontend
  never sends the predicate).
- **D2**: Band A (chips + autorefresh, tinted, LANDED) stays untouched. Band B = ONE white band
  (padding '9px 10px', border-bottom, background token.colorBgContainer) with the 常驻 row =
  [检查时间 RangePicker][患者姓名 Input 140][检查号 Input mono 140][查询 primary][重置] then
  `marginLeft: auto` cluster [我的查询 trigger][更多条件 toggle]; the 更多条件 row (rendered only
  when open) = [影像号 140 mono][患者类型 Select 140][检查室 Select 150][检查项目 Input 140][就诊卡号
  140 mono]. Labels = 12.5px text spans left of each control. Filter-row small density is the
  deliberate house ruling (form-control-height-parity) — keep ALL controls the SAME height
  (uniform, no mixing like the landed Select size="small" beside default Inputs).
- The landed query keys/semantics do NOT change: 患者姓名→patientName, 检查号→accessionNo,
  影像号→patientId, 患者类型→patientSource, 检查项目→examItemName, 就诊卡号→cardNo — only the
  markup/layering is rebuilt. The landed 更多条件 toggle state (`extrasOpen`) and the wrapped
  condition fields keep working; the buttons (查询/重置) move OUT of the drift-prone wrap row
  into their fixed slots.

## Prototype authority (visual only — do not copy its CSS)
`docs/prototypes/us-registration-wide-list.html` §壹 Band B + §贰③ (the RangePicker panel mock,
presets list). jsdom interaction proofs live in that file's script.

## House rulings you must respect
- 紧凑态 (mode === 'compact') branches are FROZEN — zero edits outside the wide branches + the
  api type + tests.
- 我的查询 batch-4 reshapes the entry; for THIS batch keep the landed trigger/button where it is
  but place it in the right-edge cluster (it may stay a plain button labeled 我的查询 until
  batch 4 swaps it to the popover).
- Icon discipline lands in batch 5; for THIS batch use `SearchOutlined` on 查询 and
  `UndoOutlined` on 重置 (the new controls must land icon-correct), but do NOT sweep the other
  literals (⚙/★/▾) — batch 5 owns them.
- antd icons only; design tokens, no ad-hoc hex.
- Tests stub the API at the seam (`vi.mock('@/api/us-orders')` etc. — follow the existing test
  file's mocks); NEVER route page data through a mock at runtime.
- jsdom/antd rulings: RangePicker interacts via open → fill the two inputs → Enter commit
  (see the jsdom-picker memory pattern in the existing tests); the 更多条件 toggle asserts
  field presence/absence (behavior, not overlay animation).
- The 宽表/紧凑 toggle and everything above the query band is landed code — reuse `filters`,
  `setFilters`, `refreshAll`, `stationRooms` (检查室 select options come from the landed
  `stationRooms` directory state — same source as the bench form's room select).

## Tests to write first (RED), then make green
1. wide state: 常驻 row renders the three keys + 查询/重置; 更多条件 collapsed hides the five
   extra fields; expanded shows them; collapsing does not move the buttons.
2. the RangePicker value defaults to TODAY; picking/entering a day pair fires the page query with
   `applyTimeStart: '<day> 00:00:00'` / `applyTimeEnd: '<day> 23:59:59'` (assert the mocked
   pageOrders arg); the preset click (今天/昨天) sets the range accordingly.
3. setting 检查室 rides `roomId` (number) into the pageOrders arg.
4. 重置 clears the five extra keys and restores the default-today range (pageOrders refires).

## Verify
- `cd lumen-web && pnpm test -- us-registration-page` (or the file-target form the suite uses)
  → redirect to a log; report exit + counts only. RED evidence BEFORE the impl edit, GREEN after.
- Do not run the full suite (batch 6 does).

## Report
Write `openspec/sdd/reports/us-reg-wide-b1-report.md` (<80 lines): what you implemented, RED/GREEN
commands + exits + counts, files changed with `file:line` anchors, self-review findings, concerns.
Reply status line: DONE | DONE_WITH_CONCERNS | BLOCKED | NEEDS_CONTEXT.
