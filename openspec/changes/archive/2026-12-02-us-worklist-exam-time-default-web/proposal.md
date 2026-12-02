# us-worklist-exam-time-default-web

## Why

User ruling 2026-12-02, two items in one pass on the US workstation:

1. **The 诊断 page's day default anchors on 检查时间, not 登记时间.** `/us/worklist`
   mirrors the registration wide band, but the diagnostic queue is organized by exam
   day, not by order-creation day: with the create-time default, a pre-registered
   order created today but scheduled next week shows up in TODAY's queue while
   yesterday-created orders scheduled today do not — exactly the hole the
   COALESCE(booking_time, create_time) exam-time anchor was built to close. The
   2026-12-01 "day query IS create-time" ruling stays the REGISTRATION desk's rule
   (its shared date/datenav semantics keep bounding create time); the diagnostic
   surface gets its own anchor: the 检查时间 pair owns the today default, the
   登记时间 pair rides EMPTY. While flipping the anchor the band re-syncs to the
   registration band's CURRENT extras order — the worklist-only 检查项目 tail
   placement drifts from registration's relative order (the live-idiom rule: the
   mirror page rides the live idiom, never a snapshot).
2. **Bug: the registration band's 报告时间 / 申请时间 RangePickers lack the preset
   group.** Every other range pair in the band carries the 今天/昨天/近7天/近30天
   presets (the 2026-12-01 ask added the group to the lead 登记时间 pair and the
   检查时间 anchor already had it); the two extras pairs were missed. The user
   flagged 报告时间; 申请时间 carries the identical gap and gets the same fix.
3. **The extras tail order re-groups around the time picker (second-pass ruling,
   2026-12-02, both station pages).** The 报告 pair reads 报告时间 → 报告医生 and
   the 申请 trio reads 申请时间 → 申请医生 → 申请科室 — the time picker LEADS each
   cluster, matching the lead-pair grammar the band already uses for its day
   query. The key-field layer and the 登记时间/检查项目 slots are untouched.

## What Changes

- **Stack: lumen-web only** (2 page files + 2 test files; no backend files, no API
  contract change — the applyTime pair already rides the landed
  `us-order-query-extend` wire):
  - `src/pages/us/worklist/index.tsx`
    - Default filters flip (2026-12-02 ruling): `applyTimeStart`/`applyTimeEnd`
      carry the today full-day bounds; `createTimeStart`/`createTimeEnd` ride ''
      (不过滤). 重置 restores the flipped default.
    - Band lead swap: the 检查时间 RangePicker becomes key-field #1 (the lead pair
      owns the day default, the established grammar) with `allowClear` (a clear is
      an honest 不过滤 — the band owns the page's day query, no external datenav)
      and the preset group; the 登记时间 RangePicker demotes to the extras HEAD
      riding EMPTY (its presets and full-day-bounds handler unchanged).
    - Extras order syncs to the registration band's relative order: 登记时间 ·
      检查项目 · 报告时间 · 报告医生 · 申请时间 · 申请医生 · 申请科室 (检查项目
      leaves the stale worklist-only tail for registration's slot right after the
      time pair; the 2026-12-02 second-pass ruling groups each cluster
      时间-first).
    - The hardcoded `onApplyRangeChange`/`applyRangeValue` retire into the shared
      parameterized `onFilterRangeChange('applyTimeStart', 'applyTimeEnd')` (the
      semantics are identical — full-day bounds or an honest clear; only the
      key-union widens).
    - 报告时间 / 申请时间 pickers gain the preset group (the registration fix's
      mirror — the live-idiom sync rule).
    - Doc comments follow: the entry-state comment, the filter-field docs, the
      band JSX block, the load/reset comments, the saved-keys note.
  - `src/pages/us/registration/index.tsx`
    - 报告时间 / 申请时间 RangePickers gain `presets={rangePresets}` — the band's
      preset-group completion (defaults untouched: both pairs still ride EMPTY).
    - Extras tail order re-groups, 时间-first: 报告时间 → 报告医生, 申请时间 →
      申请医生 → 申请科室 (the 2026-12-02 second-pass ruling; the worklist extras
      mirror the same slots).
  - `src/test/us-worklist-page.test.tsx`
    - The open-fresh / 重置 tests flip: the wire carries the today 检查时间 bounds
      and EMPTY 登记时间 pair; the band's default view shows the 检查时间 lead with
      the 登记时间 pair parked in the extras (collapsed); the extras-expand test
      asserts the demoted pair.
  - `src/test/us-registration-page.test.tsx`
    - New test: the 报告时间 / 申请时间 pairs commit through the preset click
      (近7天 → the full-day week bounds on the wire), the house ghost-pairing
      idiom.

## Impact

- Spec deltas (`openspec/changes/us-worklist-exam-time-default-web/specs/`):
  - **MODIFIED** `web-us-station` → **Order List** (the preset-group completion in
    the band prose + the wide-query-zone scenario) — all 13 scenarios carried for
    the superset rule.
  - **MODIFIED** `web-us-station` → **Worklist Page** (the exam-time default, the
    lead swap, the extras order) — all 5 scenarios carried.
- No backend change (the anchor params already exist); no coordination doc (single
  stack); no component/visual prototype (existing-page edits skip).
- The registration desk keeps its create-time day default untouched — only the
  diagnostic surface flips.
