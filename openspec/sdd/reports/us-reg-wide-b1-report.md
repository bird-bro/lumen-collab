# Report — us-registration-wide-web Batch 1: 查询区两层重排 (tasks 1.1–1.3)

## What was implemented
- **1.1/1.2 (wide qzone rebuild, D2)**: the `mode === 'wide'` filter branch is now ONE white
  band (padding `9px 10px`, border-bottom, `token.colorBgContainer`) with two rows —
  常驻 row = 检查时间 RangePicker (224) / 患者姓名 (140) / 检查号 (mono 140) / 查询 (primary,
  `SearchOutlined`) / 重置 (`UndoOutlined`), then a `marginLeft: auto` meta cluster
  (我的查询 / 更多条件; the landed 保存条件 stays beside them — see Notes); the 更多条件 row
  renders only when open = 影像号 (mono 140) / 患者类型 Select (140) / 检查室 Select (150) /
  检查项目 (140) / 就诊卡号 (mono 140). Labels are 12.5px token-colored spans; ALL controls
  uniform `size="small"` (form-control-height-parity filter-row density). Band A untouched.
- **D1 RangePicker**: date granularity, `allowClear={false}`, presets 今天/昨天/近 7 天/近 30 天
  (prototype §贰③ spaced labels), default today; onChange writes `00:00:00`/`23:59:59` into the
  EXISTING `filters.applyTimeStart/applyTimeEnd` (param names unchanged; backend anchor
  `COALESCE(booking_time, create_time)` never crosses the wire).
- **1.3 重置**: clears the five extra keys + `roomId` and restores the default-today range via
  the landed empty-fields fallback (the compact datenav `shiftDate`/`activeDate` untouched).
- **roomId wiring**: `UsOrderPageQuery.roomId?: number | null` + serializer number param;
  the page's `load` passes `filters.roomId ?? undefined` (pageOrders only — the landed status
  meter keeps its date+keyword-only semantics).

## TDD evidence
- RED: `cd lumen-web && pnpm test -- --run us-registration-page` → exit 1, **4 failed | 539
  passed (543)** — the 4 failures are exactly the new batch-1 tests, each on the not-yet-existing
  `检查时间条件`/`检查室条件` controls (log /tmp/us-web-b1-red.log).
- GREEN: same command → exit 0, **36 files / 543 tests passed** (/tmp/us-web-b1-green-final2.log).
- `pnpm exec tsc --noEmit`: first run exit 2 (presets `Dayjs[]` vs the required `[Dayjs, Dayjs]`
  tuple) → typed the preset array → exit 0.

## Files changed
- `lumen-web/src/api/us-orders.ts:167` (roomId type) + `:301` (serializer param) — additive only.
- `lumen-web/src/pages/us/registration/index.tsx:160` (WorkbenchFilters.roomId) · `:308-337`
  (D1 helpers: `applyRangeValue` derivation, `rangePresets`, `onApplyRangeChange`) · `:354`
  (load roomId) · `:1097-1098` (qLabelStyle/qFieldStyle) · `:1352-1450` (qzone rebuild; reset
  gains `roomId: null` at `:1391`). Compact branches: zero edits (diff verified).
- `lumen-web/src/test/us-registration-page.test.tsx:1315-1476` (new describe + 4 tests) ·
  `:1245-1256` (adapted landed apply-time test — its 创建时间起/止 text inputs are gone; it now
  asserts the default-today ride + picker display).

## Self-review findings
- All four brief test cases present and green; tests assert real behavior via the mocked
  `pageOrders` arg; the collapsed/expanded extras flip asserts the SAME button DOM nodes
  persist (the "buttons don't move" guarantee).
- jsdom findings baked into comments: the antd RangePicker needs `fireEvent.focus` (not just
  mouseDown) to activate the typed-Enter commit; presets render as panel `<li>` and click-commit;
  antd Select puts aria-label on root AND inner input, so the two Selects are queried by role.
- Tokens only (no hex); ★/▾ literals left for batch 5 as ruled.

## Notes / concerns
- **保存条件 kept**: D5/batch 4 removes it ("top-level 保存条件 button are gone" is task 4.1);
  keeping it in the right cluster preserves the landed save flow and its test. Batch 4 must
  drop it when the popover footer lands.
- **D1 "single applyRange state" implemented as a derivation**: the picker value derives from
  the SAME filter fields the query reads (no parallel state). Rationale: the frozen compact
  `shiftDate` clears the fields, so a separate state would drift from the datenav sharing the
  design explicitly says must carry over. The brief's binding D1 text (bounds into the EXISTING
  filter fields) supports this; flagged for design review.
- Preset labels use the prototype's spaced 近 7 天/近 30 天 (visual authority) rather than the
  brief's compact 近7天/近30天 shorthand.
