# Brief — us-registration-wide-web Batch 5: icon 扫尾 + 预设标签 + D+1 floor 修复 (tasks 5.0–5.2)

Change: `openspec/changes/us-registration-wide-web` (SDD, frontend only). Work from repo root;
all edits under `lumen-web/`. Do NOT commit. Batches 1-4 are committed — build on HEAD.
NOTE: the parallel us-order-edit surfaces are COMMITTED history — never touch them.

## Tasks
- **5.0 (carry-over, batch-4 review ruling) — the D+1 floor date-boundary fix**: the booking-dialog
  test 「the dialog grays the full slot; the calendar marks day-level 余量 (D+1 floor)」 asserts
  TODAY's date renders as a calendar button — on month-end (proven 2026-11-30) tomorrow opens the
  NEXT month's grid where today is absent, so the assert fails deterministically. Fix the
  ASSERTION (one of): anchor the disabled-cell assert on TOMORROW's date cell (already rendered by
  the D+1 floor), or gate the today-cell assert on the calendar's anchor month containing today.
  No production code change expected — this is a test determinism fix; if it turns out production
  code renders wrong, STOP and escalate (BLOCKED) instead of changing behavior.
- **5.1 Red — the icon discipline**: no wide-state control carries the ⚙/★/▾/▴ literals; the
  remaining literals live in the 更多条件 toggle (the landed `▾/▴` text) — assert it renders
  `DownOutlined` and ROTATES when open (the delta scenario「The wide state keeps the icon
  discipline」: DownOutlined rotating); assert a DOM-wide scan of the wide-state controls finds no
  ⚙/★/▾/▴ text nodes.
- **5.2 Green — the glyph swap + preset label unification**: the 更多条件/收起条件 toggle swaps its
  literal chevron for `DownOutlined` with a CSS rotate (the prototype's `.xmore-link.open` idiom —
  transform 180° when open, transition .2s); unify the preset labels to the DELTA TEXT form
  近7天/近30天 (the reviewer ruling: pick ONE form so the verify text-match can't trip — the delta
  scenarios say 近7天/近30天 compact, so the PROTOTYPE's spaced labels lose; update the
  batch-1 preset array + any test asserting the spaced form). 保存当前条件 already rides
  SaveOutlined (batch 4); 列设置 rides SettingOutlined (batch 3) — verify-only, no edits.

## House rulings
- Frozen: everything else (the parallel feature, batches 1-4 surfaces except the toggle + preset
  labels + the one test).
- The 5.0 test fix must keep the test's MEANING (the D+1 floor = today grayed/note + tomorrow
  floor); a weakened assert (deleting the today-cell check outright) is a test weakening — prefer
  the month-gated form so the fact stays asserted on non-month-end days.
- Tokens only; antd icons only; the rotate via a class/style (no keyframe library).

## Verify
- `cd lumen-web && pnpm test -- --run us-registration-page` → /tmp/us-web-b5-*.log; RED first
  (5.1's scan + rotate asserts fail against the literals), GREEN after — AND the file-scoped run
  must be FULLY GREEN now (85/85 + the new ones; the landmine is fixed).
- `pnpm exec tsc --noEmit` exit 0. No full suite (batch 6).

## Report
Write `openspec/sdd/reports/us-reg-wide-b5-report.md` (<80 lines): implemented, RED/GREEN
commands + exits + counts, files changed (file:line), self-review, concerns.
Reply status line: DONE | DONE_WITH_CONCERNS | BLOCKED | NEEDS_CONTEXT.
