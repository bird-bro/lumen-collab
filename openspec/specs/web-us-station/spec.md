# web-us-station Specification

## Purpose

Defines the US workstation registration UI: the 登记 page mounted under the US workstation
W node (component key `us/registration/index`), the patient resolution-chain flow with the
shared PatientDemographicsForm component, the order form (US-modality items + the pregnancy
extension) and state actions, and the order list. Every request goes through the real
`/api/v1/us/**` backend; `us:order:*` perms gate the affordances.

## Requirements

<!-- synced from: web-us-station-redesign 2026-11-24 -->

<!-- synced from: us-nav-calendar-day-counts 2026-11-26 -->

### Requirement: Registration Page Shell

The US workstation SHALL keep the 登记 page at route `us/registration` (component key
`us/registration/index`), reachable when the US workstation W node is activated and the user
holds `us:order:list`; page affordances SHALL gate on `us:order:{create,update,cancel}` and
hide without them. The page SHALL follow the workstation visual conventions already
established by the console shell kit, and SHALL render as the TWO-STATE workbench (拍板
01-B, the prototype's 壹 section): an edge toggle switches between the COMPACT state (the
392px 今日登记单 rail beside the registration workbench form) and the WIDE-LIST query state
(the full-width table with the wide query row). The registration drawer retires. The
compact state's date navigation (‹ date ›) opens a compact month popover (the 2026-11-26
in-session addition): month nav, day cells with the today ring and the selected fill —
and each day cell SHALL carry the day's registration count as a small badge (count > 0
renders the number in the primary tint under the day number; days without orders carry
no badge). The counts aggregate CLIENT-SIDE over the existing per-date page read
(parallel prefetch of the displayed month's days, `pageSize: 1`, reading the `total` —
the dedicated day-level range endpoint stays a future optimization, the booking-dialog
deferral precedent); a refetch runs when the displayed month changes and the badge
never blocks the day pick.

#### Scenario: Page renders under the activated US workstation

- **WHEN** the user activates the US workstation W node and holds `us:order:list`
- **THEN** the sidebar offers 登记 and the route renders the compact workbench state
  against the real `/api/v1/us/**` backend

#### Scenario: Actions hide without perms

- **WHEN** the user lacks `us:order:create`
- **THEN** the 提交登记 affordance is hidden and no order form accepts a submit

#### Scenario: The edge toggle switches the two states

- **WHEN** the operator toggles the workbench edge
- **THEN** the page switches between the compact state (rail + form) and the wide-list
  state (full-width table + query row) — one route, no navigation loss

#### Scenario: The datenav popover calendar carries per-day counts

- **WHEN** the operator opens the date popover and the displayed month's prefetch
  answers (any day carrying orders)
- **THEN** that day's cell shows the count badge in the primary tint under the day
  number; days with no orders carry no badge; picking a day still jumps the rail and
  closes the popover unchanged

### Requirement: Patient Resolution Flow

Order creation SHALL drive the patient resolution chain (patient decision #2) through the
us-side resolve passthrough from the workbench's TOP RESOLVE BAR (the prototype's single-row
解析条 above section 1): an `id_no` query that exactly matches fills the demographics;
a `card_no` query that soft-matches offers the 就诊人候选 dialog (the RCP card-style
candidates, the prototype's 贰 section) for selection; no match opens the demographics form
for a new archive. The 急诊占位 switch is RETIRED (拍板: server judges by name=null) — an
emergency order with an empty name is the placeholder archive, judged server-side. The
chosen or created identity rides the order create body; the flow SHALL NOT write patient
data outside the us endpoints.

#### Scenario: Exact id_no match fills demographics

- **WHEN** the operator queries an `id_no` that exactly matches a live archive
- **THEN** the demographics section fills from the archive and the order links that identity
  on submit

#### Scenario: Soft-match candidates offer selection

- **WHEN** the query soft-matches by name+phone / name+gender+birth
- **THEN** the 就诊人候选 dialog renders the RCP-style candidate cards and picking one fills
  the demographics for the order

#### Scenario: No match opens a new archive with placeholder path

- **WHEN** the resolution returns no candidate
- **THEN** the demographics form accepts a new archive (the emergency placeholder rides the
  empty-name rule — no client switch)

<!-- synced from: us-order-exam-room-web 2026-11-26 -->

### Requirement: Order Form and Actions

<!-- synced from: number-rule-modality-scope 2026-11-23 (item modality token rides the create payload) -->
The order form SHALL be the three-section EIS workbench (拍板 05-A, the prototype's form
density: label 72px right-aligned, three columns, 9px row rhythm): 1 患者信息 (the 3×3 grid
with the ruled merged cells — 证件/身高体重/住院床号/妊娠 merge, 性别/年龄 do not), 2 请检
信息 (the 急诊 switch in the SECTION TITLE row, the pregnancy cell gender-conditional with
未孕/未知 disabling the weeks, the 预登记时间 picker, 临床诊断 riding ext.note), 3 检查信息
(the common-item chips + the picked list + the 添加项目 dialog over the setting catalog).
Section 3 SHALL additionally open with the REQUIRED 检查室 Select as the left column's
top row (user ruling 2026-11-26: 现场单检查室必选，默认上次房间): one line above the
picked-items table at the standard control height, options loaded from the station
rooms read (`GET /api/v1/us/rooms`, station-scoped server-side — the web never passes
org/dep ids), defaulting to the workstation's last choice (localStorage `us-last-room`,
shared with the booking dialog's picker) and persisting the choice back on every
successful submit. Submission without a room SHALL be refused client-side
(检查室不能为空) — the server's own refusal surfaces verbatim as well. The form SHALL
collect 检查项目 from the setting catalog (US-modality items), the US
extension block (妊娠状态/孕周/备注), the 急诊 flag, and the 检查室, then submit the create body and
surface the returned accession on success — SUBMIT REGISTERS for BOTH kinds (拍板 02-B;
预约=预登记, user ruling 2026-11-24): a null 预登记时间 creates a REGISTERED 现场单
immediately; a picked future time posts `bookingTime` (yyyy-MM-dd HH:mm:ss) and the order
ALSO enters 已登记 (REGISTERED) carrying the 预约 category — there is NO arrival
confirmation step, the patient goes straight into the exam. The backend's four A0400
refusals (该时段已满 / 不在开台时间窗内 / 预登记时间不能早于当前时间 / 该检查类型未开通预登记)
surface VERBATIM near the picker. Each selected 项目 SHALL ride its modality token (the
setting catalog's dict-1024 value) in its item reference so the backend resolves the
modality-scoped number rule. The order list SHALL offer 取消 on live orders — 取消 requires
a reason input with confirmation — and SHALL surface state-machine refusals from the backend
verbatim without altering the row; NO 登记 action exists (the arrival confirmation is
retired with the two-stage model).

#### Scenario: Create posts identity, items, and extension

- **WHEN** the operator submits a valid create body with a resolved identity, US items, and
  the pregnancy extension
- **THEN** the workbench posts to the us create endpoint, resets the form on success, and
  the refreshed list shows the issued accession and the derived state tag

#### Scenario: The room is required and rides the payload

<!-- added by us-order-exam-room: the 2026-11-26 检查室 ruling -->

- **WHEN** the operator submits without picking a 检查室
- **THEN** the submit is refused client-side with 检查室不能为空 and nothing posts
- **WHEN** the operator submits with a picked room
- **THEN** the payload carries `roomId` and the workstation's last choice is persisted
  (the next fresh form pre-selects it)

#### Scenario: Pre-registration time posts the slot anchor

- **WHEN** the operator picks a future 预登记时间 and submits
- **THEN** the payload carries `bookingTime` and the refreshed row lands 已登记 (REGISTERED)
  with the 预约 category tag (预登记=已登记)
- **WHEN** the backend refuses the slot (full / outside windows / past / unconfigured)
- **THEN** the refusal renders verbatim near the picker and nothing persists

#### Scenario: Item modality rides the create payload

- **WHEN** the operator picks a 项目 from the setting catalog and submits the create body
- **THEN** each item reference in the payload carries that 项目's modality token as returned
  by the catalog

#### Scenario: 登记 transitions the order

<!-- scenario superseded in place by the 2026-11-24 ruling 预约=预登记: the arrival
confirmation is retired; the scenario pins its absence -->

- **WHEN** the operator looks for a 登记 (arrival-confirmation) action on any live row
- **THEN** none exists — 预登记 rows enter 已登记 at creation and need no confirmation
- **AND** the only row actions on live orders are 取消 (with reason + confirmation)

#### Scenario: Cancel requires a reason and confirmation

- **WHEN** the operator cancels a live order
- **THEN** a confirmation step with a reason input runs first and the row lands in the cancel
  state

#### Scenario: Illegal transition surfaces verbatim

- **WHEN** a transition the backend state machine forbids is attempted
- **THEN** the backend refusal message renders verbatim and the row is unchanged

<!-- synced from: us-rail-card-v2 2026-11-27 (supersedes the us-order-exam-room-web
     2026-11-26 sync): the compact card carries the v2 anatomy (variant A, user pick
     2026-11-26); the retired compact-card facts — the four-row meta-line room carriage
     and the 预登记时间 wide reading — leave the spec, and the 类别 chip leaves the card
     while staying server-stamped on `registrationType` in the wide table -->

<!-- synced from: us-order-query-extend-2 2026-12-01 -->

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
us-order-registrar-column; an unresolvable registrar renders the em dash — SUPERSEDED
2026-12-03: 检查医生 ≠ 登记操作人, the UI renders the cell BLANK, the wire field stays
until the exam-performer domain lands its source
<!-- synced from: us-worklist-ops-columns-web acceptance 2026-12-03 -->) and the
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
  dash — SUPERSEDED 2026-12-03: 检查医生 ≠ 登记操作人, the cell renders BLANK, the
  registrarName wire field stays but the display consumption is suspended until the
  exam-performer domain lands its source
  <!-- synced from: us-worklist-ops-columns-web acceptance 2026-12-03 -->) plus 报告医生 / 报告时间 rendering "—" until the report workflow proposal lands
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

