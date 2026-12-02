# Tasks

## 1. The report-status bridge (`src/utils/dict-items.ts` — additive only)

- [x] 1.1 TDD red: `src/test/dict-items.test.ts` additions for the three report-status
      catalogs — the chip shapes (1032 five chips with the merged `tokens: ['REGISTERED',
      'IN_EXAM']`; 1033/1034 eight chips with the machine-backed token map + dormant rows
      `tokens: []`), the fallback values = the seed labels
- [x] 1.2 The bridges + resolvers: `REPORT_STATUS_BRIDGES` (chip-oriented per design D1),
      `reportStatusLabels(catalogId)` riding `dictItemsById` with the 1031 degradation idiom
      (one message, never blocks), and the token→chip index builder — green

## 2. The worklist rewire (`src/pages/us/worklist/index.tsx`)

- [x] 2.1 TDD red: `src/test/us-worklist-page.test.ts` — the chips row renders the FIVE
      report chips (1032 fallback labels) with per-chip meter sums; the default view queries
      today's 登记时间 range with `status: ['REGISTERED', 'IN_EXAM']`
- [x] 2.2 Chip toggling + wire: toggle adds/removes the chip's whole token set; active iff
      full token set present; `statusCounts` per-token payload aggregated per chip — green
- [x] 2.3 Row rendering through the 1032 index: status chip label/hue per row, the CANCELLED
      hatch + row dim unchanged, the stripe rides the 1032 tag — green

## 3. Regression

- [x] 3.1 `src/test/us-registration-page.test.ts` + the layout/console-shell suites run
      UNTOUCHED and green (the 1031 bridge byte-compatibility proof)
- [x] 3.2 `pnpm build` + the affected test files all green (exit 0)
