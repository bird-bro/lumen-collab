# Tasks — us-registration-wide-web

## 1. 查询区两层重排 (拍板 03∪04/05, TDD)

- [x] 1.1 Red: `us-registration-page.test.tsx` — the wide state renders the 常驻 row (检查时间 RangePicker defaulting to today / 患者姓名 / 检查号 + 查询/重置) with 我的查询 + 更多条件 pinned right; expanding 更多条件 reveals 影像号/患者类型/检查室/检查项目/就诊卡号; the range picker completes full-day bounds into the query params (anchor semantics asserted via the param values, backend-side per us-order-query-extend)
- [x] 1.2 Green: rebuild the `rail-xhead` branch as the single white qzone (design D2); add the `presets` RangePicker (design D1); wire `roomId` into the page/count query types (`src/api/us-orders`)
- [x] 1.3 The preset click sets the range; 重置 clears to the default-today range (the datenav shared date state untouched)
- [x] 1.4 meter parity (review finding, batch 2 executes): `loadCounts` sends the SAME composed conditions as the page query — the five snapshot/jsonb keys + `roomId` + the effective anchor range (the same empty-fields fallback), so the chips narrow identically (delta scenario「Wide conditions compose through the query row」THEN clause); Red = a meter call carries `roomId`/name conditions in the statusCounts arg

## 2. 宽表 9 列重组 (拍板 01/02/03 + 两行患者格, TDD)

- [x] 2.1 Red: the wide table renders exactly the 9 columns; the patient cell reads two lines (line 1 = 姓名 性别 年龄, line 2 = 卡号 来源 + the red 急 AFTER the source; no patId in the cell); the 检查项目 cell carries the cyan pregnancy suffix; the two time columns read anchor vs audit; the row stripe rides the dict hue (CANCELLED hatch + dim); sticky header present; no 类别/孕检/急诊 columns
- [x] 2.2 Green: rework the wide `<table>` branch per design D3/D7 (keyed columns, stripe helper lifted from the card derivation)
- [x] 2.3 The 列设置 Dropdown items sync to the 8 hideable keys (类别/孕检 gone, 创建时间 in)

## 3. 列设置拖拽排序 (拍板 07-A, TDD)

- [x] 3.1 Red: the ops header renders `SettingOutlined`; the popover shows the 显示段 (HolderOutlined handles, 患者 LockOutlined fixed) + 隐藏段 + 重置; dragging reorders the table columns; toggling moves rows between sections and hides/shows columns; the state persists as `{order, hidden}` and rehydrates (absent order → default)
- [x] 3.2 Green: build the popover per design D3/D4 (HTML5 DnD, page-local, no drag library); replace the landed show/hide-only Dropdown
- [x] 3.3 Reset restores the default order/visibility and re-renders

## 4. 我的查询 Popover 化 (拍板 06-A, TDD)

- [x] 4.1 Red: the trigger is `StarOutlined`-iconed; clicking opens a popover listing saved filters (default star, 设默认/删除, ＋保存当前条件 footer with `SaveOutlined`); applying a saved search composes the conditions; the landed Modal-list entry and the top-level 保存条件 button are gone; the save-name Modal survives behind the footer
- [x] 4.2 Green: swap the Modal-list for the popover (design D5); persistence calls unchanged

## 5. icon 组件化 (叁节表, TDD)

- [x] 5.0 carry-over (batch-4 review ruling): fix the booking-dialog 「D+1 floor」 test's date-boundary landmine — assert the tomorrow cell as the D+1 floor anchor (or gate the today-cell assert on the calendar's anchor month containing today); deterministic month-end red would block the batch-6 verify gate (proven 2026-11-30: 85P/1F `Unable to find … name "2026-11-30"`) — DONE by the parallel us-order-edit verify session (bd8a26e, the same month-gated form, coordinator-verified; my batch-5 verify-only)
- [x] 5.1 Red: no wide-state control carries ⚙/★/▾/▴ literals; 查询/重置/更多条件/列设置/我的查询/保存当前条件 render the mapped icon components (design D6); the 更多条件 chevron rotates when open
- [x] 5.2 Green: swap the glyphs; extend the DOM assertions

## 6. Verify

- [x] 6.1 `pnpm test` green (page family + the full suite); `pnpm build` green
- [ ] 6.2 Visual pass against the prototype (1366×768 included); `openspec verify` L1/L2/L3 — verify.md overall PASS
