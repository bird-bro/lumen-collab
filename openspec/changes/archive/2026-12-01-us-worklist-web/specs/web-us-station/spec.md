# web-us-station Delta — us-worklist-web

## ADDED Requirements

### Requirement: Worklist Page

The US workstation SHALL keep the 诊断列表 page at route `us/worklist` (component key
`us/worklist/index`) as the station's second promoted page under the US workstation W node
(reachable when the user holds `us:order:list`; UI authority
`docs/prototypes/us-worklist.html` as corrected by the user 2026-11-30: the ops column is
ICON-ONLY like RCP, and the page styling follows the registration wide-state idiom —
`us-otable` grammar, the one-band single-wrap query row, `token.fontSize` headers — no
divergent styling). The page SHALL render TWO stacked bands under the chips:

- the status chips row: the SIX machine statuses
  (已登记/检查中/诊断中/已完成/已打印/已取消) with labels and colors resolved through the
  dict catalog 1031 id-anchored lookup (the us-order-query-extend-2 convention — this page
  rides it, never a private label map), the `/orders/status-counts` counts, multi-select
  toggle semantics, feeding the status IN-filter;
- the query row: ONE always-visible white band mirroring the registration wide band's
  CURRENT grammar (the 2026-12-01 rulings, post-us-order-query-extend-2 — this page rides
  the live idiom, never a snapshot of it): ONE RCP-style responsive field grid
  (`repeat(auto-fill, minmax(380px, 1fr))`) where the fields AND the 查询/重置 action cell
  share the grid, the DEFAULT view carries the registration band's six key fields
  (登记时间 · 检查室 · 检查号 · 患者姓名 · 就诊卡号 · 患者来源) with 查询/重置 in the next
  free slot with 我的查询 riding the grid's action cell (the live idiom both station pages
  share), and the extras ride the restored
  更多条件 toggle collapsed by default (检查时间 anchor · 报告医生 · 报告时间 · 申请科室 ·
  申请医生 · 申请时间 — the registration band's exact extras order — plus the worklist-only
  检查项目 tail, every field riding a live wire param, the report pair's truthful-empty
  semantics
  included); 检查室/患者来源 are the IN-set multi-selects (arrays on the wire, empty =
  不过滤); the 我的查询 rides the shared search-filters API with page key `us/worklist` and
  its saved payload reproduces the band window (the applyTime pair INCLUDED here — the
  band owns the page's day query, unlike the registration desk whose datenav owns it).

The wide table SHALL render the worklist columns 患者信息 (two-line patient cell, the
established wide-table anatomy) / 检查项目 / 检查号 / 检查室 / 来源 / 登记时间 / 诊断医生 /
状态 with a sticky header, a pinned-right ops column and the row hover fill. The ops
column SHALL render ICON-ONLY actions (the `ConsoleAction` chrome: glyph + Tooltip, never a
text label): the 诊断 action navigates to `/us/diagnosis?orderId={id}` (the diagnosis
workbench placeholder route — this change registers the placeholder as an inline stub, the
workbench change replaces it); verbs whose domains are not yet built (报告预览/打印、解锁、
呼叫) SHALL NOT render as dead buttons on the wire — they re-enter with the report-kernel
and queue proposals per the prototype's placement record. The page SHALL NOT expose
actions or filters without a live backend contract; the pending six query fields and any
report-domain affordance stay out of scope here.

The page SHALL default to the 今日 登记时间 range with the 已登记 chip active (the worklist
拍板 ③ recommendation adapted to the 2026-12-01 day-anchor ruling: the day query IS
create-time, the 登记时间 pair owns the shared-date default exactly as the registration
band does, the 检查时间 anchor rides empty; wider scopes ride the chips, the extras toggle
and the saved queries). Pagination SHALL ride the shared `ConsolePagination`. The page SHALL gate
 affordances behind the same `us:order:*` perms as the registration surface and SHALL
follow the workstation viewport conventions (the page body scrolls inside its cards).

#### Scenario: Worklist opens on today's pending queue

- **WHEN** a user holding `us:order:list` opens `us/worklist` fresh
- **THEN** the page queries the today 登记时间 range with status `REGISTERED` active, the
  chips row shows the six statuses with `/orders/status-counts` counts, the band shows the
  default six-key-field row, and the table renders the pending orders with the two-line
  patient cell and a status chip per row

#### Scenario: Diagnosis action navigates to the workbench placeholder

- **WHEN** the user clicks the row's 诊断 icon action
- **THEN** the app navigates to `/us/diagnosis?orderId={id}` (no list mutation, no lock
  change), and the placeholder route renders the build-in-progress stub

#### Scenario: Status chips filter the list

- **WHEN** the user toggles chips (e.g. adds 诊断中 onto the default 已登记)
- **THEN** the table refetches with the status IN-filter of the active chips and the
  counts reflect the current query scope

#### Scenario: Menu wiring

- **WHEN** the seeded 诊断列表 C page is granted to a role (the V58 seed grants admin)
- **THEN** the promoted station bar shows 诊断列表 under the US workstation chip and the
  click navigates to `us/worklist`; a role without the grant sees neither the menu item
  nor the route content
