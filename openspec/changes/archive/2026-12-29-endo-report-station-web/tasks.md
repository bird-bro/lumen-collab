# Tasks — endo-report-station-web

## 1. Shared report workbench extraction

- [x] 1.1 `ReportWorkbenchConfig` type + the shared component area `src/components/station/report/`: move the writing surface (index body), CaptureFloatWindow, ImagePanel (staging pool + paste/reorder), HistorySideRail, ReportCompareDrawer, CriticalValueDialog, TemplatePanel, print preview + direct-print — batched, US page tests green after each batch
- [x] 1.2 `pages/us/report/*` thins to configured wrappers preserving default + named exports; relocated page tests stay the parity anchors
- [x] 1.3 Boundary test extension: no `us:report:` / `/api/v1/us` / US dict id inside `components/station/report/**`
- [x] 1.4 Rework: move report-shell exit and rail-open navigation behind workbench-config routes; sweep and forbid US route literals in the shared shell

## 2. ENDO report route

- [x] 2.1 `src/api/endo-reports.ts` mirroring `us-reports.ts` against `/api/v1/endo/reports|captures|report-templates/**`
- [x] 2.2 `src/pages/endo/report/{index,station}.tsx`: ENDO workbench config (stationCode `endo`, `endo:report:*` tokens, 1033, headings 内镜所见/内镜诊断, no extension); `router.tsx` lazy child `/endoscopy/report/:orderId`; `menu-paths.ts` `endo/report/index` entry
- [x] 2.3 ENDO wrapper/route tests (vi.mock at the API seam) + config-boundary test (`pages/endo/report/**` + `api/endo-reports.ts` free of US tokens)

## 3. Worklist flip + 1033 bridge

- [x] 3.1 `pages/endo/worklist/station.tsx`: drop `reportAvailable: false` (default true applies); `reportRoute` → `/endoscopy/report/:orderId` + enter state — worklist tests updated for the 诊断 action
- [x] 3.2 `utils/dict-items.ts`: `REPORT_STATUS_BRIDGES[1033]` + fallback labels → the complete one-level chain (same-batch with backend V74 dict rows); dormant audit tokens out of the live bridge; 1033 chip tests

## 4. Gate

- [x] 4.1 `pnpm test` and `pnpm build` exit 0 (US report suites green at wrapper level; US suites untouched otherwise)
