# Batch 5 report — us-registration-wide-web (tasks 5.0–5.2)

## What was implemented

- **5.0 (D+1 floor date-boundary fix): ALREADY LANDED BY A PARALLEL SESSION — verified, not re-done.**
  Commit `bd8a26e` ("the booking-dialog calendar test survives the month boundary",
  2026-11-30 09:46, "user-authorized hotfix during its verify" of us-order-edit-web)
  landed the exact month-gated form the brief prefers
  (us-registration-page.test.tsx:896-902: the today-cell disabled assert runs only when
  `dayjs().isSame(dayjs().add(1, 'day'), 'month')` — the display month holds today).
  Meaning kept: today-grayed asserted whenever the grid can show it; the tomorrow-floor
  asserts (enabled + 余 5) stay unconditional. Page behavior was always correct — test-side
  only, so no BLOCKED escalation was needed. My runs confirm it green (86/86 pre-batch).
- **5.1 RED — icon discipline tests** (us-registration-page.test.tsx:2998-3111, new batch-5
  describe, append-only — zero removed lines):
  - :3063 the DOM-wide literal-glyph scan — every text node in the rendered tree is scanned
    for ⚙/★/▾/▴ (attributes excluded; word-tags 急/占位/预约 stay text), in both the closed
    and the toggle-open state.
  - :3072 the toggle test — closed: a real `.anticon-down` component + plain text `更多条件`,
    no rotation; open: the icon's inline style flips to `rotate(180deg)` (the prototype
    `.xmore-link.open` idiom), label swaps to `收起条件`, aria-label stable.
  - :3092 the preset label pin — the panel reads 近7天/近30天 and the spaced 近 7 天/近 30 天
    are absent (the reviewer ruling: ONE form; the prototype's spaced labels lose).
- **5.2 GREEN — the swap + labels** (lumen-web/src/pages/us/registration/index.tsx):
  - :431-432 preset labels compacted to 近7天/近30天 (array only).
  - :1899-1912 the 更多条件/收起条件 toggle: literal `▾/▴` retired for `DownOutlined`
    (already imported, :22) with inline `transition: transform .2s` + `transform:
    rotate(180deg)` when open; open label 收起更多 → 收起条件 (prototype JS + the brief's
    更多条件/收起条件 pair). No production behavior change beyond the glyphs/label.
  - Verify-only (no edits): 保存当前条件 rides `SaveOutlined` (index.tsx:1885), 列设置 rides
    `SettingOutlined` (index.tsx:2218) — plus the batch-3/4 tests assert their icon classes.

## TDD evidence

- RED (before the index.tsx edits): `pnpm exec vitest run us-registration-page`
  → exit 1, `Tests  3 failed | 86 passed (89)` — exactly the three new tests:
  scan (`expected [ '更多条件 ▾' ] to deeply equal []`), toggle (`expected null to be
  truthy` — no `.anticon-down`), presets (`Unable to find ... 近7天`). Log
  /tmp/us-web-b5-red.log.
- GREEN: same command → exit 0, `Tests  89 passed (89)` (86 pre-existing incl. the 5.0
  landmine + 3 new). Log /tmp/us-web-b5-green2.log.
- `pnpm exec tsc --noEmit` → exit 0 (/tmp/us-web-b5-tsc2.log).
- Full suite NOT run (batch 6 owns it). NOTE: the brief's literal command
  `pnpm test -- --run us-registration-page` expands to 36 files/572 tests (pnpm passthrough
  quirk) — the file-scoped equivalent used above runs exactly the 1 file.

## Files changed

- lumen-web/src/pages/us/registration/index.tsx:431-432, 1899-1912 (16 insertions, 3 deletions — the two hunks above only)
- lumen-web/src/test/us-registration-page.test.tsx:2998-3111 (117 appended lines, append-only)

## Self-review

- Glyph sweep: `grep ⚙★▾▴ lumen-web/src/pages/us/registration/index.tsx` → zero hits
  (comments included).
- Frozen surfaces: test diff removes nothing; batches 1-4 surfaces untouched except the
  toggle + preset labels; the parallel us-order-edit files untouched; no new dependencies.
- Rotate rides class-free inline tokens (transition + transform), antd icon only — no
  keyframe library.
- The scan asserts real DOM text-node absence (attributes don't count) in both toggle states.

## Issues / concerns

1. **5.0 overlap (informational)**: a parallel verify session committed the 5.0 fix
   (bd8a26e) and the us-order-edit archive (0cba5d0) at 09:46-09:51, mid-session; my first
   (baseline) run executed their in-progress file and reported 2 failures that are stale by
   the final tree. Current HEAD reproduces none of them. No double-fix was made.
2. **New describe is self-contained**, incl. a `listSlotOptions` stub: the page's mount
   effect (index.tsx:890) pre-queries slot options on every mount; a `-t`-filtered solo run
   would otherwise hit the bare auto-mock (`undefined.then`). Inherited one-shot mocks from
   earlier describes do not survive filtered runs.
3. **jsdom finding worth remembering**: a FRESH RangePicker does not open via
   mouseDown+focus alone; the commit-cycle + reopen pattern (the batch-1 `commitRange`
   idiom) engages it — the preset test mirrors that proven pattern.
4. `openspec/sdd/progress.md` carries uncommitted parallel-session ledger rows (verify +
   archive of us-order-edit) — not mine, left untouched for the coordinator.
5. The brief's count "85/85 + the new ones" was stale — the file had 86 tests before this
   batch (86 + 3 = 89).
