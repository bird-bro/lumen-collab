# Tasks

## 1. Compare drawer scaffold (card strip + column model)

- [x] 1.1 Red test: opening the compare drawer from the 历史检查 popover renders the card strip with the current report card first carrying the 当前 tag and one card per picked report (newest first) — `us-report-page.test.tsx`
- [x] 1.2 `CompareColumn` assembly (current from page state; picked from `ReportHistoryItem` + `readReportHistoryDetail` via `Promise.all`) + `ReportCompareDrawer` shell (antd Drawer, viewport-capped width, per-open fetch); verify: green test + `pnpm vitest run src/test/us-report-page.test.tsx`
- [x] 1.3 Card toggle test: clicking a card includes/excludes its column and the last remaining column cannot be excluded; implement strip toggle state — verify: green test

## 2. Transposed compare table

- [x] 2.1 检查信息 rows test: per-column 检查号/检查项目/报告医生/签发时间 render field-aligned; the draft current column leaves 签发时间/报告医生 blank (no filler) — `us-report-page.test.tsx`
- [x] 2.2 Grid table implementation (design decision 4): 检查信息/测量/报告信息 group bands, fixed label column, min-width data columns in a horizontal-scroll container, design tokens only; prose cells as read-only autosize text — verify: green tests + `pnpm build`
- [x] 2.3 Measure rows test: row union by `measure.code` ordered on the current column's skeleton, per-column values, missing code → blank cell, section subhead rows span full width — `us-report-page.test.tsx`
- [x] 2.4 贴图 test: per-column thumbnails in paste order, click opens preview, imageless column renders no image content — `us-report-page.test.tsx`
- [x] 2.5 Implement measure rows + thumbnails (antd Image preview) — verify: green tests

## 3. Write-back (插入 / 替换)

- [x] 3.1 插入 test: clicking 插入 on a picked column appends its 所见/意见 pair onto the current prose fields (newline join, empty sides skipped) — `us-report-page.test.tsx`
- [x] 3.2 替换 test: confirm dialog names the source report (检查号 + 检查项目); confirm overwrites both prose fields; cancel changes nothing — `us-report-page.test.tsx`
- [x] 3.3 Gating test: no 替换/插入 rendered when the current report is not editable, when the column is the current one, or when the pair is empty on both sides — `us-report-page.test.tsx`
- [x] 3.4 Implement the `onWriteBack(mode, pair, sourceMeta)` seam + page handlers (append = onAppend newline-concat precedent; replace = confirm-then-overwrite per ruling #9); drawer stays mutation-free — verify: green tests

## 4. Integration swap + regression

- [x] 4.1 Remove the compare Modal from `HistorySideRail.tsx`, mount `ReportCompareDrawer` with picked rows + current snapshot + `editable` + `onWriteBack`; rail popovers/selection/badges untouched — verify: grep shows no compare Modal remnant, tests green
- [x] 4.2 Regression: `pnpm vitest run` (lumen-web suite) green + `pnpm build` clean — report exit code + counts
- [x] 4.3 Walk the delta's 7 scenarios against the real backend (`pnpm dev` → local lumen-us), text/DOM checks only; present to the user for visual confirmation (existing-page UI edit — no prototype round)

## 5. Layout rework — per-report panels (user ruling 2026-12-16, 方案 A)

- [x] 5.1 Red tests: rewrite the drawer tests to the panel form — panels ordered current-first with 当前 tag + header meta (draft blanks), hide/restore with min-one via restore chips, per-panel measure bands + two-column grid (own skeleton, blank values), thumbnails per panel, write-back ops in non-current panel heads — `us-report-page.test.tsx`
- [x] 5.2 Implement the panel form in `ReportCompareDrawer.tsx`: drop card strip / transposed grid / measure-union machinery; panels + restore chips + min-one guard (design decisions 3-5, prototype atoms) — verify: green tests
- [x] 5.3 Regression: `pnpm vitest run` (lumen-web suite) green + `pnpm build` clean; contract hash refreshed after the spec/design rework — report exit code + counts; user re-confirms visuals on the real backend

## 6. Compare as a standalone modal (user ruling 2026-12-16)

- [x] 6.1 Red test: the compare opens as a centered modal while the 历史/同名 selection popover STAYS open behind it (asserts flip: no drawer close, .ant-modal present) — `us-report-page.test.tsx`
- [x] 6.2 Implement: `ReportCompareDrawer` becomes a Modal (centered, footer-less, viewport-capped width); `openCompare` no longer closes the selection panel; panel visuals polished (token-only) — verify: green tests
- [x] 6.3 Regression: suite green + build clean + contract hash refreshed; user re-confirms visuals on the real backend
