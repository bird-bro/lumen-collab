# web-us-station Delta — us-order-query-extend-2

## MODIFIED Requirements

### Requirement: Order List

The registration workbench SHALL present orders in BOTH states from the real page endpoint:
the COMPACT rail renders the day's 今日登记单 as the v2 card anatomy (user-drawn prototype
`docs/prototypes/us-rail-card-v2.html` variant A, approved 2026-11-26): identity band,
hairline separator, time band, items row, ids row, the left state stripe — with the visit
source in the head lead and ONE 检查时间 anchor — under the status chips; the WIDE state
renders the full paged table (us-registration-wide-list 9 columns: 患者 / 检查项目 / 检查室 /
状态 / 检查号 / 检查时间 / 创建时间 / 临床诊断 / 操作 — prototype authority
`docs/prototypes/us-registration-wide-list.html`, 拍板 01-07 settled 2026-11-27). The 类别
column is RETIRED (拍板 01, user: 没有类别这个字段 — the server-stamped `registrationType`
fact reads through the 检查时间 column: a 预登记单 renders its slot range, a 现场单 its
registration moment; the compact card's chip retirement stands). The patient cell renders
TWO LINES (user ruling 2026-11-27): line 1 = 姓名 性别 年龄, line 2 = 就诊卡号 来源
急诊标识 — the red 急 rides line 2 AFTER the source, never a name prefix; the 影像号(patId)
leaves the cell (it stays a query key). The 孕检 column is retired into the 检查项目 cell's
cyan pregnancy suffix (拍板 02, card-flow isomorphism). The rows SHALL additionally carry
the exam room: the compact card renders the room's `roomName` as the time band's pin
segment (rendered only when a room is set), the wide table keeps its 检查室 column; a null
room (legacy rows, dangling id) renders '—' in the wide column. The wide table rows carry a
3px left stripe riding the dict-1031 tag hue (the card stripe grammar: CANCELLED hatch +
0.55 dim), a sticky header, and a hover fill. The status chips (拍板 03-B: not a dropdown —
the chips are the desk workload meter) SHALL render the SIX machine statuses
(已登记/检查中/诊断中/已完成/已打印/已取消, user ruling 2026-11-26) with labels AND colors
resolved from dict catalog 1031 「登记单状态」 through the id-anchored session-cached lookup
(`dictItemsById` + the recorded enum-name→code bridge; chip order follows the dict `sort`;
the DB-configured `tag` color token maps through the design-token hue map — blue/green/
amber/red/gray, unknown/absent → the neutral fills, never ad-hoc hex — user ruling
2026-11-26), carry the `/orders/status-counts` counts, support multi-select-toggle
semantics with the default 已登记, and feed the status IN-filter (the former 预登记 zero
chip is retired with its state — the machine no longer defines it; the hard-coded
`STATUS_LABELS` map is retired with it). The state tags on the compact cards and the wide
table resolve their labels and colors through the same catalog-1031 lookup with the
bridge's 中文 labels and the neutral tint as the failure fallback. The wide state SHALL
expose the query zone as ONE always-visible white band with a SINGLE wrapping row (user
ruling 2026-11-30: the 更多条件 two-layer split and the toggle RETIRE — a big screen shows
one line, a second line only when the row genuinely cannot fit), every field riding the
user-fixed order 检查时间 · 检查室 · 检查号 · 影像号 · 就诊卡号 · 患者姓名 · 来源 ·
检查项目 · 登记时间 · 报告医生 · 报告时间 · 申请时间 · 申请医生 · 申请科室 with the
查询/重置 buttons trailing the last field and the 我的查询 trigger pinned to its line's
right edge (the former fixed-button-slots guarantee retires with the toggle — buttons flow
with the fields). 检查时间 stays the date-granularity RangePicker (今天/昨天/近7天/近30天
presets, default today, full-day bounds into `applyTimeStart`/`applyTimeEnd` — the backend
anchors `COALESCE(booking_time, create_time)` per us-order-query-extend 拍板 05-A, and the
filter is LABELED 检查时间, never 申请时间); 检查室 and 来源 (relabeled from 患者类型,
2026-11-30) render `mode="multiple"` selects (empty = 不过滤, comma-IN wire semantics per
us-order-query-extend-2); 登记时间/报告时间/申请时间 render date-granularity RangePickers
(full-day bounds into `createTimeStart`/`createTimeEnd`, `reportTimeStart`/`reportTimeEnd`,
`hisApplyTimeStart`/`hisApplyTimeEnd` respectively); 报告医生/申请医生/申请科室 render text
inputs; the query inputs carry NO placeholder hints (user ruling 2026-11-30). The query
labels and the status-chip labels ride `token.fontSize` — the same scale as the table
headers (user rulings 2026-11-30: the chrome font scale unifies at 18). The compact state
carries NO query row (unchanged). 我的查询 (拍板 06-A) SHALL open as a popover dropdown
under its `StarOutlined` trigger (NOT a Modal; the distant Modal entry is retired) with
保存当前条件 absorbed into the popover footer (`SaveOutlined`) — persistence stays the
landed search-filters REST (create/set-default/delete; the default auto-applies on load;
the saved JSON query object simply carries arrays and the new keys). 列设置 (拍板 07-A,
RCP TableHeader isomorph) SHALL render as a popover off the ops header's `SettingOutlined`
icon-button with a 显示段 (drag-reorder rows via `HolderOutlined` handles; the 患者 row
fixed with `LockOutlined`; the 操作 column never listed) + a 隐藏段 + per-row visibility
toggles + 重置, persisted to localStorage under the existing columns key as `{order,
hidden}` (absent `order` = the default order — a free migration from the landed
show/hide-only record). The wide-state controls' icons SHALL be `@ant-design/icons`
components only (查询 `SearchOutlined`, 重置 `UndoOutlined`, 我的查询 `StarOutlined`,
列设置 `SettingOutlined`) — the literal ⚙ ★ ▾ ▴ glyphs are retired from every control
(user ruling 2026-11-27; word-tags 急/占位/预约 stay text). The compact rail and
the autorefresh mini switch follow the prototype's 紧凑化对照. The 2026-11-30 visual review reworks the WIDE table's geometry and
columns (us-registration-wide-list amendment): the table scrolls HORIZONTALLY when narrow
(data columns carry min-widths — never squeeze-to-fit) with the 操作 column pinned right
via `position: sticky; right: 0` + an opaque backdrop + a left shadow divider (the RCP
`fixed: 'right'` pattern; the pinned column never joins the drag set); the 检查项目 column
narrows; the column set gains 检查医生 (`registrarName` — the backend registrar join per
us-order-registrar-column; an unresolvable registrar renders the em dash) and the
报告医生 / 报告时间 placeholder columns (the EIS 诊断 pair's position — they render "—"
until the report workflow proposal lands their data source; the 2026-11-27 "report pairs
stay out" verdict is OVERRIDDEN by the user's visual review, recorded in the coordination
doc), with the DEFAULT order following the EIS layout. The wide state's 修改 opens the
1200px EDIT DRAWER (the RCP drawer form, the user's 2026-11-30 拍板) INSTEAD of switching
to the compact state — the mode never flips: the workbench form's editable sections
extract into a SHARED edit-surface component used by BOTH the compact bench (in-place,
us-order-edit semantics byte-preserved) and the wide drawer; the drawer closes per the
house drawer rulings (closable end + maskClosable false) and cancels without side
effects.

#### Scenario: List renders with state and identity

- **WHEN** the page loads
- **THEN** the orders render from the real backend — the compact rail beside the form,
  the wide table on toggle — with accession, patient identity, item summary, state
  tags, the 检查室 name (the compact card's time band pin segment, rendered only when
  a room is set / the wide table's column, which renders '—' when the room is absent)
- **AND** the compact card head reads the patient name (the card's only bold text),
  the gender·age pair, and the visit source as plain tertiary text behind a dot
  separator — the 现场/预约 category chip is dropped from the card (the fact stays
  server-stamped on `registrationType`; the wide table's 类别 column is retired —
  us-registration-wide-list 拍板 01 — the fact reads through the 检查时间 column), and
  the head tail carries the cancel action alone (a cancelled row's tail renders the
  em-dash placeholder instead)
- **AND** the time band reads ONE 检查时间 anchor under the clock glyph — the booked
  slot datetime for 预约单, the registration moment (当天 + 时分) for 现场单 — the
  full 年月日时分 at regular weight in the normal ink (NOT the order-log semantics;
  the wide table's 创建时间 column keeps the audit value), with the status chip alone
  on the band's right edge

#### Scenario: The card anatomy carries the v2 layout

- **WHEN** a compact card renders
- **THEN** a 4px left stripe rides the dict-1031 tag hue of the order status (unconfigured
  hue renders transparent; CANCELLED renders the diagonal hatch with the whole card at
  0.55 opacity and no cancel action)
- **AND** a hairline separates the identity band from the clinical body
- **AND** the items line defaults to ONE line with a click-to-expand chevron on
  multi-item cards (the chevron toggles the full item list and its aria-expanded state;
  single-item cards render no chevron, and no hover tooltip serves the overflow)
- **AND** the ids line reads the 就诊卡号 (snapshot cardNo; absent on legacy rows — the
  number line then shows the accession alone) and the 检查流水号 behind icon prefixes
  with the quaternary dot dropped
- **AND** live emergency orders render the red 急 glyph at the ids line's right edge and
  a red card border; cancelled orders never alarm — the default line + the dim/hatch
  treatment is the card's exit state, and the 急 glyph stays as the record's fact dimmed
  with the card (the border is the alarm channel)

#### Scenario: The card keeps one icon and one bold discipline

- **WHEN** the card renders its icons and text
- **THEN** every card icon (clock, room pin, idcard, barcode, items chevron) renders
  tertiary gray with no tint or background — color stays reserved for the status chip,
  the 急 glyph, and the cancel action
- **AND** the 20px patient name is the card's only bold text (the time value and room
  read regular weight in the normal ink)

#### Scenario: The wide table carries the 9-column rework

<!-- us-registration-wide-list: the wide-state column anatomy (prototype 壹 Band C) -->

- **WHEN** the workbench is in the wide state
- **THEN** the table renders the rework column set — as landed by the 9-column rework
  (患者 / 检查项目 / 检查室 / 状态 / 检查号 / 检查时间 / 创建时间 / 临床诊断 / 操作, the
  急诊/孕检/类别 columns retired: 急诊 rides the patient cell line 2 after the source,
  孕检 rides the items cell's cyan suffix, 类别 reads through the 检查时间 column) and
  grown by the 2026-11-30 amendment to the EIS layout (the 检查医生/报告医生/报告时间
  columns join — the「The wide columns follow the EIS layout with the registrar pair」
  scenario owns the final set)
- **AND** the patient cell renders two lines — line 1 = 姓名 性别 年龄, line 2 = 就诊卡号
  来源 急诊标识 (the red 急 after the source; a 占位 row renders the dashed 占位 tag on
  line 1 and the red 急 on line 2)
- **AND** the 检查时间 column reads the anchor (预约单 = the slot range, 现场单 = the
  registration moment) and the 创建时间 column reads the audit timestamp (拍板 03-C; a
  现场单 row legitimately shows the same value in both — the v1 data model has no separate
  exam-start timestamp)
- **AND** each row's first cell carries a 3px left stripe riding the dict-1031 tag hue;
  CANCELLED rows render the diagonal hatch with the row dimmed (the card stripe grammar);
  the header is sticky and rows hover-fill

#### Scenario: The wide query zone layers 常驻 and 更多条件

<!-- scenario superseded in place by us-order-query-extend-2 (user ruling 2026-11-30):
     the two-layer split and the 更多条件 toggle RETIRE for ONE always-visible wrapping
     row in the fixed field order; the NAME stays for delta-superset integrity, the
     structure moves — history survives in this comment -->

- **WHEN** the workbench is in the wide state
- **THEN** ONE white query band renders ONE flex-wrap row of ALWAYS-VISIBLE fields in the
  fixed order 检查时间 RangePicker (date granularity, the 今天/昨天/近7天/近30天 presets,
  defaulting to today and completing the full-day bounds into
  `applyTimeStart`/`applyTimeEnd`), 检查室 (multi-select), 检查号, 影像号, 就诊卡号,
  患者姓名, 来源 (multi-select), 检查项目, 登记时间 RangePicker, 报告医生, 报告时间
  RangePicker, 申请时间 RangePicker, 申请医生, 申请科室 — followed by the 查询/重置
  buttons, with 我的查询 pinned to its line's right edge
- **AND** 检查室/来源 ride `mode="multiple"` selects (empty = 不过滤; the wire carries the
  comma-joined IN-set per us-order-query-extend-2); the query inputs carry no placeholder
  hints
- **AND** the row wraps naturally — a wide screen shows ONE line, a second line appears
  only when the row cannot fit (no fixed row count, no toggle)
- **AND** the query rides the real page endpoint with every composed condition (the anchor
  semantics live backend-side per us-order-query-extend; the new conditions per
  us-order-query-extend-2)

#### Scenario: Column settings drag-sort, hide, and reset

<!-- us-registration-wide-list 拍板 07-A: RCP TableHeader isomorph; the landed
     show/hide-only dropdown is retired -->

- **WHEN** the operator opens 列设置 from the ops header's `SettingOutlined` icon-button
- **THEN** the popover lists the hideable columns in a draggable 显示段 (each row a
  `HolderOutlined` handle + label + visibility toggle; the 患者 row fixed with
  `LockOutlined`; the 操作 column never listed) and a 隐藏段 for the hidden ones
- **AND** dragging a row reorders the table columns live; toggling a row's visibility
  moves it between the sections and hides/shows the column; 重置 restores the default
  order and visibility
- **AND** the state persists to localStorage under the existing columns key as
  `{order, hidden}` and rehydrates on load (an absent/legacy `order` falls back to the
  default order)

#### Scenario: Status chips carry the meter and multi-select

<!-- scenario superseded in place by the 2026-11-26 six-state ruling: the retired
shape (hard-coded STATUS_LABELS over the former enum incl. a zero-rendering 预登记
chip) survives only in this comment for history -->

- **WHEN** the workbench loads (or refreshes) in either state
- **THEN** the six chips render in dict-1031 `sort` order with the dict-resolved labels
  and the dict-configured colors (the `tag` hue through the design-token map) and the
  zero-filled per-status counts from the status-counts endpoint, multi-select toggles
  narrow the list through the status IN-filter, and the default selection is 已登记

#### Scenario: The rail quick-search narrows the list and the meter

<!-- carried verbatim from the main spec: the rail-quick-search scenario landed
     (b7d3d14) AFTER this delta was authored - the MODIFIED superset must carry it
     or the archive would drop it -->

- **WHEN** the operator types into the compact rail's quick-search box
- **THEN** the debounced keyword rides BOTH the page query and the status-count query
  (the chips' meter narrows with the list), server-side OR-matching name / accession /
  snapshot patId / cardNo

#### Scenario: Wide conditions compose through the query row

<!-- name carried from the main spec for delta-superset integrity; re-scoped by
     us-order-query-extend-2 to the always-visible row and its widened conditions -->

- **WHEN** the operator fills any condition in the wide query band
- **THEN** the list queries the page endpoint with the composed parameters (the anchor
  range, the room IN-set, the source IN-set, the snapshot/jsonb conditions, the 登记时间
  range, the report-pair placeholders, the 申请时间 date-cast range, the 申请医生/申请科室
  contains filters) and the results reflect every condition; the meter narrows identically

#### Scenario: 我的查询 persists and auto-applies the default

<!-- name carried from the main spec for delta-superset integrity; the landed distant
     Modal + scattered save button are retired (us-registration-wide-list 拍板 06-A);
     persistence unchanged (v2 拍板 07-A, already landed) -->

- **WHEN** the operator opens 我的查询 from its `StarOutlined` trigger
- **THEN** a popover lists the saved searches for this page (default marked, per-row
  设默认/删除, footer ＋保存当前条件) and clicking one applies its conditions; saving and
  defaulting persist through the search-filters REST exactly as landed, and reloading the
  page auto-applies the default search's conditions

#### Scenario: The wide state keeps the icon discipline

<!-- us-registration-wide-list: the literal-glyph retirement (prototype 叁 icon table);
     the 更多条件/收起 toggle item retires with the toggle (us-order-query-extend-2) -->

- **WHEN** any wide-state control renders (query buttons, popovers, the ops header)
- **THEN** every icon is an `@ant-design/icons` component (查询 `SearchOutlined`, 重置
  `UndoOutlined`, 我的查询 `StarOutlined`, 保存当前条件 `SaveOutlined`, 列设置
  `SettingOutlined`, 拖拽把手 `HolderOutlined`, 固定列 `LockOutlined`; 取消登记 stays the
  landed ConsoleAction `cancel`) and no control carries the literal ⚙ ★ ▾ ▴ glyphs
  (word-tags 急/占位/预约 remain text)

#### Scenario: The wide table scrolls horizontally with the ops column pinned

<!-- us-registration-wide-list 2026-11-30 amendment: the RCP fixed-right pattern -->

- **WHEN** the wide table renders narrower than its columns' min-widths
- **THEN** the table scrolls HORIZONTALLY (the columns keep their min-widths and never
  squeeze), and the 操作 column pins to the right edge via `position: sticky; right: 0`
  over an opaque backdrop with a left shadow divider — the pinned ops header cell keeps
  the 列设置 trigger usable while scrolled
- **AND** the pinned column never joins the 列设置 drag set (the batch-3 invariant holds
  through the scroll)

#### Scenario: The wide columns follow the EIS layout with the registrar pair

<!-- us-registration-wide-list 2026-11-30 amendment: EIS column order + the registrar
     join + the report pair placeholders -->

- **WHEN** the wide table renders
- **THEN** the 检查项目 column reads narrowed (max-width + ellipsis) and the column set
  gains 检查医生 (the row's `registrarName`; an unresolvable registrar renders the em
  dash) plus 报告医生 / 报告时间 rendering "—" until the report workflow proposal lands
  their data source, with the DEFAULT order following the EIS layout (患者/检查项目/
  检查室/状态/检查号/检查医生/检查时间/报告医生/报告时间/创建时间/临床诊断/操作)
- **AND** all columns stay 列设置 manageable (the drag order + visibility include the new
  keys; the placeholders hide like any column)

#### Scenario: Editing from the wide state never flips the mode

<!-- us-registration-wide-list 2026-11-30 拍板: RCP 同款 drawer; the landed
     setMode('compact') yield inside openEdit is retired for the wide state -->

- **WHEN** the operator clicks 修改登记单 on a wide-state row
- **THEN** a 1200px edit drawer opens over the table (title 修改登记单 + 检查号) hosting
  the SHARED edit surface (the edit banner + the locked patient block + the editable
  请检/检查 sections + the amendment submit) — the mode STAYS wide and the list never
  switches away
- **AND** the drawer closes per the house drawer rulings (closable at the end, mask not
  closable) and a cancel leaves NO side effects; a successful submit toasts, closes the
  drawer, and refreshes the list
- **AND** the compact state's in-place bench editing keeps its landed behavior (the shared
  surface serves both hosts; the us-order-edit PUT body and the identity lock are
  byte-preserved)
