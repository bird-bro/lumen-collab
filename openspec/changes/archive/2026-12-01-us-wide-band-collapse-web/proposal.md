# us-wide-band-collapse-web

## Why

User ruling 2026-12-01 on `/us/registration` (two polish asks in one pass):

1. **The wide query band folds again.** The 2026-11-30 always-visible single-row band
   renders all 14 conditions on one wrapping flow; on a workstation screen the second
   line is noise the operator does not want by default. The 伸展 feature returns: the
   band defaults to ONE row (the six key fields), and a `更多条件` toggle expands /
   collapses the second layer. The 2026-11-30 fixed field ORDER is preserved — the two
   layers are contiguous slices of it.
2. **The compact datenav chevrons are pseudo-glyphs.** The 上一日 / 下一日 buttons render
   the literal `‹` `›` characters: the punctuation ink is small and sits below the
   optical center (baseline-anchored), exactly the defect the 2026-11-27 ruling already
   retired for the wide-state controls (literal ⚙ ★ ▾ ▴ glyphs retired). They become
   real `@ant-design/icons` chevrons.

## What Changes

- **Stack: lumen-web only** (2 files; no backend files, no API contract change — the
  other stack has no files in Scope):
  - `src/pages/us/registration/index.tsx`
    - Wide query zone → ONE RCP-style responsive field grid (final form, user asks
      2026-12-01: the RCP `plus-search` pattern — the fields AND the action cell
      share ONE auto-fill grid, so the 查询/重置/我的查询/更多条件 cluster occupies
      the next free cell after the fields: no reserved side column, no blank area
      below the buttons). Cells are uniform and generous — `minmax(380px, 1fr)`
      keeps every cell ≥ 380px at ANY viewport so the full-date range controls
      always clear the 2026-11-30 280px evidence floor (the span-2 mechanism is
      retired; 1920 shows the RCP xl rhythm: 4 fields per row, controls ≈ 378px).
      The label pins at 4em (tracks the 18px `token.fontSize` — a 56px pin squeezed
      the 4-char labels). Default view = the user's six key fields (登记时间 leads
      the row ruling, 检查室 / 检查号 / 影像号 / 患者姓名 / 就诊卡号) + the action
      cell; the extras (检查时间 anchor with its 今天/昨天 presets + 来源 → 申请科室)
      ride behind the restored `更多条件 ▾ / 收起更多 ▴` icon-chip toggle, collapsed
      by default — the anchor keeps filtering through the shared-date state while
      parked. The fixed field order holds within each layer.
    - Compact datenav 上一日 / 下一日 (and the popover 跳转上一月/下一月) `‹`/`›`
      text buttons → `LeftOutlined` / `RightOutlined` icon buttons (16px on the datenav
      pair, antd-centered — no more baseline sag).
  - `src/test/us-registration-page.test.tsx`
    - The always-visible test (2026-11-30) is rewritten twice, finally for the RCP
      grid: default = the six key fields + the in-grid action cell + the toggle,
      extras absent; expand renders all 14 in the fixed order; collapse hides the
      extras again.
    - The interactions touching second-layer fields (including the 检查时间 anchor
      family: presets/defaults/preset-label tests) and the placeholder-inventory scan
      open the extras first.
- **Spec sync**: the `web-us-station` Order List prose carries the 2026-11-30
  always-visible ruling — amended manually at archive (场景取代走手工同步 + 划线留史
  precedent; no delta specs in this change).

## Impact

- Affected tests: `us-registration-page.test.tsx` (1 rewritten, 6 pre-toggled, datenav
  anchors unchanged — aria-labels survive the icon swap).
- Verification: page test file green + `pnpm build` (tsc) green; visual confirm by the
  user, then archive with `--skip-specs` + manual prose sync.
