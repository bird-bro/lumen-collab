# Report — us-registration-wide-web Batch 3 (tasks 3.1–3.3): 列设置拖拽排序

## What was implemented
- The ops header's show/hide-only Dropdown (⚙ literal) is REPLACED by a `SettingOutlined`
  text icon-button (aria-label 列设置) opening a Popover (click, bottomRight) — the RCP
  TableHeader isomorph: title row 表头设置 + 重置 (`UndoOutlined`), 显示（拖拽排序） caption,
  the shown list, 隐藏 caption, the hidden list, and the fixed-note caption
  患者列常显 · 操作列固定右缘 · 顺序/显隐本地记忆.
- Rows: every toggleable row = `HolderOutlined` grab handle + label + antd Switch; the 患者
  row = `LockOutlined`, not draggable, switch disabled-checked (never hideable); hidden-section
  rows render a muted handle, no drag handlers. The ops column never lists.
- D3 state: `columnPrefs {order, hidden}` under the EXISTING `us-registration.columns` key.
  `order` = the full key permutation (患者 at slot 0, ops absent) — sections AND the table
  render as projections (`order.filter(shown)` / `order.filter(hidden)`), so a returning key
  re-enters at its stored slot and drag commits a full-key permutation.
- D4 drag: HTML5 DnD per the prototype script — `onDragStart/onDragOver/onDragEnd` (+ container
  `onDrop` preventDefault) on shown non-fixed rows; dragover live-inserts before/after by the
  pointer half (`getBoundingClientRect`); dragend reads the shown-section DOM order and commits
  via `normalizeOrder`. No drag library (package.json/pnpm-lock untouched).
- Reader migrations: absent record → defaults; new shape with either half alone → the absent
  half defaults (spec clause "absent order → default"); the landed flat `{key: boolean}` map →
  default order + hidden derived from truthy keys (patient/stale 孕检 keys degrade away). The
  first new write lands the new shape.

## TDD evidence
- RED: `pnpm test -- --run us-registration-page` → exit 1; 9 failed | 562 passed. All 9
  failures are the new batch-3 tests (⚙ still present at :2720; "Unable to find 表头设置";
  header Array(9) vs Array(8)). Log /tmp/us-web-b3-red.log. (Note: that invocation ran the
  whole suite — `pnpm test` already = `vitest run`, the extra `--run` mis-positions; the
  accidental full pass of the other 562 doubles as a no-regression sweep.)
- GREEN: `pnpm vitest run us-registration-page` → exit 0; 83 passed (83). Log
  /tmp/us-web-b3-final.log. `pnpm exec tsc --noEmit` → exit 0.
- One real bug caught by RED→GREEN: the legacy-map derivation hid the patient column when a
  legacy record carried `patient: true` (the landed render OR'd it — inert chrome); fixed by
  excluding 患者 in the legacy derivation (index.tsx:277-281).

## Files changed (anchors)
- `lumen-web/src/pages/us/registration/index.tsx`
  - :22,:24 imports (+HolderOutlined, +SettingOutlined, +useRef)
  - :220-286 module block: COLUMN_LABELS/COLUMN_BY_KEY/DEFAULT_ORDER/HIDEABLE_KEYS,
    `normalizeOrder` (:247), `readColumnPrefs` (:258)
  - :407 state swap `hiddenColumns` → `columnPrefs` (lazy `readColumnPrefs`)
  - :622-705 persist/toggle/reset + drag handlers + `renderColumnRow` (replaces the landed
    `persistColumns(next: Record<string, boolean>)`; its only caller died with the Dropdown)
  - :1578-1585 `wideCols` = order-minus-hidden projection (batch 2's render-from-list line)
  - :2104-2155 the ops `<th>` trigger: Popover content (title/reset/captions/sections/note)
- `lumen-web/src/test/us-registration-page.test.tsx`
  - :1 (+createEvent), :2612-2857 the batch-3 describe (9 tests + the `dragOver` clientY
    stamping helper :2693), removed the two landed Dropdown tests (:1309, :2137 — retired with
    the Dropdown; coverage absorbed by the new describe), updated the batch-2 header test's
    stale gear comment (:2034).

## jsdom DnD mechanics (pinned in tests)
- jsdom 30 has no DragEvent/DataTransfer; TL dispatches lowercase bubbling `'dragstart'/
  'dragover'/'dragend'` Events which React 18 binds (`dragStart`.toLowerCase()); `clientY`
  does NOT survive the Event constructor — the `dragOver(row, clientY)` helper stamps it via
  `createEvent.dragOver` + `defineProperty`. Rect zeros make clientY 0 = insert-before, >0 =
  insert-after — both halves asserted.

## Self-review
- Six Red areas + reset all covered by real behavior assertions (header data-col order, section
  projections, localStorage record shape, switch/disabled/draggable attributes, icon glyphs).
- Frozen zones untouched: page diff = exactly 6 hunks (imports, module block, state, helpers,
  wideCols line, ops th); qzone/compact/bench/Band A and the ★/▾ batch-5 zones have zero diff;
  package.json clean (no drag library); tokens only.
- `order` always holds all 8 keys via `normalizeOrder` on every read path and the dragend
  commit; sections project purely from it.

## Concerns
1. D3 shape tension: design.md D3's parenthetical says "患者 NOT in it" but the brief's Live
   behavior + self-review checklist say "order ALWAYS holds all 8 keys (sections project from
   it)" and the prototype's DEFAULT_COLS/`applyColumns` include 患者 in the permutation. I
   implemented the 8-key shape (checklist + prototype + full-key-permutation majority). If the
   coordinator wants the 7-key shape, the flip is localized to `normalizeOrder` + the reader.
2. The 重置 control rides `UndoOutlined` INSIDE the new popover only (allowed by the brief);
   batch 5 still owns the my-queries ★/▾ sweep — untouched.
3. `openspec/sdd/progress.md` shows a working-tree modification I did NOT make (parallel
   session/loop-state) — left alone.