### Requirement: Card Rail Anchor Semantics

The compact card's time anchor SHALL always read as the 检查时间 — the pre-registration
slot value (`bookingTime`) for 预约单, and the registration moment for 现场单 (a
same-day walk-in is examined at registration, so the moment stands in — and for a
walk-in the registration moment IS the row's `create_time` instant) — and SHALL never
present `create_time` as a booked slot's exam time or as audit metadata on the card
(the wide table's 创建时间 column keeps the audit value).

#### Scenario: The anchor never shows the audit clock

- **WHEN** a compact card renders its time anchor for either entry category
- **THEN** the value shown is the slot datetime for a pre-registration and the
  registration moment (当天 + 时分) for a walk-in, both formatted as the full 年月日时分
- **AND** the raw `create_time` clock appears as audit metadata only in the wide
  table's 创建时间 column; on the compact card `create_time` surfaces only as the
  walk-in's registration-moment anchor, never labeled as a creation/audit time

### Requirement: Apply Origin Fields

Section 2 请检信息 SHALL carry three text inputs recording the HIS application
origin — 申请科室, 申请医生, and 申请时间 (the department, doctor, and moment that
opened the 检查申请单 in HIS). The three SHALL submit inside the create body's `ext`
block as optional strings (`applyDept` / `applyDoctor` / `applyTime`, blank allowed)
and SHALL NOT be coupled to lumen org/user/dict vocabularies (HIS identities are
external). The workbench SHALL NOT render them on the list rows in this change.

#### Scenario: The origin trio submits with the ext block

- **WHEN** the operator fills 申请科室 / 申请医生 / 申请时间 and submits the order
- **THEN** the create body's ext carries the three values verbatim (applyTime as the
  raw `yyyy-MM-dd HH:mm:ss` text entered)
- **AND** the ext contract reserves applyDeptId / applyDoctorId as optional anchors
  that the v1 UI does not send (they stay null until an HIS feed or a picker surfaces them)

#### Scenario: Blank origin fields submit as nulls

- **WHEN** the operator leaves the trio blank
- **THEN** the ext block carries nulls for the three fields and the order registers
  normally (the origin is optional)

<!-- synced from: us-order-exam-room-web 2026-11-26 -->

### Requirement: Booking Slot Dialog

The 预约时间 cell SHALL collapse the inline date picker + slot select into ONE
trigger (calendar icon + summary text, `aria-label="选择预约时段"`) that opens the
选择预约时段 dialog (`role="dialog"`; the UI authority is
docs/prototypes/us-booking-slot-dialog.html). The dialog SHALL open on TOMORROW with
the mini month calendar ALWAYS VISIBLE (no popover; the 2026-11-24 mid-apply ruling)
and bound the booking date domain to tomorrow onward (D+1): today and earlier SHALL
NOT be selectable (today = register in place = walk-in), and the calendar SHALL gray
today with the 即到即检 note. Each selectable day SHALL carry a day-level remaining
badge (余 N; 满 when the day's configured grid is fully booked) aggregated
CLIENT-SIDE over the existing per-date slot-options read (parallel prefetch of the
displayed month's future days; unconfigured or failed days simply carry no badge - a
dedicated day-level range endpoint stays a future optimization). The slot grid SHALL
group
by 上午/下午 and render each slot as a card with the `HH:mm–HH:mm` range, a
segmented capacity meter (1 cell = 1 号; capacity > 10 degrades to a progress bar)
and the remaining count; a full slot (booked = capacity) SHALL render grayed and
disabled with 已满, and a slot with exactly 1 remaining SHALL carry the tight
(仅剩 1 号) emphasis. A summary line SHALL total the day's 剩余/总号. The dialog
footer SHALL carry the REQUIRED 检查室 Select left of 取消/确定 (user ruling
2026-11-26: 预登记的检查室在预约时选定): the options load from the same station rooms
read, the choice defaults to the workstation's last choice (localStorage
`us-last-room`, shared with the section-3 picker), and 确定 stays disabled until BOTH
a slot and a room are picked; the confirmed room rides the create body's `roomId`
with the slot pair. 确定 SHALL
write the date+slot pair (bookingTime = `<date> <START>:00`, date ≥ tomorrow);
clearing a picked booking via the trigger's 清除预约时段 affordance (or closing
without confirming a selection) SHALL submit a null bookingTime (walk-in unchanged —
the room choice itself is NEVER cleared by clearing the booking; the walk-in path
requires its own room pick in section 3). An unconfigured modality (`configured=false`) or a failed lookup SHALL disable the
trigger (未开通预约) without blocking walk-ins. The submit value SHALL remain the
slot START `HH:mm` (the bookingTime composition is unchanged).

#### Scenario: The dialog opens on tomorrow with the grouped grid

- **WHEN** the operator clicks the 预约 trigger
- **THEN** the dialog opens with the calendar visible (tomorrow highlighted, today
  grayed/disabled) and the configured slots grouped 上午/下午, each card showing its
  range, capacity meter and remaining count
- **AND** the calendar's selectable days carry the day-level remaining badges for
  the displayed month

#### Scenario: The full slot is grayed and the tight slot emphasized

- **WHEN** the slot-options read answers a grid where one slot's booked equals its
  capacity and another has exactly 1 remaining
- **THEN** the full slot renders grayed/disabled with 已满 and cannot be picked
- **AND** the 1-remaining slot renders the 仅剩 1 号 tight emphasis

#### Scenario: Confirming a slot writes the date+slot pair

- **WHEN** the operator picks a slot and confirms
- **THEN** the trigger summary shows the picked 周X MM-DD HH:mm–HH:mm
- **AND** submitting composes bookingTime as `<picked-date> <START>:00` with the
  picked date ≥ tomorrow

#### Scenario: Confirm requires slot AND room

<!-- added by us-order-exam-room: the 2026-11-26 booking-room ruling -->

- **WHEN** the operator picks a slot but no 检查室 (and no last-choice default
  applies)
- **THEN** 确定 stays disabled until a room is picked
- **WHEN** the operator confirms with both picked
- **THEN** the pending booking carries the room and the create posts `bookingTime`
  together with `roomId`

#### Scenario: Blank or cleared keeps the walk-in path

- **WHEN** the operator closes without confirming a selection, or clears a picked
  booking via the trigger's 清除预约时段 affordance
- **THEN** submitting composes a null bookingTime and the order registers in place
- **AND** the walk-in submission still requires the section-3 检查室 pick (clearing
  the booking never clears the room choice)

