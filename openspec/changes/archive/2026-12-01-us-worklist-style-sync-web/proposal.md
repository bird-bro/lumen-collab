# us-worklist-style-sync-web

## Why

The registration desk picked a fresh batch of style refinements on 2026-12-01 (the
outlined RCP `.common-tag` patient-source port, the card-head rework), and the
registration wide table already carries the standing stripe grammar (dict-1031 hue bar
on the first cell, CANCELLED diagonal hatch + row dim — web-us-station § Order List,
"The wide table carries the 9-column rework"). The `/us/worklist` spec mandates the page
ride the registration wide-state idiom's LIVE form ("no divergent styling" — § Worklist
Page), but the worklist table still renders the pre-refinement look: 来源 as plain
tertiary text, no row state stripe, no cancelled hatch/dim, and the 急 chip without its
tooltip. Side by side the two station tables read as different generations.

## What Changes

- **Stack: lumen-web only** (2 files; no backend files, no API contract change — the
  other stack has no files in Scope):
  - `src/pages/us/worklist/index.tsx`
    1. The patient-source tag → the outlined RCP `.common-tag` port (the 2026-12-01
       registration pick): colored text + matching currentcolor border, transparent
       fill, 20px tall, radius 4; hues `门诊 #ffa05c / 住院 colorPrimary / 体检
       #60aba9 / 急诊 colorError`, unmapped sources fall back to plain tertiary text;
       the font inherits the table scale (the "来源字体不要变小" ruling — no size pin).
       Applies at the patient cell line 2 AND the 来源 column cell.
    2. The wide-table stripe grammar (the registration wide idiom the worklist spec
       already points at): each row's first cell carries a 3px left stripe riding the
       dict-1031 tag hue; CANCELLED rows render the diagonal hatch with the row dimmed
       (opacity 0.55); the `<tr data-stripe>` attribute anchors the assertions.
    3. The patient line-2 急 chip wraps `<Tooltip title="急诊">` (the registration wide
       cell keeps the tooltip — the worklist mirror picks it up).
    4. Empty-state copy syncs to the registration unification: 当日暂无诊断单 →
       暂无诊断单.
  - `src/test/us-worklist-page.test.tsx`
    - New: the stripe grammar test (the REGISTERED row rides the blue hue bar, the
      CANCELLED row hatches + dims) and the outlined source tag test (border + hue +
      20px chrome on the 门诊 instances, patient line 2 AND the 来源 column).
- **Follow-up ask 2026-12-01 (user review round 2 — the band anatomy ride-along)**:
  the user compared the live pages and flagged three structural divergences the
  style sync missed:
  1. **ONE rail card.** The worklist rendered three separate `bandSurface` cards
     (chips band / query band / table band) separated by ConsolePage gaps; the
     registration wide state stacks the tinted head, the white query zone, the
     table area and the pager foot inside ONE card with hairline dividers. The
     worklist now renders the same `data-rail-card` surface.
  2. **The action cell rides LAST.** The worklist put the 查询/重置/我的查询/更多条件
     cell between the six fields and the extras; the registration DOM order is
     fields → extras → actions, so the collapsed default puts the cell after the
     six fields and the expanded state puts it last. The extras block moved before
     the action cell.
  3. **The auto-refresh switch.** The registration board pick (2026-12-01, default
     ON, the 30s interval re-running the current page + the meter) had no worklist
     mirror. The switch now rides the tinted head right of the chips (the
     registration wide railHead idiom), with the same 30s interval semantics.
  The interval-clock behavior is NOT clock-tested (the idiom source's suite tests
  presence/placement only — the switch contract + the verbatim interval mirror
  carry the semantics).
- **Spec sync**: the `web-us-station` § Worklist Page prose carries the stripe/source-tag
  clauses — amended manually at archive (the us-wide-band-collapse-web precedent: small
  web changes sync prose by hand, no delta specs).

## Impact

- Affected tests: `us-worklist-page.test.tsx` (2 new; the existing assertions survive —
  the tag renders the same text, the two-line patient cell anatomy is unchanged).
- Verification: page test file green + `pnpm build` (tsc) green; visual confirm by the
  user, then archive with `--skip-specs` + manual prose sync.
