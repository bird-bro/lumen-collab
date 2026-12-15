# Tasks

## 1. Compare drawer scaffold (card strip + column model)

- [ ] 1.1 Red test: opening the compare drawer from the 历史检查 popover renders the card strip with the current report card first carrying the 当前 tag and one card per picked report (newest first) — `us-report-page.test.tsx`
- [ ] 1.2 `CompareColumn` assembly (current from page state; picked from `ReportHistoryItem` + `readReportHistoryDetail` via `Promise.all`) + `ReportCompareDrawer` shell (antd Drawer, viewport-capped width, per-open fetch); verify: green test + `pnpm vitest run src/test/us-report-page.test.tsx`
- [ ] 1.3 Card toggle test: clicking a card includes/excludes its column and the last remaining column cannot be excluded; implement strip toggle state — verify: green test

## 2. Transposed compare table

- [ ] 2.1 检查信息 rows test: per-column 检查号/检查项目/报告医生/签发时间 render field-aligned; the draft current column leaves 签发时间/报告医生 blank (no filler) — `us-report-page.test.tsx`
- [ ] 2.2 Grid table implementation (design decision 4): 检查信息/测量/报告信息 group bands, fixed label column, min-width data columns in a horizontal-scroll container, design tokens only; prose cells as read-only autosize text — verify: green tests + `pnpm build`
- [ ] 2.3 Measure rows test: row union by `measure.code` ordered on the current column's skeleton, per-column values, missing code → blank cell, section subhead rows span full width — `us-report-page.test.tsx`
- [ ] 2.4 贴图 test: per-column thumbnails in paste order, click opens preview, imageless column renders no image content — `us-report-page.test.tsx`
- [ ] 2.5 Implement measure rows + thumbnails (antd Image preview) — verify: green tests

## 3. Write-back (插入 / 替换)

- [ ] 3.1 插入 test: clicking 插入 on a picked column appends its 所见/意见 pair onto the current prose fields (newline join, empty sides skipped) — `us-report-page.test.tsx`
- [ ] 3.2 替换 test: confirm dialog names the source report (检查号 + 检查项目); confirm overwrites both prose fields; cancel changes nothing — `us-report-page.test.tsx`
- [ ] 3.3 Gating test: no 替换/插入 rendered when the current report is not editable, when the column is the current one, or when the pair is empty on both sides — `us-report-page.test.tsx`
- [ ] 3.4 Implement the `onWriteBack(mode, pair, sourceMeta)` seam + page handlers (append = onAppend newline-concat precedent; replace = confirm-then-overwrite per ruling #9); drawer stays mutation-free — verify: green tests

## 4. Integration swap + regression

- [ ] 4.1 Remove the compare Modal from `HistorySideRail.tsx`, mount `ReportCompareDrawer` with picked rows + current snapshot + `editable` + `onWriteBack`; rail popovers/selection/badges untouched — verify: grep shows no compare Modal remnant, tests green
- [ ] 4.2 Regression: `pnpm vitest run` (lumen-web suite) green + `pnpm build` clean — report exit code + counts
- [ ] 4.3 Walk the delta's 7 scenarios against the real backend (`pnpm dev` → local lumen-us), text/DOM checks only; present to the user for visual confirmation (existing-page UI edit — no prototype round)