#### Scenario: Unconfigured or failed lookup degrades without blocking

- **WHEN** the slot-options fetch fails or answers configured=false
- **THEN** the trigger renders disabled (未开通预约) and the walk-in path still works

### Requirement: Registration Workbench Dict-Resolved Vocabularies

The US registration workbench SHALL resolve its five vocabularies from the dict system through
the id-anchored session-cached lookup (`dictItemsById`): 性别 from catalog 1004 (stored token =
the dict numeric code), 证件类型 from catalog 1006, 患者来源 from catalog 1023, 妊娠状态 from
catalog 1002 (stored token = the dict value text for the three string fields), and the status
labels + colors from catalog 1031 「登记单状态」 (a LABEL/COLOR-ONLY vocabulary — the stored
status token stays the backend enum name, bridged by the recorded enum-name→code contract;
the bridge's 中文 labels and the neutral tint are the contract's failure fallback, not a
hard-coded option set; the `tag` color token maps through the design-token hue map). The page SHALL NOT
carry hard-coded option constants for these vocabularies. The wide-list 患者类型 filter SHALL
ride the same 患者来源 catalog. A failed dict fetch SHALL degrade to an empty option set with
one error message and never block the workbench — EXCEPT the catalog-1031 status labels, whose
failure SHALL degrade to the bridge's fallback labels (the desk meter must survive a dict
outage) with the same one error message.

#### Scenario: Form selects render dict-driven options

- **WHEN** the workbench mounts and the dict lookups succeed
- **THEN** the gender radios render the catalog-1004 labels with the dict codes as values
- **AND** the 证件类型 / 患者来源 / 妊娠状态 selects render the catalog value texts
  as both option value and label
- **AND** the wide-list 患者类型 filter offers the 患者来源 catalog values

#### Scenario: Pregnancy cell conditions on the dict female code

- **WHEN** the gender value equals the dict female code (100402)
- **THEN** the 妊娠 cell renders; any other code or an unset gender keeps it hidden
- **AND** the 孕周 input disables while 妊娠状态 is 未孕 or 未知

#### Scenario: Status chips resolve labels from catalog 1031

- **WHEN** the workbench resolves its status labels through catalog 1031
- **THEN** the chips and the state tags render the catalog's value texts AND the
  catalog's `tag` color tokens (through the design-token hue map) in dict `sort`
  order over the six machine statuses, anchored by the recorded enum-name→code bridge
- **AND** the stored/wire status token remains the enum name (the dict is the label
  and color authority only)

#### Scenario: Dict failure degrades without blocking

- **WHEN** a dict lookup fails
- **THEN** the page shows one error message and renders the affected control with
  no options (creation still possible without the optional fields)
- **AND** no hard-coded fallback option set reappears — EXCEPT the catalog-1031 status
  labels, which degrade to the bridge's fallback labels so the chips keep rendering
  the meter

### Requirement: Birth Date Field

The registration form SHALL offer an editable 出生日期 DatePicker in the
患者信息 section next to 年龄, with two-way conversion — picking a date
recomputes the age against today (under-14s as exact 岁/月/天; ages of 14 and
above collapse to the 岁 alone); editing 岁 re-derives the picker: a SET picker
re-pins its year only (month/day preserved), an EMPTY picker quick-fills the
full birth date as today minus the entered years. Future dates are disabled. A
matched identity backfills both the picker and the converted age fields.
Submission carries the date as `yyyy-MM-dd`. BOTH 出生日期 and 年龄
(岁 or 月 or 天) are required.

#### Scenario: Birth date and age convert both ways

- **WHEN** the operator picks a birth date
- **THEN** the age inputs recompute exactly against today
- **WHEN** the picked age is under 14 years
- **THEN** the 岁/月/天 inputs carry the exact detail
- **WHEN** the picked age is 14 years or more
- **THEN** only the 岁 input fills and 月/天 stay empty
- **WHEN** the operator edits the 岁 value while a birth date is set
- **THEN** the picker re-pins its year to match while month/day are preserved
- **WHEN** the operator enters a 岁 while the picker is empty
- **THEN** the picker fills with today's date shifted back the entered years

#### Scenario: Matched identity backfills birth date and age

- **WHEN** the resolution flow matches an identity carrying `birthDate`
- **THEN** the form fills the picker with that date and the age inputs with
  the converted values (the same granularity rule applies)

#### Scenario: Create posts the birth date

- **WHEN** the form submits with a birth date set
- **THEN** the create body carries it as `yyyy-MM-dd`
- **AND** a submit with the birth date missing is refused client-side — the
  required rule fires (in practice behind the age rule: clearing the picker
  also wipes its derived age)

#### Scenario: Future birth dates are refused

- **WHEN** the picker renders
- **THEN** dates after today are disabled and cannot be committed

### Requirement: Registration Order Edit Mode

The registration workbench SHALL open an EDIT state for a `REGISTERED` order — the
right-hand workbench form re-entering prefilled, NEVER a dialog: the compact card's
head tail and the wide table's ops column SHALL gain 修改 (the edit glyph, gated
`us:order:update`, rendered beside the existing 取消 cancel glyph ONLY on
`REGISTERED` rows; non-live rows keep their current empty/existing tails), and the
wide state's 修改 SHALL switch back to the compact state before entering the edit.
The resolve bar SHALL yield to the EDIT BANNER: the order identity summary (accession
+ name + gender·age + source), the status chip, the category chip, the 急诊 switch
KEPT on the banner's right edge (its create-mode home, alarm-red styling), and the
退出修改 exit. Section 1 患者信息 SHALL render LOCKED (grey spine + read-only value
boxes over the real field set) with a lock note carrying 「患者信息有误？去修正档案
→」 — the entry to the patient-archive-correction page is INERT until that proposal
lands its route (the note explains: archive corrections propagate back through the
patient outbox snapshot refresh; the order PUT never writes identity). Sections 2/3
SHALL be the create form prefilled from the order (items with modality tokens, room,
booking time, emergency flag, ext block) with the established chrome unchanged
(竖排书脊 / 先室后时段 room+booking row / split picker + seek row + dashed 添加项目 /
bottom summary dock / 常用项目 rail). Submitting SHALL post `PUT /api/v1/us/orders/{id}`
via a new `amendOrder` client function (additive in `src/api/us-orders.ts`, the
identity-less amend body) and SHALL surface backend refusals VERBATIM near their
fields (the slot family near the booking trigger, 检查室不能为空/检查室不存在或未启用
near the room select, 仅已登记状态可修改 as a stale-state message without altering
the row); 恢复原值 SHALL reset the editable sections to the loaded order's values;
success SHALL exit the edit state, reset the workbench to create mode, and refresh
the list (the row then shows the re-derived category and current facts). An info
hint band SHALL sit pinned above the foot (the EDIT-MODE addition — the create form
keeps its removed-hint posture): slot re-validation, 清约转现场 / 补约转预约,
检查号不因改单变化, item changes rewrite immediately.

#### Scenario: The 修改 entries open the edit state

- **WHEN** the operator clicks 修改 on a `REGISTERED` card (compact state) or wide
  row (the page switches to compact first)
- **THEN** the workbench enters the edit state: the edit banner replaces the resolve
  bar (identity summary + status chip + category chip + 急诊 switch right edge +
  退出修改), section 1 renders locked grey, sections 2/3 render prefilled from the
  order
- **WHEN** the operator looks for 修改 on a 检查中/诊断中/已完成/已打印/已取消 row
- **THEN** none renders — only 取消 on the still-live states, per the status gate

#### Scenario: The edit banner flips the category chip live

- **WHEN** the operator clears the booking via the slot trigger's × affordance (or
  restores one via the trigger + dialog)
- **THEN** the banner's category chip flips 预约单↔现场单 immediately (the
  server re-derives on save — the chip is the operator's preview), and the hint band
  explains the conversion

#### Scenario: The patient section is locked with the archive entry

- **WHEN** the edit state renders section 1
- **THEN** every patient field renders read-only (grey value boxes, no inputs), the
  lock note carries the 修正档案 entry link, and clicking it surfaces the pending
  archive-page message (the route arrives with the patient-archive-correction
  proposal) — no identity field is editable and no identity key rides the PUT body

#### Scenario: Submit posts the amendment and refusals land near their fields

