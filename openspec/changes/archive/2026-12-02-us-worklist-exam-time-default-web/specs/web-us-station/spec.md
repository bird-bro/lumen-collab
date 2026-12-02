## MODIFIED Requirements

### Requirement: Order List

The registration workbench SHALL present orders in BOTH states from the real page endpoint:
the COMPACT rail renders the day's 今日登记单 as the v2 card anatomy (user-drawn prototype
`docs/prototypes/us-rail-card-v2.html` variant A, approved 2026-11-26; the row order
amended 2026-12-02): identity band, hairline separator, items row, ids row, and the time
band as the card's BOTTOM row (检查时间 + 检查室 slide below the retrieval ids; the status
chip keeps the band's right edge — the bottom-right corner answers 到哪步), the left state
stripe throughout, ONE 检查时间 anchor, the visit source leading the ids row; the WIDE state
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
expose the query zone as ONE white band hosting ONE auto-fill field GRID (user ruling
2026-12-01, superseding the 2026-11-30 always-visible single row and its toggle retirement:
the D2 fold RETURNS and the band adopts the RCP plus-search pattern — the fields AND the
action cell share ONE auto-fill grid of ≥380px cells so every full-date range control
always clears the 2026-11-30 280px evidence floor; the extras collapse behind a restored
更多条件 icon-chip toggle, and the 查询/重置/我的查询/更多条件 cluster occupies the next
free grid cell after the fields — no reserved side column, no blank area below the
buttons). The default view carries the six key fields in the user's 2026-12-01 fixed order
登记时间 · 检查室 · 检查号 · 患者姓名 · 就诊卡号 · 患者来源 (影像号 LEFT the band per the
same field list; the 来源 label reads 患者来源 from 2026-12-01); the extras ride the same
grid in the fixed tail order 检查时间 · 检查项目 · 报告时间 · 报告医生 · 申请时间 ·
申请医生 · 申请科室 (the 2026-12-02 order tweak: the time picker LEADS each cluster).
The shared date — the compact datenav day, default today — bounds
登记时间 (full-day bounds into `createTimeStart`/`createTimeEnd` with the
今天/昨天/近7天/近30天 presets): the day query IS create-time (2026-12-01 — the page query
and the status meter both bound create time). 检查时间 stays the
date-granularity RangePicker with its preset group but rides EMPTY until the operator sets
it (no shared-date fallback, 2026-12-01; full-day bounds into
`applyTimeStart`/`applyTimeEnd` — the backend
anchors `COALESCE(booking_time, create_time)` per us-order-query-extend 拍板 05-A, and the
filter is LABELED 检查时间, never 申请时间); 检查室 and 患者来源 render `mode="multiple"`
selects (empty = 不过滤, comma-IN wire semantics per us-order-query-extend-2); 报告时间/
申请时间 render date-granularity RangePickers with the SAME 今天/昨天/近7天/近30天 preset
group as every range pair in the band (us-worklist-exam-time-default-web 2026-12-02 — the
two extras pairs were the last missing it; full-day bounds into
`reportTimeStart`/`reportTimeEnd`, `hisApplyTimeStart`/`hisApplyTimeEnd` respectively, the
pairs still ride EMPTY);
报告医生/申请医生/申请科室 render text
inputs; the query inputs carry NO placeholder hints (user ruling 2026-11-30). The query
labels pin at a 4em width (tracking `token.fontSize`) so every control starts at the same
column offset and a viewport-driven wrap snaps to the column edges (1920 shows four columns
per row); the labels and the status-chip labels ride `token.fontSize` — the same scale as the table
headers (user rulings 2026-11-30: the chrome font scale unifies at 18). The compact state
carries NO query row (unchanged); the compact datenav band hosts the SAME 登记时间 pair
INLINE (user ask 2026-12-01, the narrow-rail date-range query — final form: the picker +
preset group rides the band between the 上一日/下一日 buttons, one value and one handler
with the wide band's pair; the per-day badge calendar retired with its popover — the antd
panel covers month navigation; the ‹ › shift slides an explicit range whole; clearing the
picker restores the shared day). 我的查询 (拍板 06-A) SHALL open as a popover dropdown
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
列设置 `SettingOutlined`, the 更多条件 toggle `DownOutlined`/`UpOutlined`) — the literal
⚙ ★ ▾ ▴ glyphs are retired from every control
(user ruling 2026-11-27; the 2026-12-01 pass extends the discipline to the compact datenav:
the ‹ › punctuation-glyph buttons — 上一日/下一日/跳转上一月/下一月 — render
`LeftOutlined`/`RightOutlined`; word-tags 急/占位/预约 stay text). The compact rail and
the autorefresh mini switch follow the prototype's 紧凑化对照; the compact head row is
NOWRAP (2026-12-02, no rail-width increase — the 30px 工作台切换 circle never wraps off
line 1 on a narrow rail; the datenav picker yields the room, its 280 floor dropping to a
shrinkable basis `width 280 + minWidth 0`, while the wide head keeps its wrap for the
chips flow). The 2026-11-30 visual review reworks the WIDE table's geometry and
columns (us-registration-wide-list amendment): the table scrolls HORIZONTALLY when narrow
(data columns carry FIXED widths — width + minWidth together — never squeeze-to-fit) with the 操作 column pinned right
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

