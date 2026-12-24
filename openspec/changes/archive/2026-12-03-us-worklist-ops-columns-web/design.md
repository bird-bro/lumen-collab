# Design — us-worklist-ops-columns-web

> Coordination parent: `openspec/coordination/us-worklist-ops-columns.md`. Both pages'
> wide-table codebases mirror each other by convention (D5/duplication, never a shared
> import — the established mirror rule); every grammar below cites its landed precedent.

## Context

- The ops column today = ONE `ConsoleAction` (诊断, `enter` arrow) at width 76 in a
  hand-written sticky cell (`worklist/index.tsx:1615-1621`); the registration wide table
  keeps its own 修改登记单 action (untouched this round).
- The column model = the batch-3 `{order, hidden}` prefs (localStorage
  `us-registration.columns.v2` / `us-worklist.columns.v1`), settings popover derived from
  the column defs — new columns flow into the popover automatically; a default-order
  change bumps the key (the v2-bump precedent) so stored records degrade fresh.
- `ConsoleAction`'s icon map (`ACTION_ICONS` in console-shell) declares non-edit verbs
  explicitly; the worklist ops here compose THREE glyphs + popover — the hand-written
  sticky cell composes them directly (the row-level markup, not the ConsoleTable
  `actions={}` shell — this table predates the shell migration and stays hand-written).

## Decisions

- **D1 Ops icons (antd-icons-first)**: 诊断 → NEW `ACTION_ICONS` key `report` =
  `FileTextOutlined` (the RCP report-doc mirror — user ruling; the `enter` key stays for
  any other consumer); 影像 → `EyeOutlined` at the call site; 更多 → `EllipsisOutlined`;
  申请单 → `FileTextOutlined` (same doc glyph — different surface, tooltip disambiguates,
  RCP's own grammar reuses one glyph family); 下载影像 → `DownloadOutlined`. The
  `report` key lands in the shared map only if another consumer needs it; the worklist
  composes its ops with explicit icons either way.
- **D2 Popover + modal**: the 更多 Popover = click trigger (the house popover idiom —
  RCP's hover is NOT ported), content = the two icon actions stacked (申请单 top, 下载
 影像 bottom, RCP order), each a tooltip'd icon button. The 申请单 modal = AntD Modal,
  read-only fact rows (the 回显 16px fact-chip idiom — labels + values, no disabled
  inputs), close-only footer.
- **D3 Click semantics**: 影像/下载影像 → `message.info('影像调阅将在影像集成提案落地后开放')`
  / `('影像下载将在影像集成提案落地后开放')` — the user-ruled hint; 诊断 keeps the
  navigation; no list mutation anywhere.
- **D4 Column surgery (both pages)**: the defs arrays gain `examType` (100, centered
  family, secondary ink) + `examBody` (120, left, secondary ink) between `examTime` and
  `items`, and the pair `applyDoctor`+`applyDept` retires into `applyDocDept` (160,
  two-line: L1 doctor default ink ellipsis+title, L2 dept 16px tertiary — the `cardNo`
  cell grammar). Row tails: `…applyTime(200) → applyDocDept(160)`. Null projections
  render blank cells (the no-filler rule). Caps: none needed at these widths (the
  strings are short aggregates; ellipsis+title guards pathological joins).
- **D5 Key bumps**: `us-registration.columns.v2` → `v3`; `us-worklist.columns.v1` →
  `v2` (the default-order-change rule — stored `{order, hidden}` records under old keys
  are simply ignored, fresh defaults win; no migration code).
- **D6 Cell content mapping**: `examType`/`examBody` render the projected strings
  verbatim (backend-owned aggregation — the frontend NEVER re-joins); the centered
  family gains `examType`; `examBody` rides the left secondary-ink family like the
  apply pair did.
- **D7 Tests**: the ops trio + popover + modal + hint messages (jsdom: aria-labels, the
  popover mount, message.info calls mocked); DEFAULT_ORDER-derived assertions follow the
  new order on both pages; the stored-seed relative-order assertions update to the new
  default; the key-bump assertions (fresh read wins, old-key record ignored).

## Risks / Notes

- The main spec's Worklist Page prose still carries the pre-sync column set (unarchived
  direct-change drift) — this change's deltas own the NEW behaviors; the archive sync
  merges them without rewriting the stale prose wholesale.
- The ops width grows 76 → 120 — the sticky-right shadow grammar and the hover
  `!important` overrides ride unchanged (geometry-only change).
- The 申请单 modal is a new leaf component INSIDE the worklist page module (no shared
  component extraction — one consumer today; extract when a second surface wants it).