- **WHEN** the operator submits a valid amendment
- **THEN** the PUT body carries items-with-tokens, roomId, bookingTime (nullable),
  emgFlag, and the ext block IN FULL (never omitted — the server treats an absent
  block as no-op) — and nothing else
- **WHEN** the backend refuses (该时段已满 / 不在开台时间窗内 / 预登记时间不能早于
  当前时间 / 该检查类型未开通预登记 / 检查室不能为空 / 检查室不存在或未启用 /
  检查项目不能为空 / 仅已登记状态可修改)
- **THEN** the refusal message renders verbatim near its field and the form keeps
  the edit state
- **WHEN** the PUT succeeds
- **THEN** the edit state exits, the workbench resets to create mode, the list
  refreshes, and the amended row shows the re-derived category and current facts

#### Scenario: 恢复原值 and 退出修改

- **WHEN** the operator clicks 恢复原值
- **THEN** the editable sections reset to the loaded order's values (the edit state
  stays open)
- **WHEN** the operator clicks 退出修改
- **THEN** the edit state closes without posting and the workbench returns to create
  mode

#### Scenario: Perms gate the affordances

- **WHEN** the user lacks `us:order:update`
- **THEN** no 修改 entry renders anywhere and the edit state is unreachable

<!-- synced from: us-rail-chip-bounded-width 2026-11-30 -->

### Requirement: Compact Rail Width Bounds

The compact state's rail SHALL size itself between chip-derived bounds: the MINIMUM width
SHALL be 400px — the width at which the six status chips wrap as exactly three per row over
two rows (3-digit counts reserved) — and the MAXIMUM width SHALL follow the viewport: below
a 1920px-wide viewport the cap stays 480px (the legacy bound), at 1920px or wider the cap
widens to 780px — the width that keeps all six chips on ONE line — so the registration bench
keeps the reclaimed width and its 3-column controls stop over-stretching. The cap SHALL
track the viewport live through a media-query change listener (no reload needed), and the
WIDE-LIST state SHALL stay exempt (full-width flex, no min/max). The chip geometry itself
(16px three-char labels, the checkbox glyph, the monospace count) is unchanged.

#### Scenario: The rail caps at the chip line width on a large monitor

- **WHEN** the viewport matches `(min-width: 1920px)` and the page renders the compact state
- **THEN** the rail card's max-width is 780 (all six chips fit one line) and its min-width is 400

#### Scenario: The rail keeps the legacy cap on narrower viewports

- **WHEN** the viewport does not match `(min-width: 1920px)` and the page renders the compact state
- **THEN** the rail card's max-width is 480 and its min-width is 400 (the chips may wrap freely)

#### Scenario: The cap follows a live viewport change

- **WHEN** the window crosses the 1920px boundary while the compact state is showing
- **THEN** the rail card's max-width flips between 480 and 780 without a reload and the
  min-width stays 400

<!-- synced from: us-worklist-web 2026-12-01 -->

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

### Requirement: Worklist Ops Column Actions

The `/us/worklist` ops column SHALL render the RCP diagnose grammar (2026-12-02 user
ruling; refines the Worklist Page requirement's ops paragraph — for the named verbs the
render+hint ruling SUPERSEDES the dead-verb default): the visible pair 诊断 (the RCP
report-document glyph mirror) + 影像, plus the 更多 trigger opening a click Popover
hosting the collapsed 申请单 + 下载影像, each action icon-only (glyph + Tooltip) — the
ops column widens 76 → 120 for the three glyphs.

#### Scenario: The ops column renders the RCP trio

- **WHEN** a row renders
- **THEN** the ops cell carries 诊断 / 影像 / 更多 as icon-only tooltip'd glyphs, and
  the 更多 popover lists 申请单 and 下载影像 (icon+tooltip rows, RCP order — 申请单
  first)
- **AND** the 诊断 glyph is the report-document mirror (the enter-arrow supersession,
  user ruling 2026-12-02)

#### Scenario: Unbuilt image-domain actions hint instead of dead-ending

- **WHEN** the user clicks 影像 or 下载影像
- **THEN** the page shows an informational message that the image domain opens with its
  future proposal — no navigation, no list mutation, no fabricated success

#### Scenario: 申请单 opens the read-only row-facts modal

- **WHEN** the user clicks the popover's 申请单 action
- **THEN** a read-only modal renders the row's facts: 申请科室/申请医生/申请时间 + the
  patient identity + 检查项目 + 检查号 + 检查室/检查时间 + 临床诊断, absent values
  rendering blank (no filler), and closing returns to the list untouched

### Requirement: Wide Table Type and Body Columns

Both station wide tables (`us/registration` wide state, `us/worklist`) SHALL render
检查类型 (100, the centered family) → 检查部位 (120, left, secondary ink) after
检查时间 and BEFORE 检查项目 (the RCP column order, user ask 2026-12-02), reading the
backend-projected `examType`/`examBody` row fields verbatim — the frontend NEVER joins
the item catalog (no catalog read, no dict read; the token renders as-is).

#### Scenario: The columns ride the projection

- **WHEN** a row carries non-null projected values
- **THEN** 检查类型 renders the aggregate string centered and 检查部位 renders it
  left-aligned in secondary ink, multi-item 「、」 aggregates shown verbatim
- **AND** a null projection renders a blank cell (never a fabricated type or a dash
  filler), and the column-settings popovers offer the two new keys with the pinned
  order preserved

### Requirement: Apply Doctor and Dept Merged Column

Both station wide tables SHALL merge 申请医生 + 申请科室 into ONE column labeled
申请医生/科室 (160) — the 就诊卡号/住院号 merged-column grammar: line 1 the doctor
(default ink, ellipsis+title), line 2 the department (16px tertiary) — retiring the two
single-value columns; the row tail reads 申请时间(200) → 申请医生/科室(160).

#### Scenario: The merged column renders both facts on two lines

- **WHEN** a row carries apply doctor and/or department values
- **THEN** the cell renders the doctor on line 1 and the department on line 2 (each
  line absent when its value is absent), and the column-settings model carries the
  merged column under ONE key with the old pair's keys retired
- **AND** the column-preference storage keys BUMP (`us-registration.columns.v2` → `v3`,
  `us-worklist.columns.v1` → `v2`) — stored records degrade to the new defaults
  without a manual reset

### Requirement: Diagnosis Page Shell

