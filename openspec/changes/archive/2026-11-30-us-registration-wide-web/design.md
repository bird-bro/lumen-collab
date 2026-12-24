# Design — us-registration-wide-web

## Context

The page (`src/pages/us/registration/index.tsx`, ~2.6k lines) carries BOTH states in one
component; the wide-state branches are the only touch points: the `rail-xhead` filter row,
the wide `<table>`, the columns Dropdown, the my-queries Modal pair, and the filter types.
The compact card flow, the bench form, and the dialogs are frozen. The backend lands
`us-order-query-extend` first (anchor predicate + `roomId`); this change consumes the real
API (no mock layer — ruling 2026-11-05). The prototype
(`docs/prototypes/us-registration-wide-list.html`) is the visual authority; its jsdom
interactions (query-zone toggle, column drag/toggle/reset, presets) pin the DOM behaviors.

## Goals / Non-Goals

**Goals:**
- The two-layer query zone (常驻 3 keys + buttons / 更多条件 5 keys) with pinned meta actions.
- The 9-column wide rework (patient two-line cell, two time columns, stripe, sticky header).
- Column-settings drag-sort popover persisting `{order, hidden}`; my-queries popover entry.
- Icon componentization across the wide state.

**Non-Goals:**
- No compact-state or bench-form change (frozen; the shared chips row stays).
- No new shared components unless the drag popover generalizes — it stays page-local until
  a second consumer exists (HERO scope: no speculative abstraction).
- No ReportStatus/report columns, no 申请/报告/审核 fields (coordination doc boundary).

## Decisions

- **D1 — RangePicker over two Inputs**: one `DatePicker.RangePicker` (date granularity,
  `presets` = 今天/昨天/近7天/近30天, `allowClear` off), value derived from a single
  `applyRange` state; on change the frontend completes `00:00:00 00:00:00`/`23:59:59`
  into the existing `applyTimeStart`/`applyTimeEnd` filter fields — zero contract change,
  the landed default (today) and the datenav date-sharing behavior carry over.
- **D2 — query zone as one band + two rows**: Band A (chips + autorefresh, tinted, landed)
  stays; Band B (query zone) is ONE white `qzone` with the 常驻 row and the conditional
  更多条件 row; 查询/重置 sit directly after the 常驻 fields; 我的查询 + 更多条件 ride
  `margin-left: auto`. The landed per-condition `clamp`/150px widths go — each control
  gets the prototype's fixed width (inputs 140–150, range 224, selects 140–150); the
  filter-row small-density ruling (form-control-height-parity) holds for all controls
  uniformly.
- **D3 — columns via a keyed table**: the wide table keeps the hand-built `<table>` (the
  ConsoleTable swap is not this change's job) with `data-col` keys per column; column
  order/visibility resolve from `{order, hidden}` — the default order constant lists the
  8 hideable keys (患者 excluded, 操作 pinned last); render iterates the order,
  filters hidden. The localStorage record changes shape; the reader falls back to the
  default order when `order` is absent (free migration, no data rewrite).
- **D4 — drag = HTML5 DnD on the popover rows**: dragstart/dragover/dragend reordering the
  shown-section DOM, committing `order` on dragend and re-rendering the table (the
  prototype's exact interaction, proven in jsdom). `HolderOutlined` handle,
  `LockOutlined` on the fixed 患者 row. No drag library dependency.
- **D5 — my-queries popover**: the trigger becomes `StarOutlined` + text + `DownOutlined`
  caret opening a Popover (placement bottom-left) listing saved filters (default star,
  per-row 设默认/删除) + the `SaveOutlined` 保存当前条件 footer row that swaps to the
  existing save Modal (name entry stays a Modal — 拍板 06 covers the LIST entry only).
  The 保存条件 top-level button dies.
- **D6 — icons**: 查询 `SearchOutlined`, 重置 `UndoOutlined`, 更多条件 `DownOutlined`
  (rotates via CSS when open), 列设置 `SettingOutlined`. The ⚙/★/▾/▴ literals disappear;
  the DOM assertions extend to assert their absence.
- **D7 — time columns**: 检查时间 cell = `formatStamp(anchor)` — `bookingTime` when set
  else `createTime` (the card's anchor read reused); 创建时间 cell = `formatStamp(createTime,
  'YYYY-MM-DD HH:mm')`. Stripe = the card's `stripe` derivation (hue map + CANCELLED
  hatch + opacity) lifted to a row-level helper.

## Risks / Trade-offs

- **现场单两列同值** (拍板 03-C accepted): visual duplication on walk-in rows is the data
  model's honest shape.
- **HTML5 DnD vs touch**: the desk runs desktop browsers (EIS/RCP lineage); no touch drag
  fallback in v1 — the toggle buttons still move rows? No: v1 keeps drag-only ordering
  (RCP ships the same), noted for the apply review.
- **Page size**: the file is already large; the wide branches stay in place (no split
  refactor in this change) — a follow-up extraction proposal may come if the desk grows
  the page further.

- **D8 — horizontal scroll + pinned ops (2026-11-30 visual review)**: the wide table
  scrolls horizontally when narrow (per-column min-widths; never squeeze-to-fit) and the
  ops column pins via `position: sticky; right: 0` + opaque backdrop + a left shadow
  divider (the RCP `fixed: 'right'` pattern). The house table's `borderCollapse:
  collapse` blurs sticky borders — the pin styles ride `stickyHeadStyle`'s opaque
  composite + a `boxShadow` divider on the pinned CELLS (th + td), not table-level
  surgery. The drag set already excludes ops; nothing changes for batch 3's popover.
- **D9 — EIS column layout + the drawer edit (2026-11-30 拍板)**: the 检查项目 column
  narrows (max-width + ellipsis); the column set gains 检查医生 (`registrarName` —
  us-order-registrar-column's backend join; em dash when unresolvable) and the 报告医生/
  报告时间 placeholders ("—" until the report workflow lands; the 2026-11-27 verdict is
  OVERRIDDEN by the user's review — recorded in the coordination doc); the default order
  follows EIS. The wide state's 修改 opens the 1200px drawer hosting the SHARED edit
  surface: the bench form's editable sections extract into one component serving BOTH
  hosts (the compact bench in-place + the wide drawer), the us-order-edit PUT/lock
  semantics byte-preserved, the drawer closes per the house rulings (closable end +
  maskClosable false), and `openEdit` stops flipping the mode when already wide.
