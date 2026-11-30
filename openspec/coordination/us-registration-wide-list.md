# Coordination: us-registration-wide-list

> Cross-stack parent. Shared design/decisions + per-stack change registry.
> Per-stack changes are soft-tagged via `openspec new change <name> --goal "us-registration-wide-list"`.
> UI authority: `docs/prototypes/us-registration-wide-list.html` (jsdom DOM/interaction checks green;
> 拍板 01-07 all settled 2026-11-27). Scope: the WIDE-list state only — the compact card flow
> (us-rail-card-v2, approved 2026-11-26) is frozen and out of scope.

## Why
The wide-list state landed from the v2 prototype with four messes the user named (2026-11-27): query
conditions (two raw datetime text inputs, buttons drifting with flex-wrap, 我的查询 as a distant Modal,
save-entry scattered), field display (emergency double-channelled, status cell crammed with two chips,
a pregnancy column that is 95% '—'), iconography (literal ⚙ ★ ▾ ▴ glyphs), and layout (two stacked
tinted bands). This feature reworks the wide state against RCP PlusSearch (`rcp_web/src/views/register`
+ `components/Table/TableHeader.vue`) and the EIS ultrasound SearchForm (`views/ultrasonic/list/SearchForm.vue`),
and fixes a real backend hole the review surfaced: the time filter binds `create_time`, so a
pre-registered order booked for a future day vanishes from that day's list (v2 拍板⑩'s
「到日出现在当日列表」promise), while the card display already rides the 检查时间 anchor — display and
query on different keys.

## Shared Design
Single source of truth for cross-stack contracts (per-stack proposals reference this file):

