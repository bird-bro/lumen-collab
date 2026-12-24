# Brief — us-registration-wide-web Batch 7: 宽表横向滚动 + 操作列钉右 + EIS 列序 (tasks 7.1–7.3)

Change: `openspec/changes/us-registration-wide-web` (SDD). Work from repo root; edits under
`lumen-web/`. Do NOT commit. Batches 1-5 + the amendment are committed; HEAD carries the
keyed WIDE_COLUMNS table (batch 2), the drag popover (batch 3), the my-queries popover
(batch 4), the icon discipline (batch 5). The backend `registrarName` field is LIVE
(us-order-registrar-column, committed 2026-11-30) — the wire carries it per row.

## Task (tasks.md §7)
- 7.1 Red: the wide table scrolls HORIZONTALLY when narrow (each data column a min-width;
  never squeeze-to-fit); the 操作 column pins right via `position: sticky; right: 0` over
  an opaque backdrop with a left shadow divider — asserted on BOTH the header cell and the
  body cells; the pinned column stays out of the drag set (the batch-3 invariant holds).
- 7.2 Green: the column set gains 检查医生 (`registrarName` — the row's field, the em dash
  when null) / 报告医生 / 报告时间 (CONSTANT "—" placeholders — no wire field exists until
  the report workflow proposal lands); 检查项目 narrows (max-width + ellipsis, the wide
  value already rides `title`? add the ellipsis affordance); the DEFAULT order follows the
  EIS layout: 患者/检查项目/检查室/状态/检查号/检查医生/检查时间/报告医生/报告时间/创建时间/
  临床诊断/操作; the 列设置 popover list syncs (the new keys join `order` + COL_LABELS).
- 7.3 The pinned ops header cell keeps the 列设置 trigger usable while scrolled (no scroll
  trap; the trigger rides the pinned header).

## Design (design.md D8, binding)
- **Horizontal scroll**: give every data column a min-width (the EIS-ish proportions —
  检查项目 NARROW: max-width ~150 + ellipsis; 患者 min 150; 检查室 90; 状态 78; 检查号 110;
  检查医生 90; 检查时间 118; 报告医生/报告时间 70 each; 创建时间 90; 临床诊断 min 120;
  操作 76). The `<table>` keeps `width: 100%` but the columns' min-widths force the
  overflow when the viewport is narrow → the scroll container (`.tscroll`, batch 2's
  sticky-header wrapper) scrolls horizontally.
- **The pin**: `position: sticky; right: 0` on the ops TH + every ops TD, over an OPAQUE
  composite (the batch-2 `stickyHeadStyle` pattern — backgroundColor under a gradient
  overlay; for body cells use the row's own background family: colorBgContainer + the
  gradient tint, so stripes/hover never bleed through). A left divider:
  `boxShadow: -1px 0 0 <border token>` (or the −6px soft shadow, your call — tokens only).
  The vertical sticky (top: 0) on the ops TH composes with the horizontal pin (both offsets).
- **The placeholders**: 报告医生/报告时间 cells render '—' for every row (no wire field);
  they exist so the EIS positions are visible and the report workflow fills them later.
  Their keys (reportDoc/reportTime) join the drag/order machinery normally.
- **检查医生**: read `row.registrarName` (the wire field); null → '—'.

## House rulings
- The parallel us-order-edit surfaces + batches 1-6 (except the wide-table branch + the
  columns module + tests) stay untouched.
- Tokens only (no hex); antd icons only; tests stub at the seam — the mocked row fixtures
  gain `registrarName` where needed; the placeholders need NO wire field.
- jsdom: the sticky/scroll assertions read inline styles (the batch-2 sticky-header test
  precedent — cssstyle normalization); the horizontal-scroll assert = the min-widths +
  the table's overflow-x behavior is NOT jsdom-testable (assert the styles that CAUSE it:
  min-widths on the cells + sticky right on the ops cells).
- The delta anchors: scenarios「The wide table scrolls horizontally with the ops column
  pinned」+「The wide columns follow the EIS layout with the registrar pair」.

## Verify
- `pnpm exec vitest run us-registration-page` (the honest affected-set command — the
  `pnpm test -- --run` passthrough runs everything, batch-5 finding) → /tmp/us-web-b7-*.log;
  RED first, GREEN after; `pnpm exec tsc --noEmit` exit 0. No full suite (batch 6 re-verify
  comes after batch 8).

## Report
Write `openspec/sdd/reports/us-reg-wide-b7-report.md` (<80 lines): implemented, RED/GREEN
commands + exits + counts, files changed (file:line), self-review, concerns.
Reply status line: DONE | DONE_WITH_CONCERNS | BLOCKED | NEEDS_CONTEXT.