<!-- scenario superseded in place twice: us-order-query-extend-2 (user ruling 2026-11-30)
     retired the toggle for ONE always-visible wrapping row; us-wide-band-collapse-web
     (user ruling 2026-12-01) restores the fold and rebuilds the band as the RCP
     plus-search grid — the NAME stays for delta-superset integrity, the structure
     moves, history survives in this comment -->

- **WHEN** the workbench is in the wide state
- **THEN** ONE white query band renders ONE auto-fill grid of ≥380px cells in the fixed
  order 登记时间 RangePicker (the shared-date default — today — completing the full-day
  bounds into `createTimeStart`/`createTimeEnd`, the 今天/昨天/近7天/近30天 presets),
  检查室 (multi-select), 检查号, 患者姓名, 就诊卡号, 患者来源 (multi-select) — followed by
  the ACTION CELL (查询/重置/我的查询/更多条件) riding the same grid flow (no reserved
  side column, no blank area below the buttons); the extras — 检查时间 RangePicker (the
  今天/昨天/近7天/近30天 presets, NO default), 检查项目, 报告时间 RangePicker (the same
  presets — the 2026-12-02 preset-group completion), 报告医生,
  申请时间 RangePicker (the same presets), 申请医生, 申请科室 — collapse behind the
  更多条件 icon-chip
  toggle and share the SAME grid when expanded (fold/expand never reflows the default row;
  the 2026-12-02 order tweak puts the time picker first in each cluster)
- **AND** the shared date (the compact datenav day, default today) bounds 登记时间 — the
  day query IS create-time (the page query and the status meter); the 检查时间 anchor
  rides EMPTY until the operator sets it
- **AND** 检查室/患者来源 ride `mode="multiple"` selects (empty = 不过滤; the wire carries the
  comma-joined IN-set per us-order-query-extend-2); the query inputs carry no placeholder
  hints; 影像号 renders NOWHERE in the band (2026-12-01 field list)
- **AND** a viewport-driven wrap snaps to the column edges (1920 → four columns per row;
  the labels pin at a 4em width so the controls align per column)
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

- **WHEN** the wide table renders narrower than its columns' fixed widths (width +
  minWidth together)