- **检查时间锚点 (拍板 05-A)**: the list/meter time key = `COALESCE(booking_time, create_time)` —
  现场单 rides the registration moment (create_time), 预登记单 rides its booked slot (booking_time).
  「今天」= today's walk-ins ∪ today's booked arrivals (the desk's morning work face). The API params
  stay `applyTimeStart`/`applyTimeEnd` (zero contract change — only the where predicate swaps), and
  the page query, the status-count meter, and the compact datenav all share this ONE key.
- **查询键集 (拍板 03∪04, RCP PlusSearch ∪ EIS ultrasonic)**: 常驻行 = 检查时间 range (date granularity,
  presets 今天/昨天/近7天/近30天, default today) / 患者姓名 / 检查号 + 查询/重置; 更多条件行 = 影像号
  (snapshot patId exact) / 患者类型 (snapshot exact) / **检查室 (NEW `roomId` eq — org_room model already
  landed by us-order-exam-room)** / 检查项目 (jsonb fuzzy) / 就诊卡号 (snapshot exact). NOT carried:
  院区/机构 (multi-org is out of v1), 检查类型 (US single-modality), 检查部位 (inside the item), 登记医生,
  申请/报告/审核 doctor-time pairs (report-domain pairs have no data until the report workflow proposal;
  EIS's US list carries only 诊断医生/诊断时间 and its audit pair lives in the radiology list; the apply
  trio is free-text — re-evaluate with the HIS application proposal).
- **宽表 9 列 (拍板 01/02/03 + 2026-11-27 rulings)**: 患者 / 检查项目 / 检查室 / 状态 / 检查号 / 检查时间 /
  创建时间 / 临床诊断 / 操作.
  - 患者格两行制: line 1 = 姓名 性别 年龄; line 2 = 就诊卡号 来源 急诊标识 (the red 急 rides line 2
    AFTER the source — never a name-prefix; user rulings 2026-11-27). 影像号(patId) leaves the cell —
    it stays a query key only.
  - 类别列撤 (拍板 01, 「没有类别这个字段」): registrationType 预约/现场 is self-evident from the
    检查时间 column (预约单 = slot range), card-flow-consistent.
  - 孕检并入项目格 (拍板 02): pregnancy rides the items cell as the cyan suffix (card-flow isomorphism).
  - 时间列拆两列 (拍板 03-C): 检查时间 (anchor semantics) + 创建时间 (audit) — accepted cost: 现场单
    rows show the same value twice (v1 has no real exam-start timestamp).
  - Row-left 3px dict-1031 hue stripe = the card-flow stripe grammar (CANCELLED hatch + 0.55 dim);
    sticky header + hover fill.
- **列设置 (拍板 07-A, RCP TableHeader isomorph)**: popover with 显示段 (drag-reorder via drag handles,
  `HolderOutlined`; fixed rows pinned — 患者常显 `LockOutlined`, 操作列 never draggable) + 隐藏段 +
  per-row visibility switch + 重置; persisted to localStorage under the existing columns key as
  `{order, hidden}` (frontend-only, RCP localKey pattern).
- **我的查询 (拍板 06-A)**: a Popover dropdown under its trigger (NOT a Modal), 保存当前条件 absorbed
  into the popover footer; persistence ALREADY landed (v2 拍板 07-A: system `search_filter` table,
  uid+page_key) — this feature only reshapes the entry.
- **icon 规范 (叁节表)**: every control icon = an `@ant-design/icons` component — SearchOutlined(查询) /
  UndoOutlined(重置) / ReloadOutlined(刷新) / DownOutlined(更多条件, rotating; also 我的查询 caret) /
  StarOutlined(我的查询) / SaveOutlined(保存当前条件) / SettingOutlined(列设置) / HolderOutlined(拖拽把手) /
  LockOutlined(固定列) / CloseCircleOutlined(取消登记, the landed ConsoleAction `cancel`); literal
  ⚙ ★ ▾ ▴ glyphs are retired. Word-tags (急/占位/预约) stay text.

## Decisions
- 拍板 01 类别列不设 — 预约/现场 self-evident from the 检查时间 column (user: 没有类别这个字段) - 2026-11-27
- 拍板 02 A 孕检并入检查项目格 (cyan suffix; the 88px mostly-'—' column retired) - 2026-11-27
- 拍板 03 C 时间列拆两列: 检查时间(anchor) + 创建时间(audit); cost = 现场单两列同值 accepted - 2026-11-27
- 拍板 04 A 检查室键进更多条件 (backend one-where increment) - 2026-11-27
- 拍板 05 A 时间条件键 = 检查时间锚点 COALESCE(booking_time, create_time) - 2026-11-27
  (also records the 申请/报告/审核 six-field verdict: report/audit pairs belong to the future US
  diagnosis worklist, not the registration desk; the apply trio stays unfiltered in v1)
- 拍板 06 A 我的查询 Popover (保存条件 into its footer; DB persistence unchanged, landed) - 2026-11-27
- 拍板 07 A 列设置两段+拖拽+重置, localStorage {order, hidden} (user-named; v2 注⑩ already scoped
  ordering — the landing only ever shipped show/hide) - 2026-11-27
- Patient-cell two-line layout + emergency-after-source (user rulings 2026-11-27) - recorded above
- Default query window stays TODAY; date-granularity RangePicker with presets; the backend still
  receives full second-precision bounds (frontend completes 00:00:00–23:59:59) - 2026-11-27

## Change Registry
| Change | Stack | Scope |
|:--|:--|:--|
| `us-order-query-extend` | lumen-sev | anchor predicate + roomId condition (+ meter parity via the shared builder) |
| `us-registration-wide-web` | lumen-web | wide-state query zone / 9-column rework / column-settings drag / my-queries popover / icon system |

Order: backend first (the frontend builds against the real API); archive gated on both verify PASS.

## Amendment — 2026-11-30 (the user's visual review of the wide list)

- **横向滚动 + 操作列钉右** (RCP `fixed: 'right'` pattern): data columns carry min-widths,
  the table scrolls horizontally, the ops column pins sticky-right with an opaque backdrop.
- **EIS 列序 + 检查项目收窄**: the 检查医生 column reads the order's create_by registrar
  (backend change `us-order-registrar-column`: the add-only SystemUserApi + the system
  internal user read + the batched VO join); the 报告医生/报告时间 placeholders render "—"
  until the report workflow proposal lands their data source. **The 2026-11-27 verdict
  (report pairs stay out of the registration wide table) is OVERRIDDEN by the user's
  review** — the columns ride EIS's positions as placeholders.
- **宽表内编辑不切换** (user 拍板: RCP 同款抽屉): the wide state's 修改 opens the 1200px
  edit drawer; the workbench form's editable sections extract into a shared surface (the
  compact bench keeps in-place editing; us-order-edit PUT/lock semantics byte-preserved).
- Registry: + `us-order-registrar-column` (backend); `us-registration-wide-web` batches
  7-8 absorb the frontend rework (the verify.md credential regenerates after).
