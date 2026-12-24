# Batch 4 report — us-registration-wide-web: 我的查询 Popover 化 (tasks 4.1–4.2)

## What was implemented
- D5 swap: the plain `★ 我的查询 ▾` trigger (index.tsx:1829-1840) became a click Popover
  (placement bottomLeft) hung off a `StarOutlined` + 我的查询 + `DownOutlined` caret Button
  (aria-label kept `我的查询`). Popover content: saved-filter rows (name click = apply +
  close; landed orange 默认 Tag on the default row; per-row 设默认 / 删除 text buttons wired
  to the landed `markDefaultSearch`/`removeSavedSearch` handlers unchanged), the empty state
  (暂无保存的查询) inside the popover, and the footer ＋保存当前条件 entry — literal ＋
  replaced by `SaveOutlined` — opening the SURVIVING save-name Modal (footer closes the
  popover first, as the landed footer did).
- The standalone 保存条件 button (index.tsx:1825-1827) DELETED (Red assertion).
- The my-queries Modal (searchListOpen, :3044-3090 with its list body) DELETED;
  `searchListOpen` state died, replaced by controlled `myQueriesOpen` (open + onOpenChange);
  the landed pre-fetch on open (`listFilters(PAGE_KEY)` before showing) moved into the
  popover's onOpenChange. `applySavedSearch`'s close line renamed with it.
- Persistence byte-identical: `createFilter/setDefaultFilter/deleteFilter` calls, the mount
  auto-apply effect, and `saveCurrentSearch` show ZERO diff lines (verified via grep on the
  diff); the only listFilters diff line is the moved prefetch's indentation.
- The save-name Modal (保存当前条件) survives verbatim (comment above it updated only).
- Batch-5 territory untouched: 更多条件 ▾/▴ and the preset labels 未动.

## TDD evidence
- RED: `cd lumen-web && pnpm test -- --run us-registration-page` → exit 1, 5 failed | 567
  passed (/tmp/us-web-b4-red.log). Batch-4 failures: rewritten 「saved searches persist…」
  (footer 保存当前条件 unfindable), 「trigger swaps to the StarOutlined popover…」 (保存条件
  button still present), 「popover lists saved filters…」 (no `.myq-pop` root → within() throw).
- GREEN: same command → exit 1, 3 failed | 569 passed (/tmp/us-web-b4-green.log) — all batch-4
  tests + the rewritten test pass; file-scoped `npx vitest run
  src/test/us-registration-page.test.tsx` → 85 passed | 1 failed (pre-existing only, below).
- tsc: `pnpm exec tsc --noEmit` exit 0 (/tmp/us-web-b4-tsc.log).

## Files changed (file:line anchors)
- `lumen-web/src/pages/us/registration/index.tsx` — :22 (SaveOutlined/StarOutlined imports),
  :403-405 (myQueriesOpen state), :740 (applySavedSearch close), :1826-1895 (Popover + trigger,
  保存条件 button gone), :3082-3083 (surviving save Modal comment), :3099 (Modal list deleted).
- `lumen-web/src/test/us-registration-page.test.tsx` — :1261-1312 (honest rewrite of the
  landed saved-searches test: save via footer, 设默认 via popover row; default auto-apply
  clause kept verbatim), :2858-3012 (new describe: trigger/icon/absence assertions, list
  rows + footer → name Modal, apply-composes-the-query).

## Self-review
- Scope: 7 diff hunks, both files only; the parallel us-order-edit surfaces (editState/
  banner/改单) have zero diff lines; batch 1-3 qzone/table/popover untouched.
- No literal glyphs in the new UI (★/▾/＋ dead; caret = DownOutlined icon component).
- jsdom rulings followed: behavior/presence assertions (Modal absence via `.ant-modal`,
  footer/rows presence); no overlay-close-on-animation assertions.
- No dead state (searchListOpen fully gone); tokens only; popover root carries the
  `.myq-pop` test hook (batch-3 `.clist` precedent).

## Issues / concerns (out of scope, pre-existing — not touched)
1. DETERMINISTIC pre-existing failure in the affected file: 「the dialog grays the full slot;
   the calendar marks day-level 余量 (D+1 floor)」 asserts today's date renders as a (disabled)
   button in the always-visible mini calendar — but today (2026-11-30) is month-end, tomorrow
   (12-01) opens DECEMBER's grid, where today is absent. Proven failing on HEAD via
   `git stash` of only my test diff (1 failed | 82 skipped). Date-boundary landmine; batch 5
   or a separate small fix should own it.
2. Two load-flakes seen once each across runs and GREEN in isolation (known 带载抖动 family):
   「the identity backfill derives the age fields…」 (us-registration-page) and 「renders the
   随访-style column set…」 (menus-page). No action.
3. Note: the `pnpm test -- --run us-registration-page` filename filter does not restrict —
   all 36 files run (menus-page ran and flaked). File-scoped npx run is the honest affected
   set.
