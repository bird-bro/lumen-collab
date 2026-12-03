# console-station-table-web

## Why

User direction 2026-12-03 (patient-archive-page-sync 归档后): the OTHER console pages
follow the station table grammar (其他控制台页跟车站表格语法). The station list grammar
(us-otable: the two-line/centered families, sticky opaque-composite header, injected
row-hover fill, fixed width+minWidth double-pinned columns with the horizontal
scrollbar as the release valve, default fonts, the 没有数据不要显示 blank-cell rule) is
now the project's list standard; the console pages still render the pre-station AntD
`ConsoleTable` chrome. 15 consumers surveyed: 13 FLAT tables + 2 TREE tables (menus,
exam-body — the latter also rides selectedRowKey/onRow; dicts rides selectedRowKey/onRow
for master-detail).

## What Changes

- **Stack: lumen-web only** — a shared additive component + per-page migrations in
  batches; no API contract change:
  1. **`console-shell.tsx` ADDITIVE**: `ConsoleStationTable` + `ConsoleStationColumn` —
     the station grammar generalized (ConsoleTable stays byte-identical until every
     page migrates, then a separate cleanup retires it): sticky opaque-composite
     header, the injected row-hover fill, `tableLayout fixed` + `width max-content` /
     `minWidth 100%` inside the clipping station card, columns carrying
     `{ key, title, width, align, ink, nowrap, render }` (width+minWidth double-pinned;
     align left/center; ink default/secondary/tertiary — the cell families), the
     sticky-RIGHT ops column (ConsoleActionColumn verbatim + the refresh glyph in the
     header, the console idiom), `selectedRowKey` highlight (a data-selected rule after
     the hover rule), `onRow` passthrough, the first column pinned LEFT by default
     (`pinnedFirst`), the plain tertiary empty row, `Spin` loading. NO row stripe
     anywhere (the no-data rule — a stripe needs per-row hue data).
  2. **Batch 1 (this pass)**: the flat read/action pages `logs` / `users` / `roles`
     migrate onto the component — columns convert to the station metadata (comfortable
     fixed widths, the centered stamp families at DEFAULT font), tests flip the
     console-table DOM probes to the station probes.
  3. **Batch 2**: `deps` / `device` / `room` / `number-rule` / `exam-method` /
     `exam-slot` / `exam-item` / `rep-template` (the same mechanical swap).
  4. **Batch 3**: the master-detail/tree pages `dicts` (selectedRowKey + onRow click) /
     `exam-body` (tree + selection) / `menus` (tree) / `orgs` — the tree pages need
     the hand-rolled expand/indent design BEFORE they migrate (the station grammar has
     no tree idiom yet); they stay on ConsoleTable until their sub-design lands.
- Each migrated page keeps its three-panel console chrome (ConsoleToolRow /
  ConsolePage / ConsolePagination); only the LIST block rides the station grammar.
- Spec sync: `web-system-console` prose (the shared-table chrome paragraph) hand-synced
  at archive; the no-data rule's blank-cell wording rides the migrated pages' prose.

## Impact

- No API/schema change; an additive shared component + existing-page edits (prototype
  skip — the patients page already user-confirmed the grammar).
- Per-batch visual confirm gates the next batch (the established flow); the tree batch
  carries its own design checkpoint.
- Parallel dirty-workspace commit discipline applies (explicit path adds only).
