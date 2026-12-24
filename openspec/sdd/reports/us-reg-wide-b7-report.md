# Report — us-registration-wide-web Batch 7 (tasks 7.1-7.3)

## Implemented
- **Horizontal scroll (7.1)**: every data column carries a min-width (the D8 EIS-ish
  proportions: 患者 150, 检查项目 120, 检查室 90, 状态 78, 检查号 110, 检查医生 90,
  检查时间 118, 报告医生/报告时间 70, 创建时间 90, 临床诊断 120; 操作 76) —
  WIDE_COLUMNS `head` values (index.tsx:106-126). The scroll wrapper takes
  `overflowX/Y: auto` (index.tsx:2200) and the wide-mode rail card `minWidth: 0`
  (index.tsx:1703) so the min-content blowout scrolls INSIDE the card instead of
  stretching the page flex chain (ConsolePage already carries `minWidth: 0`).
- **The pin (7.1/7.3)**: ops th = stickyHeadStyle + `right: 0` + `boxShadow:
  -1px 0 0 <line>` + minWidth 76 (index.tsx:2221) — vertical (batch 2) and horizontal
  stickies compose. Ops td = `stickyBodyStyle` (index.tsx:1643, the batch-2 composite
  pattern with the row's own colorBgContainer family) + the same divider (index.tsx:2308).
  The divider token is `line` = colorBorderSecondary (the table's own border token).
  One added hover override in the injected sheet
  (`tr:hover > td[data-col="ops"] { background ... !important }`, index.tsx:2205): the
  inline opaque backdrop otherwise beats the plain hover rule, leaving the pinned cell
  unfilled while its row fills — antd fixed columns fill with their row.
- **Columns (7.2)**: +检查医生 (`registrar` reads the LIVE wire `row.registrarName`,
  null → '—', index.tsx:1599-1602), +报告医生/报告时间 (`reportDoc`/`reportTime` CONSTANT
  '—' placeholders, index.tsx:1603-1605; NO fake wire field — the type carries only
  registrarName). 检查项目 narrows: cell content caps at maxWidth 150 + ellipsis + the
  full value on `title` (the examRoom precedent), the pregnancy suffix stays outside the
  cap (index.tsx:1568-1583). DEFAULT order = EIS layout via WIDE_COLUMNS ordering.
- **Popover sync (7.2/7.3)**: automatic — DEFAULT_ORDER/COLUMN_LABELS/normalizeOrder
  derive from WIDE_COLUMNS; verified by test (new keys draggable, ops never lists).
- **Wire type**: `UsOrderView.registrarName: string | null` (us-orders.ts:134, additive,
  us-order-registrar-column is committed/live on the wire).

## TDD evidence
- RED: `pnpm exec vitest run us-registration-page` → exit 1, 14 failed / 80 passed (94)
  — all 5 new batch-7 tests + the 9 updated order expectations (the old 9-column
  state). Log: /tmp/us-web-b7-red.log
- GREEN: same command → exit 0, 94 passed / 94. Log: /tmp/us-web-b7-green.log
- `pnpm exec tsc --noEmit` → exit 0. Log: /tmp/us-web-b7-tsc.log

## Files changed
- lumen-web/src/pages/us/registration/index.tsx — WIDE_COLUMNS (106), wideCellStyle
  (1518-1521), items/registrar/report content (1568-1605), stickyBodyStyle + opsPinShadow
  (1643-1651), card minWidth (1703), wrapper overflow + hover override (2193-2205), ops
  th pin (2221), ops td pin (2308)
- lumen-web/src/api/us-orders.ts — registrarName field (130-134)
- lumen-web/src/test/us-registration-page.test.tsx — orderView fixture (+registrarName),
  batch-2 header test → 12 EIS headers (~2040), batch-3 DEFAULT_HEAD/DEFAULT_ORDER + the
  hard-coded order arrays, new batch-7 describe (3125-3319: min-widths + overflow, pin
  composite on th+td, registrar join + placeholders, items narrowing, pinned trigger +
  drag-set invariant)

## Self-review
- Scope: edits confined to the wide-table branch + the columns table + the wire type +
  tests. The parallel session's uncommitted us-order-edit hunks (roValueStyle, edit
  banner, bench, drawer comment @2876) are untouched — diff hunk-by-hunk verified.
- Tokens only (no hex); the shadow reuses the table's `line` token; antd icons untouched.
- The drag machinery (onColumnDragStart/Over/End, renderColumnRow, persistColumns,
  normalizeOrder) is byte-identical; the new keys ride the existing {order, hidden} shape.
- The placeholders carry no fake wire field; the em dash for a null registrar is the
  spec's rendering.
- jsdom honesty: the scroll assert reads the CAUSING styles (min-widths + wrapper
  overflowX + sticky right) per the brief's house ruling; token colors normalize via the
  detached-probe precedent (cssstyle hex→rgb()).

## Issues / concerns
- cssstyle does not reflect the `overflow` shorthand into `overflowX`, so the wrapper
  sets explicit `overflowX/overflowY` longhands (browser-identical, assertion-friendly).
- Under extreme squeeze, 创建时间 (min 90) may wrap its stamp to two lines (no nowrap on
  tdStyle; the D8 table is implemented as written). Flag if the visual review dislikes it.
- Sticky-body cells accept that the pinned cell paints ABOVE scrolled sibling cells via
  positioning (no zIndex on tds) — DOM order suffices; the sticky th keeps zIndex 2.
- Did NOT tick tasks.md/loop-state (coordinator owns the state machine and the commit).
