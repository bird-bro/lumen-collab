# Report — us-registration-wide-web Batch 2: 宽表 9 列重组 (tasks 2.1–2.3 + carry-over 1.4)

Status: DONE

## What was implemented

Task A (1.4 meter parity) — `loadCounts` (index.tsx:388-410) now sends the SAME composed
conditions the page query sends: the five snapshot/jsonb keys (patientName/patientId/
patientSource/cardNo/examItemName) + `roomId` (`filters.roomId ?? undefined`) + the effective
anchor range (set `filters.applyTimeStart/End`, else the shared date's full-day bounds), with
the keyword behavior kept and no status filter (the meter IS per-status). Deps updated to
include `filters`.

Task B (2.1–2.3) — the wide `<table>` branch reworked per D3/D7 (index.tsx:1770-1866):
- D3 keyed columns: new module const `WIDE_COLUMNS` (index.tsx:95-113) —
  patient/items/examRoom/status/accessionNo/examTime/createTime/note, 患者 pinned first
  (no hide guard), ops pinned last; thead+tbody render from `wideCols` (the 列设置-filtered
  list) with `data-col` keys on th/td; per-key cell style/content helpers
  (`wideCellStyle`/`wideCellContent`, index.tsx:1216-1290). The hand-built `<table>` stays.
- 9 headers exactly: 患者/检查项目/检查室/状态/检查号/检查时间/创建时间/临床诊断/操作 —
  急诊/孕检 columns retired (急诊 rides patient line 2 after the source; 孕检 rides the
  items cell's cyan `token.colorInfo` suffix); 类别 retired (reads through 检查时间 — the
  `categoryTag` fn removed; its only consumer was the wide status cell).
- D7 time columns: 检查时间 = `formatStamp(row.bookingTime || row.createTime, 'YYYY-MM-DD HH:mm')`,
  创建时间 = `formatStamp(row.createTime, 'YYYY-MM-DD HH:mm')` (mono cells).
- Two-line patient cell: line 1 = 姓名 + 性别·年龄 (card's genderAge derivation pattern);
  占位 snapshot (name null) renders dimmed 无名氏 + dashed 占位 tag; line 2 = 就诊卡号 +
  来源 + the `emgTag` red 急 AFTER the source; no patId anywhere in the cell.
- Row stripe (duplicated, NOT lifted): `rowStripe(row)` (index.tsx:1200-1205) mirrors the
  card's hue map + CANCELLED hatch; rows carry `data-stripe` (hue or 'hatch') + CANCELLED
  dimmed at opacity 0.55; the 3px bar rides the first cell (`position: relative` + absolute
  span). The frozen card branch keeps its own inline derivation (untouched).
- Sticky header: every `thead th` inline `position: sticky; top: 0; zIndex: 2` over the
  thStyle fill. Hover fill: `.us-otable > tbody > tr:hover > td { background: token.colorPrimaryBg }`
  via a page-scoped `<style>` injection (tokens, no hex, no new global file).
- 2.3 列设置 sync: Dropdown items = the 9-column reality (孕检/急诊 removed, 检查时间
  added); the landed show/hide mechanics + `us-registration.columns` record unchanged
  (removed keys' stored entries are harmless orphans); empty-state colSpan now computes
  `wideCols.length + 1`.

## TDD evidence

- RED: `pnpm test -- --run us-registration-page` → exit 1; 9 failed | 542 passed. All 8 new
  tests failed for the right reasons (e.g. meter "expected undefined to be '张'"; headers
  landed 10-col array mismatch; 占位/检查时间/stripe hooks absent). Log: /tmp/us-web-b2-red.log.
  The 9th failure ('identity backfill…', birthdate block) was a known full-load flake —
  passes in isolation (exit 0), predates this batch, unrelated file region.
- GREEN: `pnpm exec vitest run src/test/us-registration-page.test.tsx` → exit 0; 66 passed | 0
  failed. Log: /tmp/us-web-b2-green3.log. (Two RED→GREEN test-side fixes: ops th textContent
  includes the ⚙ chrome literal — stripped in the assertion; fixture gender uses dict detail
  code 100401. Both documented in the test.)
- `pnpm exec tsc --noEmit` → exit 0. Log: /tmp/us-web-b2-tsc.log.
- A full-suite run (36 files) observed one random unrelated-file flake (menus-page; passes
  isolated, 17/17) — the known 带载抖动 family; batch 6 owns the full suite.

## Files changed

- lumen-web/src/pages/us/registration/index.tsx
  - :95-113 WIDE_COLUMNS const; :388-410 loadCounts; :1191-1290 wide helpers (rowStripe/
    wideCellStyle/wideCellContent; categoryTag removed); :1292-1294 wideCols; :1770-1866
    wide branch rework + Dropdown items sync
- lumen-web/src/test/us-registration-page.test.tsx
  - :1867-2157 new describe (meter parity + 7 wide-table Red tests); :624-651 the category
    test updated (wide tag retired; booked slot reads through 检查时间) — mandated by the
    delta scenario

## Self-review

- All five Red assertions + meter parity + Dropdown sync covered; real-behavior assertions
  via mocked pageOrders rows through rendered DOM.
- Tokens only (colorPrimaryBg/colorInfo/colorTextTertiary/colorBorder/…); no new glyphs (⚙
  stays for batch 5).
- Zero edits outside the allowed surface: git hunks confirm the compact branch, Band A
  chips, qzone, bench form, dialogs untouched; stripe logic duplicated not lifted.
- Batch-1 tests (qzone) and the 检查室 column-indexed test pass unchanged.

## Concerns

- The load-flake family hit two unrelated files across runs (birthdate, menus) — both green
  isolated; no action for this batch, but the verify window discipline (memory: shared test
  server hazards) still applies at batch 6.

## Fix round 1 (coordinator review: NEEDS_FIXES → fixed)

- **Fix 1 — meter parity gap (accessionNo)**: `loadCounts` now also sends
  `accessionNo: filters.accessionNo` (index.tsx:395) — the meter arg set now equals the page
  query's condition keys minus pageNum/pageSize/status (diffed: 检查号 + the five
  snapshot/jsonb keys + roomId + keyword + the anchor range). Red→Green assertion added to
  the meter test (sets 检查号条件 'US2600', asserts the statusCounts arg).
- **Fix 2 — sticky header bleed-through**: the wide thead th composes an OPAQUE backdrop —
  `backgroundColor: token.colorBgContainer` UNDER a `linear-gradient(colorFillQuaternary,
  colorFillQuaternary)` overlay (`stickyHeadStyle`, index.tsx:1296-1305) — applied ONLY to
  the wide thead th (ops th included); `thStyle` stays translucent for the non-sticky
  picked/dialog tables. Tokens only; the prototype's opaque tinted-white head without hex.
  Red→Green assertion added to the stripe/sticky test (backgroundImage contains
  linear-gradient + backgroundColor equals colorBgContainer normalized through a detached
  cssstyle probe — jsdom serializes hex as rgb()).
- One self-caught gate: the fix comment originally cited the prototype's hex tint — the
  hex-scan discipline test caught it; reworded (no hex outside src/theme).

### TDD evidence (fix round 1)

- RED: `pnpm exec vitest run src/test/us-registration-page.test.tsx` → exit 1; 2 failed | 64
  passed — meter "expected undefined to be 'US2600'"; sticky "expected 'none' to contain
  'linear-gradient'". Log: /tmp/us-web-b2-fix1-red.log.
- GREEN: `pnpm test -- --run us-registration-page` → exit 0; **36 files passed | 552 tests
  passed** (incl. hex-scan + the two full-run flake files re-verified isolated: room-page +
  us-registration, 83/83, exit 0 — /tmp/us-web-b2-fix1-iso.log). Log: /tmp/us-web-b2-fix1.log.
- `pnpm exec tsc --noEmit` → exit 0. Log: /tmp/us-web-b2-fix1-tsc.log.

### Files touched in fix round 1

- index.tsx:395 (accessionNo in loadCounts); index.tsx:1296-1305 stickyHeadStyle + the two
  th spreads (index.tsx:1818-1826)
- test:us-registration-page.test.tsx — meter test (+检查号 set/assert), stripe/sticky test
  (+opaque backdrop assertions), antd `theme` import for getDesignToken
