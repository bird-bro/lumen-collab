# web-us-station Delta

## MODIFIED Requirements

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
  the registration band's six key fields
  (登记时间 · 检查室 · 检查号 · 患者姓名 · 就诊卡号 · 患者来源) with 我的查询 riding the
  grid's action cell (the live idiom both station pages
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

The page SHALL default to the 今日 登记时间 range with the 待诊断 chip active (the diagnostic
surface's entry state — the merged chip covers both not-yet-scanned and scanned-not-reported
orders, the EIS US worklist semantics; the day query IS create-time, the 登记时间 pair owns the
shared-date default exactly as the registration band does, the 检查时间 anchor rides empty;
wider scopes ride the chips, the extras toggle and the saved queries). Pagination SHALL ride
the shared `ConsolePagination`. The page SHALL gate affordances behind the same `us:order:*`
perms as the registration surface and SHALL follow the workstation viewport conventions (the
page body scrolls inside its cards).

#### Scenario: Worklist opens on today's pending queue

<!-- vocabulary superseded in place by the 2026-12-02 ruling: the page's chips ride catalog
     1032 报告状态 now; the retired shape (six dict-1031 order chips, REGISTERED default)
     survives only in this comment for history -->

- **WHEN** a user holding `us:order:list` opens `us/worklist` fresh
- **THEN** the page queries the today 登记时间 range with the 待诊断 chip active — the status
  IN-filter carrying the merged chip's token union `REGISTERED` + `IN_EXAM` — and the chips
  row shows the five report statuses (1032 labels/colors) with the meter counts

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