The US station SHALL provide the 诊断页 report-writing workbench at a queue-card-driven
route (`/us/report/:orderId`), an整页锁视口 surface (2026-11-25 ruling — page scroll is
absorbed into cards) laid out as: left = the full diagnosis queue rail, center = the report
paper, right = the template/image panel, and — at the page's FAR RIGHT edge — the side
icon rail (RCP report-page side-list 同构, user ruling #14: 偶发查阅靠边，弹层面板盖辅助栏
不盖书写纸面). Column gaps and the tool strip follow the 4px spacing rhythm (ruling #17).
A change of the route's `orderId` SHALL remount the workbench so its order-scoped report
state is reset before the next instance is loaded.

#### Scenario: Entering from a queue card opens the locked workbench

- **WHEN** the operator clicks a 待诊断 queue card
- **THEN** the page routes to the report workbench, calls enter (acquiring the lock), and
  renders the three-column shell plus the far-right icon rail with no page-level scroll

#### Scenario: A foreign lock renders the frosted mask

- **WHEN** enter responds with the lock-conflict error (another operator holds the report)
- **THEN** the workbench renders the frosted-glass mask over the whole surface with the
  lock owner identity and the acquisition moment, and the only way out is the exit control

#### Scenario: Switching orders replaces report state

- **WHEN** the route changes from one report order to another through the queue rail
- **THEN** the workbench remounts instead of retaining the prior component instance
- **AND** the previous exam's report content, images, and status never remain visible as
  the next exam's report while the next enter request is pending or fails

### Requirement: Diagnosis Queue Rail

The diagnosis queue rail SHALL be the SAME shared rail component family as the
registration narrow card flow (us-ocard 同源, user ruling #13 — one extraction, registration
refactored as a byte-faithful consumer, this page consuming with swapped slots): the card
DOM anatomy (20px/500 name lead + 16px tertiary identity line + pregnancy suffix, hairline,
items line, 16px mono ids row with source tag + icon-prefixed 影像号/检查号, bottom time
band, 4px dict-hue stripe) stays identical, while the slots swap to: the 1032 report-status
chip set (待诊断 merged chip over REGISTERED+IN_EXAM), the 呼叫 action icon (占位 — the
叫号域 is out of scope), the 进入/诊断 timestamps, and the 我·锁定 badge on the held card.
The rail head carries the status chips + the quick search row = the OR quick-search box
(姓名/检查号/影像号) PLUS the 检查室 dropdown (Station Room Directory, default 全部检查室).

#### Scenario: Queue cards render with report-status slots

- **WHEN** the diagnosis queue loads
- **THEN** cards render the shared anatomy with the 1032 chip set and statuses
  (待诊断/诊断中/已诊断/已打印/已取消), the held card carries 我·锁定, and the quick
  search row shows the room dropdown beside the search box

### Requirement: Report Paper Three-Block Writing

The report paper SHALL present the report body as THREE blocks — 节 / 影像学所见 /
影像学意见 (user ruling #9 终态): measure sections render as standalone paragraphs led by
their bare section name (no 「节 N」 numbering, no block caption, no card chrome), each
followed by its measure rows; the findings text (影像学所见) and the impression
(影像学意见) are large free-text areas with the findings area TALLER than the impression
(260px vs 160px min-heights). The writing surface SHALL NOT add/remove/reorder sections —
sections ride the applied template (the add/delete/clear-section controls are
template-editor-only), and all prose outside measure rows lives in the findings area. The
paper drops the document-title row to save a line of height: the status chip floats inside
the patient strip's top-right alone (right 10 / top 8 — the 信息修改 entry lives in the
bench-top action bar as a labeled tile, never on the strip; us-report-edit-tile
2026-12-11) and the US watermark sits
inside the strip's bottom-right (right 10 / bottom 4). The patient strip rows read:
identity row (姓名 / 性别·年龄 / 影像号 / 检查号) → 检查室·设备 + 申请医生（科室 · 医生）
+ 临床诊断 on one row → 检查项目 alone on the last row.

#### Scenario: The paper renders the three blocks from the applied template

- **WHEN** a report with a sectioned template content opens
- **THEN** the paper shows one paragraph per template section (bare section-name lead +
  measure rows), the 影像学所见 textarea (min-height 260px), and the 影像学意见 textarea
  (min-height 160px), with no section add/delete controls anywhere on the paper

#### Scenario: Prose typed on the paper lands in findingsText

- **WHEN** the operator types into the 影像学所见 area and the autosave fires
- **THEN** the text persists to the content's findingsText field (not a pseudo-section)

### Requirement: Measure Input Control

Measure rows SHALL render one measure per grid cell in an auto-fill grid
(`minmax(300px, 1fr)` — two columns at paper width, more when wider), each cell = the
measure label cell + an InputNumber-style value control whose UNIT is a read-only suffix
INSIDE the control (from the template measure — never editable) with the stepper handlers
appearing on hover (AntD default idiom), and NO reference-range column on the writing
surface (normal v2 drives only the over-range state: the control turns red-bordered with a
red value when the server's over-range flag is set — flags never block save or submit).

#### Scenario: Measure rows flow two-per-row with unit suffixes

- **WHEN** a section carries four measures
- **THEN** the rows render two per grid row, each value control showing the unit suffix
  (e.g. mm) read-only inside, and a measure whose server flag marks over-range renders
  red-bordered with a red value while remaining editable

### Requirement: Capture Float Window

The image capture SHALL be a floating window (getUserMedia camera — EIS YmCamera 同款,
user ruling #3 终态 after the 固定取景区 rejection): draggable to avoid occlusion,
maximizable to 600×480 with window settings persisted to localStorage, and minimizable to
the hanging chip that hosts the pre-capture path (免锁旁路 — capture from the queue before
entering the page). On report-page entry, the window SHALL default open only for an
`IN_DIAGNOSIS` report; a `COMPLETED` or `PRINTED` report SHALL NOT auto-open it. The
browser SHALL remember the operator's last maximize/restore choice and apply it when the
window is subsequently opened. The capture action = the 采集影像 button carrying its
configurable shortcut badge (default F7) — the key is handled globally via document
keydown with debounce (EIS YmCamera mechanics: shortcutKey prop, debounce canvas grab).
The window SHALL also provide EIS-style start/stop recording for the same camera stream:
recording uses `MediaRecorder` WebM, shows elapsed time, blocks photo capture while active,
and hands the completed WebM to a page-level upload flow that first caches it in IndexedDB
and then uploads it with a client-generated idempotent `uploadId`.

#### Scenario: Diagnosis entry opens capture

- **WHEN** the operator enters a report whose instance status is `IN_DIAGNOSIS`
- **THEN** the capture floating window opens without an extra click
- **AND** its maximize/restore state follows the browser's remembered choice

#### Scenario: Completed entry stays closed

- **WHEN** the operator enters a report whose instance status is `COMPLETED` or `PRINTED`
- **THEN** the capture floating window remains closed
- **AND** the manual 采集 control can still open it

#### Scenario: Browser remembers maximize choice

- **WHEN** the operator maximizes the floating window and later opens the float window again
  in the same browser
- **THEN** it opens maximized
- **AND** after a later restore choice, subsequent openings open at the remembered normal
  box

#### Scenario: Maximized drag stays maximized and moves

- **WHEN** the operator drags the title bar of a maximized capture window
- **THEN** the window remains maximized at 600×480 and its anchor follows the pointer
- **AND** the remembered choice remains maximize

#### Scenario: F7 grabs a frame into the staging pool

- **WHEN** the capture window is open and the operator presses the configured key (F7)
- **THEN** a debounced frame grab stores the PNG into the staging pool and the strip
  preview and the panel count advance — without touching the report lock

#### Scenario: Minimized window keeps capturing from the queue

- **WHEN** the operator minimizes the capture window while on the diagnosis queue
- **THEN** the hanging chip stays visible, F7 keeps grabbing into the staging pool, and
  entering the report page merges the pool for pasting

#### Scenario: Stop recording uploads a WebM pool asset

- **WHEN** the operator stops an active recording
- **THEN** the completed WebM is cached for retry, uploads to the capture pool, and on success
  its cache row is removed while the video tab refreshes
- **AND** the file never triggers report paste

#### Scenario: A failed recording remains retryable

- **WHEN** the first recording upload fails because of a network or server error
- **THEN** the Blob remains in IndexedDB and the video tab shows a 待重传 tile
- **WHEN** the operator retries the tile
- **THEN** the page submits the same `uploadId` and, on success, removes the local cache row and
  refreshes the server pool

#### Scenario: Recording blocks photo capture

- **WHEN** a recording is active and the operator presses F7 or clicks 采集影像
- **THEN** no frame is grabbed while the recording remains active

#### Scenario: Video playback minimizes the capture window

- **WHEN** the operator opens a video preview while the capture float window is open
- **THEN** the capture window minimizes into the side 采集 control while the playback modal
  is open
- **AND** closing the video modal restores the capture window if it had been open before

### Requirement: Staging Pool and Paste

The image panel SHALL present the two-stage chain (ruling #4): the 报告贴图 group (pinned
images with number badges, drag-to-reorder grips) and the 采图临时池 group (staging thumbs
with paste affordances), with a video tab for recorded WebM assets. Double-click (or ＋)
pastes an image staging thumb into the report images; double-click on a pinned thumb unpins
it; dragging a pinned thumb reorders and renumbers instantly (the paper image strip mirrors
the same list — one data source, ruling #5). Video tiles SHALL be playable and deletable, pending local
recordings SHALL be retryable, but no video SHALL expose a paste affordance or enter the formal
image set, print layout, or PDF archive.

#### Scenario: Drag reorder renumbers both surfaces

- **WHEN** a operator drags the second pinned thumb ahead of the first in the panel
- **THEN** the panel numbers recompute 1..N immediately and the paper's image strip shows
  the same order from the same list state

#### Scenario: Pasting a staged frame promotes it to a numbered image

- **WHEN** the operator double-clicks an image staging thumb
- **THEN** the file becomes a pinned report image with the next numberNo and disappears
  from the pool group; unpinning returns it to the pool without deleting the file

#### Scenario: Video remains a pool-only asset

- **WHEN** the operator views or double-clicks a video tile
- **THEN** the panel opens playback or offers pool delete, and no paste call is made

### Requirement: Template Tree and Apply

The right panel's template tree (公共/个人 tabs, search, folder/leaf structure) SHALL list
US templates from the aggregated report-template endpoint and SHALL expand under
controlled rules (us-template-body-expand 2026-12-21 — replacing the latent
`defaultExpandAll` mount-time no-op): with the order's expand keys present the tree
opens exactly the anchored folders (with their ancestors and child folders); without
them it opens every top-level folder one level (user ruling 2026-12-21); searching
auto-expands the matching branches. The personal scope is never anchor-driven (no
anchors exist there). 套用 rebuilds the section area
from the template content AND backfills the 影像学所见/影像学意见 textareas from the
template's finding/impression pair — applied DIRECTLY (覆盖前确认 retired
2026-12-07: the writing surface owns the result; the confirm-dialog wording below is
paid-off sync debt). 预览 opens the template's content read-only.

#### Scenario: Applying a template rebuilds the section area and backfills the pair after confirm

*Deprecated 2026-12-21 — superseded by the 「Applying a template rebuilds the section
area and backfills the pair directly」 scenario below (the overwrite-confirm modal
retired by the 2026-12-07 ruling; this delta pays off the stale confirm wording).
Body preserved for history.*

- **WHEN** the operator picks 套用 on a leaf template
- **THEN** a confirm dialog warns the section area AND the 影像学所见/影像学意见 texts will
  be overwritten; on confirm the paper's measure paragraphs re-render from the template
  skeleton (values cleared), findingsText/impression carry the template's pair, and the next
  autosave persists the rebuilt content

#### Scenario: Applying a template rebuilds the section area and backfills the pair directly

- **WHEN** the operator picks 套用 on a leaf template
- **THEN** the paper's measure paragraphs re-render from the template skeleton
  (values cleared) and findingsText/impression carry the template's pair with no
  intermediate confirm, and the next autosave persists the rebuilt content

#### Scenario: The public tree expands the order's anchored folder chain

- **WHEN** the report page loads the public tree with the order's expand keys
  non-empty
- **THEN** exactly the anchored folders start expanded — together with their
  folder ancestors and immediate child folders

#### Scenario: Without an anchor the tree expands top-level folders one level

- **WHEN** the expand keys are empty (no anchored folder matches, or the keys read
  degraded)
- **THEN** every top-level folder starts expanded one level and deeper nodes stay
  collapsed

#### Scenario: Search auto-expands matching branches

- **WHEN** the operator types into the template search
- **THEN** every folder surviving the filter starts expanded so matching leaves
  are visible without manual opening

<!-- synced from: us-template-body-expand-web 2026-12-21 (controlled expansion rules; confirm wording paid off) -->

### Requirement: History Compare Side Rail

The far-right icon rail SHALL carry 历史检查 (with a red-dot badge when results exist) /
同名检查 (no badge — same-name hits carry no signal, user ruling 2026-12-16) / 多人对比
(search/check panel) / 操作记录 (moved off the action bar, ruling
#14); clicking an icon toggles its leftward popover. The 历史 popover lists the cross-order
completed reports (report-domain history endpoint) with whole-row checkboxes feeding a
per-panel 对比（n） button. The 同名 popover is a MANUAL date-window query (user ruling
2026-12-16): it opens on an empty unqueried state — no request fires on open — and carries
a day-granularity date range control carrying the house preset family
今天 / 昨天 / 近7天 / 近30天 (近7天/近30天 are the N days INCLUDING today; the presets are
one shared source for every date query control, user ruling 2026-12-17). A COMPLETED
range — picked manually or via preset — fires the query immediately with no separate
查询 click (pick-and-go, user ruling 2026-12-17), fetching the same-name completed
reports whose 检查时间 falls in the picked inclusive window (report-domain history
endpoint, bookingStart/bookingEnd); clearing the picker returns the panel to the
unqueried state.
Same-name rows display 检查时间 (bookingTime, the filter anchor) where history rows keep
诊断时刻; an empty result shows 「该时间段内无同名检查」; switching patients resets the
panel to the unqueried state (results, picked dates, and row picks cleared). The compare
opens as a standalone centered modal above the still-open 历史/同名 selection popover
standalone centered modal above the still-open 历史/同名 selection popover (user ruling
2026-12-16: closing the compare must not close the selection — re-picking rows and
re-comparing happens in place, no drawer reopen; the panel form per 方案 A, prototype
`docs/prototypes/us-compare-drawer-layouts.html`): one panel per report — the current
report always participating and pinned first with a "当前" corner tag (read-only in any
state), picked reports ordered newest first. Each panel header carries the report's meta
(检查项目, 患者 姓名/性别, 签发时间, 检查号, 报告医生 — draft fields blank per
no-data-no-display) and, on non-current panels, the write-back ops (见下) plus a hide
control that removes the panel from the comparison while at least one panel remains;
hidden reports surface as restore chips above the panels. Each panel body renders the
report's OWN document in the print-sheet density — per section a band followed by a
two-column measure grid (label left, value with unit right; a measure without a value
renders a blank value cell), then 影像学所见 / 影像学意见 as read-only prose, then 贴图
thumbnails in paste order (a report without images renders no image block) — with no
cross-report measure union. Write-back rides the panel's 替换 / 插入 ops, available only
while the current report is editable (诊断中 draft) and the panel is non-current:
插入 appends the pair onto the current prose fields (newline join, the template-append
precedent); 替换 overwrites both prose fields behind a confirm dialog naming the source
report (ruling #9 — the writing surface owns confirm-before-overwrite).

#### Scenario: Checking history rows enables the compare drawer

- **WHEN** the operator checks two rows in the 历史检查 popover and clicks 对比（2）
- **THEN** the compare modal opens in the panel form above the still-open selection
  popover: the current report's panel first (当前 tag) followed by the picked reports
  (newest first), every panel header carrying the report's meta, lock-free

#### Scenario: Hiding and restoring report panels

- **WHEN** the operator clicks a panel's hide control
- **THEN** that panel leaves the comparison and a restore chip for it appears above the
  panels, while the last remaining panel cannot be hidden; clicking a restore chip brings
  the panel back

#### Scenario: Measure sections render per panel

- **WHEN** a panel's report content carries section measures
- **THEN** each section renders a band followed by a two-column measure grid (label
  left, value with unit right), the panel's own stored values fill the cells, a measure
  without a value renders a blank value cell, and a panel whose content has no sections
  renders no measure block

#### Scenario: 贴图 thumbnails preview per panel

- **WHEN** a panel's report has pasted images
- **THEN** the panel renders the thumbnails in paste order and clicking a thumbnail opens
  the image preview; a report without images renders no image block

#### Scenario: 插入 appends the picked report's prose pair

- **WHEN** the current report is editable and the operator clicks 插入 on a non-current
  panel whose 所见/意见 pair is not both empty
- **THEN** the pair appends onto the current findingsText/impression (each side joined
  with a newline, empty sides skipped) and the next autosave persists the merged document

#### Scenario: 替换 overwrites behind confirm

- **WHEN** the current report is editable and the operator clicks 替换 on a non-current
  panel
- **THEN** a confirm dialog naming the source report (检查号 + 检查项目) warns both prose
  fields will be overwritten; on confirm findingsText/impression carry the picked pair and
  the next autosave persists the overwrite; on cancel nothing changes

#### Scenario: Write-back hides without an editable surface

- **WHEN** the current report is not editable (signed, printed, or viewing a completed
  report)
- **THEN** no panel exposes 替换/插入 ops and the compare drawer stays fully readable

#### Scenario: Same-name opens without querying

- **WHEN** the operator opens the 同名检查 drawer (and the page never prefetched a
  same-name list)
- **THEN** the drawer shows the unqueried empty state with the date range control, and
  NO history request carries the name-only same-name query

#### Scenario: Picking the window fires the query

- **WHEN** the operator picks 2026-12-01 through 2026-12-07 (manually or via preset)
- **THEN** the same-name list requests the history endpoint with the patient name and
  bookingStart=2026-12-01&bookingEnd=2026-12-07 with no separate 查询 click, and the
  rows render with 检查时间 (bookingTime)

#### Scenario: Same-name empty result

- **WHEN** a manual same-name query returns no rows
- **THEN** the drawer shows 「该时间段内无同名检查」 and no rows

#### Scenario: Patient switch resets the same-name panel

- **WHEN** the workbench switches to another patient while the same-name panel holds
  results, picked dates, or row picks
- **THEN** the panel returns to the unqueried empty state (results cleared, dates
  cleared, picks cleared)

The 多人对比 entry opens its own search/check panel backed by the multi-report compare
candidate endpoint. Its picks are independent of the 历史/同名 checked sets and are reset when
the workbench's current order changes; the current order's own report is not offered as a
candidate row because it remains pinned as the compare modal's current panel. Checked candidates
open the same compare modal and resolve through the multi-report compare detail endpoint.

#### Scenario: Multi compare searches signed reports across patients

- **WHEN** the operator opens 多人对比, enters a keyword and date window, and clicks 查询
- **THEN** the panel fetches paged signed candidates from the compare candidate endpoint and
  displays patient, exam item, accession, booking time, signing doctor, and status

#### Scenario: Multi picks feed the compare modal

- **WHEN** the operator checks candidate rows and clicks 对比（n）
- **THEN** the existing compare modal opens with the current report pinned first and the picked
  reports resolved through the compare detail endpoint, above the still-open selection panel

#### Scenario: Order switch resets multi picks

- **WHEN** the workbench switches to another order while multi-report candidates or picks remain
- **THEN** the multi-report checked set and picked set reset while the 历史/同名 behavior remains
  unchanged

### Requirement: Action Bar and Autosave

The action bar tiles SHALL follow the enablement matrix: 退出 leads the bar (leftmost,
its own group — navigation action separated from document actions, ruling #15); 保存草稿 /
完成报告 / 放弃 enable in 诊断中; 打印 enables in 已诊断 (entry only — print proposal
deferred); 信息修改 (the patient-snapshot amend entry — a bench-top tile after 申请单,
moved off the strip's corner by us-report-edit-tile 2026-12-11) enables in 诊断中 and
dims `.off` + disabled otherwise (tiles never appear and vanish — the 2026-12-10 ruling);
危急值 is a toolbar toggle tile (neutral default, solid red when reported —
red reserved for clinical alarm) and 申请单 stays always-on. 存为模板 no longer rides the
action bar — its entry lives in the template panel header (Personal Template Scope and
Save Action). The autosave
indicator lives at the bar's right end (green dot + time): section/measure/findings/
impression changes debounce 5s into draft saves, effective only in 诊断中. The
content-acting verbs — 预览, 完成 and 打印 (the dialog's compound sign included) — SHALL
first flush the autosave window before acting on stored state: a pending debounce fires
the draft PUT immediately with the latest editor content, serialized after any in-flight
save so the version-carrying PUTs never race; an in-flight save resolves; a failed flush
degrades to the verb on the last saved state. 完成报告 submits (提交即签) and the order
card returns to the queue as 已诊断.

#### Scenario: Autosave fires on findings edits in 诊断中

- **WHEN** the operator edits the findings text and stops for 5s
- **THEN** the draft PUT fires once, the indicator stamps the save time, and the queue
  card's status is unchanged

#### Scenario: Submit signs and the exit tile stays leftmost

- **WHEN** the operator clicks 完成报告 on a valid 诊断中 report
- **THEN** the report signs (提交即签), the paper status chip turns 已诊断, the print tile
  enables, and the 退出 tile remains the bar's first group

#### Scenario: 预览 inside the autosave window shows the unsaved edits

- **WHEN** the operator edits the findings and clicks 预览 within the 5s debounce window
- **THEN** the pending draft PUT fires immediately (the latest content) and the preview
  dialog opens after it lands — the first preview renders the edits, never the stale
  stored report

#### Scenario: 完成 inside the autosave window signs the edits

- **WHEN** the operator edits the findings and clicks 完成报告 within the 5s debounce window
- **THEN** the pending draft PUT fires immediately (serialized after any in-flight save)
  and the sign reads the fresh draft — the signed content is what the editor showed

### Requirement: Report Print Tile and Print View

The diagnosis page action bar SHALL wire the two print tiles and the preview dialog
(user ruling 2026-12-09: the RCP `report-preview-dialog` floating-dialog form replaces
the fullscreen print route — an AntD modal hugging the A4 width, top-anchored, no
footer, the body scrolls, buttons in the title row): 预览 opens the preview dialog
rendering the resolved template + report data through the renderer asset in an iframe
WITHOUT side effects; 打印 performs the actual print — opening the dialog with the
auto-print carry (the browser print dialog auto-runs ONCE after the renderer paints)
and recording the print action (log + status transition) when the user executes the
print. The tiles' availability follows the action matrix: both are available once the
report is signed (COMPLETED or PRINTED), and 打印 is ALSO available in 诊断中 as the
compound 完成-and-print verb (one click signs + prints + archives; the status chip
patches to 已打印 in place from the print response — no page-level re-lock roundtrip).
预览 stays unavailable before signing. Disabled tiles render the dimmed `.off` visual
state (the 2026-12-09 visual fix — a disabled tile must never look operable). The
dialog's 下载 PDF entry reads the report's latest-version archive read
(`pdf-archive/latest`, the newest row of any archive status) and shows ONLY when that
newest row is ARCHIVED and the report is signed: a PENDING newest row means the
after-commit render is still in flight — the entry stays hidden and the dialog polls
the same read (1s interval, 15 polls cap) until the row settles, ARCHIVED then showing
the fresh url and FAILED or a capped-out poll keeping the entry hidden; an older
archived version's url is never substituted (没有数据不要显示 — user ruling
2026-12-10). Reprinting from PRINTED reuses the same tiles with the status chip
unchanged.

#### Scenario: Preview tile opens the print view without side effects

- **WHEN** the operator clicks 预览 on a signed report
- **THEN** the floating preview dialog renders the paginated paper preview (resolved
  template, real data) with no print log row, no version row and no status change

#### Scenario: 打印 in 诊断中 compounds sign and print in one click

- **WHEN** the operator clicks 打印 on a 诊断中 report (lock owner) and executes the
  browser print dialog
- **THEN** the print action endpoint is called, the report signs and the status chip
  becomes 已打印 in place, the print log gains a row, and the 下载 PDF entry waits for
  the archive it just started and appears with version 1's url once the render lands

#### Scenario: Print tile records the print

- **WHEN** the operator clicks 打印 on a COMPLETED report and executes the browser
  print dialog
- **THEN** the print action endpoint is called, the status chip becomes 已打印 (dict
  1034), and the print log gains a row

#### Scenario: Tiles stay disabled before signing

- **WHEN** a report is still 诊断中 (预览 tile) or signed (完成 / 放弃 / 保存 tiles)
- **THEN** the unavailable tiles render dimmed (`.off`), never as bright operable
  buttons — 预览 stays signed-only, while 打印 unlocks at 诊断中 as the compound
  完成-and-print verb (its own scenario above)

#### Scenario: 下载 PDF rides the latest archived version

- **WHEN** the dialog reads `pdf-archive/latest` (open, or after the print action)
  and the newest row is PENDING while an older version is ARCHIVED
- **THEN** the 下载 PDF button stays hidden (the older url is never shown) and the
  dialog polls the same read until the newest row settles — ARCHIVED shows the button
  with the fresh url; FAILED or the 15-poll cap keeps it hidden

#### Scenario: A failed newest archive keeps the download hidden

- **WHEN** the newest version row settled FAILED while an older version is ARCHIVED
- **THEN** the 下载 PDF button stays hidden — a stale-content file is never offered
  as a fallback (user ruling 2026-12-10)

### Requirement: Editor Font Size Preference

The findings and impression editors SHALL carry A− / A+ stepping controls beside their
section captions. Stepping moves through the four-step ladder 13 / 15 / 16 / 18 px;
with no stored preference the editors render at the current default 14 px (A− → 13,
A+ → 15). The selected size persists to the server user preference
(`us.report.editorFontSize`, system-data requirement) so it roams with the account
across shared workstations; on load the page reads the preference before first render
of the editors. The font size applies ONLY to the two editors — the print paper and
the archived PDF ALWAYS take their font sizes from the print template, never from the
editor preference.

#### Scenario: Stepping up persists and re-renders

- **WHEN** the operator presses A+ with no stored preference
- **THEN** both editors re-render at 15 px and the server preference stores 15

#### Scenario: Preference roams across workstations

- **WHEN** the same account opens a report page on another workstation after storing 18
- **THEN** the editors render at 18 px from the server preference

#### Scenario: Ladder bounds hold

- **WHEN** the operator presses A− at 13 px (or A+ at 18 px)
- **THEN** the size stays at the bound and no preference write occurs

#### Scenario: Editor preference never leaks into print

- **WHEN** a report prints (paper or archived PDF) after the operator set the editor to
  18 px
- **THEN** the printed body font sizes come from the print template's configured sizes,
  not the editor preference

### Requirement: Worklist Ops Row Rides the RCP Iconfont Glyphs

The diagnosis list's ops column SHALL render the four medical verbs with the RCP diagnose glyphs ported verbatim (诊断=`report`, 影像=`chakanyingxiang`, 申请单=`dayin`, 下载影像=`xiazai`), inked by the ConsoleAction chrome (primary hue for normal verbs), at the row's UNIFORM 22px with a widened row gap (10px) inside a 140px ops column. `更多` keeps the ellipsis trigger at 22px in the SAME primary ink as its siblings. Tooltips and aria-labels are unchanged.

#### Scenario: Ops row renders the RCP glyphs
- **WHEN** the worklist table renders a row's ops column
- **THEN** 诊断's button contains the `rcp-glyph-report` svg, 影像's `rcp-glyph-image-view`, 申请单's `rcp-glyph-apply-sheet`, 下载影像's `rcp-glyph-image-download`, all at 22px with the 10px row gap
- **AND** the 更多 trigger still renders the antd ellipsis glyph at 22px in the same verb-blue ink, inside the 140px (width+minWidth) ops column

#### Scenario: Verb glyphs stay worklist-exclusive
- **WHEN** any other console page renders ConsoleActions
- **THEN** its verbs' glyphs are unchanged (the swapped verbs are used by the worklist only)

### Requirement: Worklist List Type Scale

The worklist table's patient cell name SHALL ride 18px/500, and the 检查类型 cell SHALL ride 26px/600 (primary hue @ 30% alpha unchanged). This scale is the worklist table's own (the registration mirror is explicitly NOT touched this round — user ruling 2026-12-07).

#### Scenario: Patient name and modality tag sizes
- **WHEN** a row renders
- **THEN** the patient cell's name span carries fontSize 18 / weight 500
- **AND** the `data-modality-tag` span carries fontSize 26 / weight 600

### Requirement: Report Sign Strip

The report paper's sign strip SHALL show 记录医生 / 诊断医生 / 诊断时间 as live report
lifecycle state, not static placeholders. While the report is editable (IN_DIAGNOSIS), 记录
医生 SHALL be a searchable Select backed by the report-domain record-doctor options; the
current operator is the visual default only when the instance has no explicit selection. A
successful picker change SHALL put the selected uid to the report-domain record-doctor endpoint
and use the refreshed instance identity; a failed update SHALL keep the previous selection. While
unsigned, 诊断医生 SHALL preview the current operator as the expected signer and 诊断时间 SHALL
show 未签署; neither value is persisted until submit.

After the report is signed, the strip SHALL render backend-resolved `recordByName`,
`signedByName`, and `signedAt`, and the 记录医生 Select SHALL be read-only. The page SHALL NOT
use the console user-management endpoint for picker options and SHALL NOT infer signed doctor
identity from the current session.

#### Scenario: The editable sign strip exposes the picker

- **WHEN** an editable report's sign strip renders and the instance has no explicit record
  doctor
- **THEN** 记录医生 shows the current operator as the default value in a searchable Select
  whose options come from the record-doctor options endpoint

#### Scenario: The unsigned strip previews the expected signer without a fake time

- **WHEN** an editable report's sign strip renders
- **THEN** 诊断医生 shows the current operator as the expected signer and 诊断时间 shows
  未签署; after submit, the strip replaces both with the backend-signed identity and moment

#### Scenario: Picking a record doctor persists immediately

- **WHEN** the operator picks another doctor
- **THEN** the page calls the record-doctor update endpoint with that uid and, on success,
  renders the backend-resolved refreshed record doctor name

#### Scenario: A failed picker update keeps the prior value

- **WHEN** the record-doctor update is refused
- **THEN** the picker keeps the prior instance selection and surfaces the backend refusal
  without optimistically adopting the failed value

#### Scenario: The signed strip shows persisted identities

- **WHEN** a COMPLETED or PRINTED report renders
- **THEN** the strip shows the instance's backend-resolved record doctor, signed doctor, and
  signed time, and 记录医生 is not editable

<!-- synced from: us-template-personal-web 2026-12-18 -->

### Requirement: Personal Template Scope and Save Action

The report workbench's template panel SHALL provide 公共 and 个人 tabs. The 个人 tab SHALL
list and apply the operator's personal US templates. The 另存为模板 entry SHALL ride the
template panel's search row — a small text star button at the right end of the 模板搜索
input row (Input `flex: 1`, Tooltip 另存为模板; outside the affix wrapper so the
`allowClear` affordance stays clear), disabled by the panel's `readOnly` gate — and SHALL
open the save modal
that prefills the current 影像学所见/影像学意见, accepts a name and optional personal folder,
and saves the current section skeleton without measure values. A successful save SHALL switch
to 个人, refresh the template tree, and close the modal. The bench tail tiles, the
narrow-viewport 更多操作 dropdown, the template panel's 公共/个人 Segmented row, and the
报告侧栏 icon rail SHALL NOT carry the entry.

#### Scenario: The personal tab lists and applies personal templates

- **WHEN** the operator selects 个人
- **THEN** the panel loads the personal tree and the 替换/追加 verbs call the personal content
  endpoint

#### Scenario: Saving the current report creates a personal template

- **WHEN** the operator opens the save modal from the search-row star and names the
  template and confirms the save modal
- **THEN** the request carries the prose pair and the current section skeleton with values
  stripped, and the personal tab refreshes after success

#### Scenario: Save errors remain visible

- **WHEN** the save request fails
- **THEN** the modal stays open with the backend error message and the report content is not
  changed

#### Scenario: The entry is absent from the bench

- **WHEN** the report bench renders (docked or the collapsed 更多操作 variant) and the
  报告侧栏 icon rail renders
- **THEN** no 另存模板 tile or menu item exists anywhere on the bench or the rail, and the
  search-row star is disabled whenever the panel is read-only

### Requirement: Diagnosis Critical-Value Action

The diagnosis action bar SHALL replace the critical-value local toggle with a backend-backed
action. Clicking the action SHALL open a critical-value dialog with a required doctor-entered
description; submitting the dialog SHALL call the backend critical-value endpoint and patch the
page from the returned instance view. The narrow-viewport 更多操作 item SHALL use the same
action.

#### Scenario: The operator reports a critical value

- **WHEN** the operator enters a non-blank description and confirms the dialog
- **THEN** the client submits that text to the backend and updates the tile from the returned
  `criticalValue` state

#### Scenario: Blank input cannot submit

- **WHEN** the description is absent or trims to blank
- **THEN** the dialog keeps submit disabled rather than sending an empty event

### Requirement: Critical-Value State Rendering

The action SHALL render NONE, REPORTED, CONFIRMED, and CANCELLED distinctly from the returned
event. A REPORTED state SHALL identify the description and pending confirmation; a CONFIRMED
state SHALL identify the description, confirmation time, and revocation affordance; a CANCELLED
state SHALL identify the revoked description and cancellation time. The action SHALL never
maintain a local reported flag as the source of truth.

#### Scenario: A reported value remains visible after remount

- **WHEN** the report page remounts with a live REPORTED event
- **THEN** the action renders the reported state from the backend instance, not a fresh local
  false

#### Scenario: A confirmed value can be revoked

- **WHEN** the returned event is CONFIRMED and the operator chooses revocation
- **THEN** the client calls the backend cancellation endpoint and updates the tile from the
  returned CANCELLED event

#### Scenario: A cancelled value renders its revocation

- **WHEN** the returned event is CANCELLED
- **THEN** the action identifies the revoked description and cancellation time without the
  active red reported styling
