# Proposal: us-registration-wide-web

## Why

The `/us/registration` wide-list state landed from the v2 prototype with four messes the user
named (2026-11-27; prototype authority `docs/prototypes/us-registration-wide-list.html`, 拍板
01-07 all settled): query conditions (two raw datetime text inputs, buttons drifting with
flex-wrap, 我的查询 as a distant Modal, the save entry scattered as a 4th button), field display
(emergency double-channelled, a 88px pregnancy column 95% '—', a 类别 column the user says does
not exist as a field), iconography (literal ⚙ ★ ▾ ▴ glyphs inside controls), and layout (two
stacked tinted bands). The card-flow COMPACT state is frozen (us-rail-card-v2, 2026-11-26) and
untouched. The backend counterpart `us-order-query-extend` lands the anchor predicate + 检查室
key this change consumes.

## What Changes

- **查询区两层重排 (拍板 03∪04, RCP PlusSearch ∪ EIS ultrasonic SearchForm)**: ONE white band
  with two rows — 常驻行 = 检查时间 RangePicker (date granularity, presets
  今天/昨天/近7天/近30天, default today; frontend completes the 00:00:00–23:59:59 bounds) /
  患者姓名 / 检查号 + 查询/重置 buttons pinned right after the fields; 更多条件行 (collapsible)
  = 影像号 / 患者类型 / 检查室 (NEW, rides the backend `roomId`) / 检查项目 / 就诊卡号. The
  meta actions (我的查询, 更多条件 toggle) pin the row's right edge — buttons never drift with
  wrap. The status chips band (Band A) and the compact datenav stay as landed.
- **宽表 9 列重组 (拍板 01/02/03 + 2026-11-27 rulings)**: 患者 / 检查项目 / 检查室 / 状态 /
  检查号 / 检查时间 / 创建时间 / 临床诊断 / 操作. 患者格两行制 (line 1 = 姓名 性别 年龄;
  line 2 = 就诊卡号 来源 急诊标识 — the red 急 AFTER the source, never a name prefix; 影像号
  leaves the cell); 类别 column retired (拍板 01 — 预约/现场 self-evident from the 检查时间
  column); 孕检 column retired into the items cell's cyan suffix (拍板 02); the time column
  splits into 检查时间 (anchor) + 创建时间 (audit) (拍板 03-C); row-left 3px dict-1031 hue
  stripe = the card stripe grammar (CANCELLED hatch + dim); sticky header + hover fill.
- **列设置拖拽排序 (拍板 07-A, RCP TableHeader isomorph)**: the ⚙ glyph button becomes
  `SettingOutlined`; the dropdown becomes a popover with 显示段 (drag handles
  `HolderOutlined`; 患者固定 `LockOutlined`, 操作列 never listed) + 隐藏段 + per-row
  visibility toggles + 重置; localStorage under the existing columns key now stores
  `{order, hidden}`.
- **我的查询 Popover 化 (拍板 06-A)**: the ★▾ literal-glyph Modal entry becomes a
  `StarOutlined` popover dropdown under its trigger; 保存当前条件 absorbs into the popover
  footer (`SaveOutlined`); persistence unchanged (search-filters REST, already landed).
- **icon 组件化**: 查询 `SearchOutlined` / 重置 `UndoOutlined` / 更多条件 `DownOutlined`
  (rotating) — the literal glyphs retire; the card icons and ConsoleAction `cancel` stay.
- **契约对齐**: the time params keep `applyTimeStart`/`applyTimeEnd` (backend semantics now
  the anchor — 检查时间 label); `roomId` joins the page/count query params.

## Capabilities

### New Capabilities

(none)

### Modified Capabilities

- `web-us-station`: 「Order List」 — the WIDE-state clauses re-scoped (two-layer query zone,
  9-column rework, two time columns, row stripe, patient two-line cell, 类别 column removed);
  the 列设置/我的查询 clauses re-scoped (drag sort popover / trigger popover); the compact-card
  clauses and scenarios carried verbatim as the superset; new scenarios for the query-zone
  layering, the column-settings drag, and the icon discipline.

## Impact

- **Code**: `lumen-web` `src/pages/us/registration/index.tsx` wide-state branches only
  (query zone, wide table, column-settings, my-queries popover, filter types) — the compact
  card flow, the bench form, the dialogs stay byte-identical in behavior. `src/api/us-orders`
  query type gains `roomId`; the columns localStorage record changes shape (`hidden` map →
  `{order, hidden}` with a migration-free read: absent `order` = the default order).
- **API**: consumes the real `/api/v1/us/orders` + `/status-counts` with `roomId` (backend
  proposal `us-order-query-extend` lands first; no mock layer — ruling 2026-11-05).
- **Tests**: the page test family (`us-registration-page.test.tsx`) extends: query-zone
  layering (常驻 3 keys + 更多条件 toggle), the two time columns, the patient two-line cell,
  the stripe, column-settings drag/toggle/reset, the my-queries popover entry. The icon
  discipline (no literal glyphs in controls) rides the existing DOM assertions.

## Amendment (2026-11-30, the user's visual review)

After the verify credential (11/11 PASS) the review ruled three reworks, absorbed as
tasks 7-8: (a) the wide table scrolls horizontally with the ops column pinned right (RCP
`fixed: 'right'`); (b) the columns follow the EIS layout — 检查项目 narrows, the set gains
检查医生 (the backend `registrarName` join, change `us-order-registrar-column`) and the
报告医生/报告时间 placeholders (the 2026-11-27 "report pairs stay out" verdict OVERRIDDEN
— they render "—" until the report workflow proposal lands their data source); (c) the
wide state's 修改 opens the 1200px edit drawer (RCP 同款) instead of switching to the
compact state — the workbench form's editable sections extract into a shared surface
serving the bench (in-place) and the drawer, us-order-edit semantics byte-preserved.
The verify.md credential REGENERATES after batches 7-8 (the spec grew first).
