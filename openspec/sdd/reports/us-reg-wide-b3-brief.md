# Brief — us-registration-wide-web Batch 3: 列设置拖拽排序 (tasks 3.1–3.3)

Change: `openspec/changes/us-registration-wide-web` (SDD, frontend only). Work from repo root;
all edits under `lumen-web/`. Do NOT commit. Batches 1-2 are committed on dev-US — build on HEAD.
Batch 2 landed the keyed `WIDE_COLUMNS` architecture (module const, `data-col` on th/td, render
from the hidden-filtered list) — this batch makes that list ORDERABLE + the popover.

## Task (tasks.md §3)
- 3.1 Red: the ops header renders `SettingOutlined` (the ⚙ literal dies with the Dropdown it
  belonged to — this batch's trigger replaces it); the popover shows the 显示段 (each toggleable
  row a `HolderOutlined` drag handle + label + visibility switch; the 患者 row FIXED with
  `LockOutlined`, not draggable, never hideable) + the 隐藏段 + 重置; dragging reorders the table
  columns; toggling moves rows between sections and hides/shows columns; the state persists as
  `{order, hidden}` and rehydrates (absent `order` → the default order).
- 3.2 Green: build the popover per design D4 (HTML5 DnD on the popover rows, page-local, NO drag
  library); replace the landed show/hide-only Dropdown entirely.
- 3.3 重置 restores the default order/visibility and re-renders the table.

## Design (design.md D3/D4, binding)
- **D3 state**: the localStorage record under the EXISTING key `us-registration.columns`
  (`COLUMNS_KEY`) changes shape to `{order: string[], hidden: string[]}` — `order` = the hideable
  column keys in display order (patient NOT in it — pinned first; ops NOT in it — pinned last),
  `hidden` = the hidden subset. The READER is backward-compatible: an absent/legacy record (the
  landed flat `{key: boolean}` map) falls back to the default order and derives `hidden` from the
  legacy truthy keys — a free migration, no data rewrite. On the FIRST write the new shape lands.
- **D4 drag**: HTML5 DnD — React synthetic `onDragStart/onDragOver/onDragEnd` (+`onDrop`
  preventDefault) on the shown-section rows; `draggable` only on non-fixed rows; dragover
  inserts before/after by pointer half (`getBoundingClientRect`); dragend commits the new order
  (read the shown-section DOM order) → setState + persist + the table re-renders reordered.
  `HolderOutlined` handle (cursor grab), `LockOutlined` on the fixed 患者 row.
- **Trigger**: the landed ops-header Dropdown (the ⚙ Button + menu) is REPLACED by a text icon
  Button (`SettingOutlined`, aria-label 列设置) opening a Popover (trigger click, placement
  bottomRight) with the RCP TableHeader structure: title row 表头设置 + 重置 (UndoOutlined? NO —
  batch 5 owns the remaining glyph sweep; a text 重置 or ReloadOutlined is acceptable ONLY inside
  this new popover — keep it token-styled and icon-component-based), 显示（拖拽排序） caption, the
  shown list, 隐藏 caption, the hidden list, and the fixed-note caption (患者列常显 · 操作列固定
  右缘 · 顺序/显隐本地记忆).
- **Live behavior**: toggling a shown row → it moves to 隐藏段 AND its column hides
  (`hiddenColumns` semantics preserved); toggling a hidden row → returns to the shown list at its
  position (the order keeps the key's slot; a returning key re-enters at its stored order slot —
  simplest: `order` ALWAYS holds all 8 keys, `hidden` is the visibility subset; sections render
  `order.filter(shown)` / `order.filter(hidden)`; drag reorders within the shown projection and
  commits the full-key permutation).
- **Table render**: `wideCols` (batch 2) becomes order-aware: patient first, then `order.filter(shown)`,
  ops last. Keep `data-col` keys.

## Prototype authority (interaction + structure)
`docs/prototypes/us-registration-wide-list.html` §贰② — the popover mock (title/reset/captions/
two sections/fixed note) and its script block prove the exact DnD + toggle semantics in jsdom
(shown/hidden section moves, live column hide, reset restores).

## House rulings
- Frozen: everything except the ops-header trigger block, the columns state/persist helpers, the
  wide table's render-from-list line, and tests. The qzone, the compact branches, the bench form
  stay untouched.
- Batch 5 owns the ★/▾ glyph sweep (my-queries trigger + 更多条件) — do NOT touch those here.
  The ⚙ dies in THIS batch only because its Dropdown is being replaced wholesale.
- jsdom DnD: testing-library `fireEvent.dragStart/dragOver/dragEnd` (bubbling) on the row
  elements; the prototype's script is the reference for the handler contract.
- Tokens only; antd icons only (HolderOutlined/LockOutlined/SettingOutlined are the new set).
- The delta anchors: spec scenarios「Column settings drag-sort, hide, and reset」+「The wide state
  keeps the icon discipline」(the 列设置/SettingOutlined/HolderOutlined/LockOutlined clauses).

## Verify
- `cd lumen-web && pnpm test -- --run us-registration-page` → /tmp/us-web-b3-*.log; RED first,
  GREEN after; `pnpm exec tsc --noEmit` exit 0. No full suite (batch 6).

## Report
Write `openspec/sdd/reports/us-reg-wide-b3-report.md` (<80 lines): implemented, RED/GREEN
commands + exits + counts, files changed (file:line), self-review, concerns.
Reply status line: DONE | DONE_WITH_CONCERNS | BLOCKED | NEEDS_CONTEXT.
