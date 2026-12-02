# Tasks: us-worklist-exam-time-default-web

## 1. Red — tests first

- [x] 1.1 `us-worklist-page.test.tsx`: flip the open-fresh test — the wire carries
      `applyTimeStart/End` = today bounds + `createTimeStart/End` = ''; the default
      band shows the 检查时间 lead and NO 登记时间条件 (extras collapsed)
- [x] 1.2 `us-worklist-page.test.tsx`: flip the 重置 test to the flipped defaults;
      the extras-expand test asserts the demoted 登记时间 pair
- [x] 1.3 `us-registration-page.test.tsx`: new test — the 报告时间 / 申请时间 pairs
      commit through the preset click (近7天 full-day bounds on the wire)
- [x] 1.4 Run the two suites → RED (only the new/changed assertions fail)

## 2. Green — implement

- [x] 2.1 `worklist/index.tsx`: `defaultFilters()` flip + the filter-field /
      entry-state / saved-keys doc comments
- [x] 2.2 `worklist/index.tsx`: band lead swap (检查时间 lead w/ allowClear + the
      parameterized handler; 登记时间 to the extras head; 检查项目 to registration's
      slot), retire `onApplyRangeChange`/`applyRangeValue`, widen the handler key
      union, band JSX + load/reset comments follow
- [x] 2.3 `registration/index.tsx`: 报告时间 + 申请时间 pickers gain
      `presets={rangePresets}`
- [x] 2.4 Run the two suites → GREEN

## 3. Verify

- [x] 3.1 Full unit suite + `pnpm build` (L1) — exit code + counts to the report
- [x] 3.2 Spec delta check (WHEN/THEN vs the landed behavior); `verify.md`

## 4. Second-pass ruling 2026-12-02 — extras tail order re-groups (时间-first)

- [x] 4.1 Red: the registration order-walk list flips (报告时间 → 报告医生,
      申请时间 → 申请医生 → 申请科室); the worklist extras test gains the same
      document-order walk over both layers
- [x] 4.2 Green: the extras JSX reorders in BOTH pages (报告 pair + 申请 trio;
      报告时间/申请时间 keep their preset props and handlers)
- [x] 4.3 Suites green → full suite + build; delta spec texts follow the new
      order; verify.md updated

## 5. Second-pass ruling 2026-12-02 — compact card: the time band is the bottom row

- [x] 5.1 Red: the card anatomy test pins the document order — the 检查时间 glyph
      renders AFTER the ids row (.anticon-barcode)
- [x] 5.2 Green: the time band JSX (检查时间 + 检查室 pin + status chip right edge)
      moves below the ids line as the card's last row (marginTop 7; head/items/ids
      spacing chain unchanged)
- [x] 5.3 Delta Order List anatomy sentence follows; full suite + build

## 6. Second-pass ruling 2026-12-02 — the workbench toggle never wraps on a narrow rail

- [x] 6.1 Red: the compact head pins `flex-wrap: nowrap` + the datenav group
      `minWidth 0` + the picker `width 280 / minWidth 0`; the wide head asserts
      `flex-wrap: wrap`
- [x] 6.2 Green: railHeadStyle wrap goes per-mode (compact nowrap), the datenav
      group/picker yield the room — no rail-width increase, no placement change
- [x] 6.3 Delta Order List compact-rail sentence follows; full suite + build
- [x] 6.4 The 自动刷新 cluster never shrinks (flex none + nowrap, BOTH states +
      the worklist mirror — the CJK label's min-content is one char, the ugly
      自动刷/新 break is impossible; the picker/chips own all the yield)

## 7. Second-pass rulings 2026-12-02 — 急 mark + style-test cleanup (user: 样式测试浪费token)

- [x] 7.1 The 急 mark returns to the ids row's right edge (marginLeft auto,
      16px/500 red — the v2 placement; the head tail keeps 修改登记单 alone)
- [x] 7.2 Style-measurement tests deleted per the user ruling: the toggle-nowrap
      test (whole), the band order-walks (both pages), the emg position/style
      pins, the autorefresh-cluster pins — behavior/wire assertions stay
- [x] 7.3 Regression: both suites green (135/135); full suite green earlier,
      one known flake (birthdate backfill) passes standalone