- **THEN** the table scrolls HORIZONTALLY (the columns keep their fixed widths and never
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

### Requirement: Worklist Page

The US workstation SHALL keep the 诊断列表 page at route `us/worklist` (component key
`us/worklist/index`) as the station's second promoted page under the US workstation W node
(reachable when the user holds `us:order:list`; UI authority
`docs/prototypes/us-worklist.html` as corrected by the user 2026-11-30: the ops column is
ICON-ONLY like RCP, and the page styling follows the registration wide-state idiom —
`us-otable` grammar, the one-band single-wrap query row, `token.fontSize` headers — no
divergent styling).

The page SHALL render ONE rail card (the registration wide-state surface's mirror — no
split bands, no shell gaps between sections): the tinted head (the chips row + the
auto-refresh switch pinned right, default ON — the 30s interval re-runs the current page
+ the meter, off = explicit opt-out), the white query zone, the wide table area and the
shared ConsolePagination foot, separated by hairline dividers:

- the status chips row (the tinted head): the FIVE report statuses of the US diagnostic
  surface — 待诊断/诊断中/已诊断/已打印/已取消 (dict catalog 1032 「超声报告状态」, the
  per-modality 报告状态 label authority, user ruling 2026-12-02) — with labels and colors
  resolved through the 1032 id-anchored lookup (the us-order-query-extend-2 convention — this
  page rides it, never a private label map), the `/orders/status-counts` counts, multi-select
  toggle semantics, feeding the status IN-filter. The 待诊断 chip is the MERGED chip: it owns
  the machine-token set {`REGISTERED`, `IN_EXAM`} (the report has not started under either);
  every other chip owns exactly one token (诊断中=IN_DIAGNOSIS, 已诊断=COMPLETED,
  已打印=PRINTED, 已取消=CANCELLED). The registration desk's catalog 1031 six chips are the
  OTHER surface's vocabulary and stay untouched there;
- the query zone: ONE always-visible white section mirroring the registration wide band's
  CURRENT grammar (the 2026-12-01 rulings, post-us-order-query-extend-2 — this page rides
  the live idiom, never a snapshot of it): ONE RCP-style responsive field grid
  (`repeat(auto-fill, minmax(380px, 1fr))`) where the fields, the extras AND the
  查询/重置 action cell share the grid — the action cell rides the grid flow AFTER the
  extras (the registration DOM order: the collapsed default puts it in the next free
  slot after the six fields, the expanded state puts it last), the DEFAULT view carries
  the band's six key fields with the DIAGNOSTIC day query leading
  (检查时间 · 检查室 · 检查号 · 患者姓名 · 就诊卡号 · 患者来源 — the 2026-12-02
  exam-time ruling: the 检查时间 pair owns the band's default, unlike the registration
  desk whose 登记时间 leads) with 我的查询 riding the
  grid's action cell (the live idiom both station pages
  share), and the extras ride the restored
  更多条件 toggle collapsed by default (登记时间 · 检查项目 · 报告时间 · 报告医生 ·
  申请时间 · 申请医生 · 申请科室 — the registration band's relative extras order with
  the demoted 登记时间 pair at the HEAD riding EMPTY and 检查项目 in registration's slot
  right after the time pair — the stale worklist-only tail placement is retired, the
  report pair's truthful-empty semantics included; every range pair carries the
  今天/昨天/近7天/近30天 preset group); 检查室/患者来源 are the IN-set multi-selects (arrays on the wire, empty =
  不过滤); the 我的查询 rides the shared search-filters API with page key `us/worklist` and
  its saved payload reproduces the band window (all four range pairs INCLUDED here — the
  band owns the page's day query, unlike the registration desk whose datenav owns it).

The wide table SHALL render the worklist columns 患者信息 (two-line patient cell, the
established wide-table anatomy) / 检查项目 / 检查号 / 检查室 / 来源 / 登记时间 / 诊断医生 /
状态 with a sticky header, a pinned-right ops column and the row hover fill. Each row's
first cell carries the 3px left stripe riding the dict-1032 tag hue of the row's report
status (the registration wide stripe grammar; CANCELLED rows render the diagonal hatch with
the row dimmed — the card stripe grammar). The visit source renders the outlined RCP
`.common-tag` port
(colored text with the matching currentcolor border, transparent fill, 20px tall, the
table's own scale — the 2026-12-01 registration pick, never shrunk; 门诊/体检 ride the
RCP dict colors, 住院/急诊 the semantic tokens, unmapped sources fall back to plain
tertiary text) at the patient cell's line 2 AND the 来源 column, and the line-2 急 chip
keeps its Tooltip. The ops
column SHALL render ICON-ONLY actions (the `ConsoleAction` chrome: glyph + Tooltip, never a
text label): the 诊断 action navigates to `/us/diagnosis?orderId={id}` (the diagnosis
workbench placeholder route — this change registers the placeholder as an inline stub, the
workbench change replaces it); verbs whose domains are not yet built (报告预览/打印、解锁、
呼叫) SHALL NOT render as dead buttons on the wire — they re-enter with the report-kernel
and queue proposals per the prototype's placement record. The page SHALL NOT expose
actions or filters without a live backend contract; the pending six query fields and any
report-domain affordance stay out of scope here.

The page SHALL default to the 今日 检查时间 range with the 待诊断 chip active (the diagnostic
surface's entry state — the merged chip covers both not-yet-scanned and scanned-not-reported
orders, the EIS US worklist semantics; the diagnostic day query IS exam-time — the
2026-12-02 ruling superseding the create-time mirror for THIS page while the registration
desk keeps create-time: the queue is organized by exam day, the anchor
`COALESCE(booking_time, create_time)` catching today's walk-ins AND today's scheduled
pre-registrations — so the 检查时间 pair owns the today default and clears to an honest
不过滤, the 登记时间 pair rides EMPTY in the extras;
wider scopes ride the chips, the extras toggle and the saved queries). Pagination SHALL ride
the shared `ConsolePagination`. The page SHALL gate affordances behind the same `us:order:*`
perms as the registration surface and SHALL follow the workstation viewport conventions (the
page body scrolls inside its cards).

#### Scenario: Worklist opens on today's pending queue

<!-- vocabulary superseded in place by the 2026-12-02 ruling: the page's chips ride catalog
     1032 报告状态 now; the retired shape (six dict-1031 order chips, REGISTERED default)
     survives only in this comment for history. The day anchor flipped to 检查时间 by
     us-worklist-exam-time-default-web (2026-12-02). -->

- **WHEN** a user holding `us:order:list` opens `us/worklist` fresh
- **THEN** the page queries the today 检查时间 range (the anchor pair
  `applyTimeStart`/`applyTimeEnd` bounding the COALESCE(booking_time, create_time) day)
  with the 待诊断 chip active — the status
  IN-filter carrying the merged chip's token union `REGISTERED` + `IN_EXAM` — and the chips
  row shows the five report statuses (1032 labels/colors) with the meter counts; the
  登记时间 pair rides EMPTY (不过滤) until the operator sets it in the extras

#### Scenario: Diagnosis action navigates to the workbench placeholder

- **WHEN** the user clicks the row's 诊断 icon action
- **THEN** the app navigates to `/us/diagnosis?orderId={id}` (no list mutation, no lock
  change), and the placeholder route renders the build-in-progress stub

#### Scenario: Status chips filter the list

<!-- merged-chip mechanics added by the 2026-12-02 ruling: each chip expands to its token
     set; the retired shape (one chip = one enum token) survives only in this comment -->

- **WHEN** the user toggles chips (e.g. adds 诊断中 onto the default 待诊断)
- **THEN** the table refetches with the status IN-filter = the union of the active chips'
  token sets (待诊断 ⇒ `REGISTERED` + `IN_EXAM`; 诊断中 ⇒ `IN_DIAGNOSIS`) and the counts
  reflect the current query scope

#### Scenario: The per-chip meter aggregates member tokens

- **WHEN** the meter renders the chips' counts from the per-token `/orders/status-counts`
  payload
- **THEN** each chip's count is the sum of its member-token counts (待诊断 =
  REGISTERED + IN_EXAM; every other chip = its single token) — the endpoint's per-token
  zero-filled shape is consumed unchanged

#### Scenario: Menu wiring

- **WHEN** the seeded 诊断列表 C page is granted to a role (the V58 seed grants admin)
- **THEN** the promoted station bar shows 诊断列表 under the US workstation chip and the
  click navigates to `us/worklist`; a role without the grant sees neither the menu item
  nor the route content
