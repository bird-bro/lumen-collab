# Design

## Context

The compare surface today: `HistorySideRail.tsx` owns rail + 历史/同名 popovers (checkbox selection, 对比（n） button) and a 760px Modal rendering picked `ReportHistoryDetail`s as stacked two-column cards. The page (`report/index.tsx`) owns `content` (ReportContent with v3 sections/measures skeleton), `reportImages`, and already hosts two write-in precedents — `TemplatePanel onApply` (confirm-then-overwrite, ruling #9) and `onAppend` (newline concat merge). `ReportHistoryDetail.content` is the full document (sections included), so every column's measure values are already reachable client-side.

## Goals / Non-Goals

**Goals:**
- One new compare drawer component in the EIS version-compare form (card strip over transposed table), current column pinned first.
- Write-back (插入 append / 替换 confirm-overwrite) wired through a single page-level seam, editable-gated.
- Per-column measure rows anchored on measure codes; per-column 贴图 thumbnails.

**Non-Goals:**
- No backend/API change (no EIS-style batched compare endpoint — picked set is 2–5 reports, the per-report detail read is lock-free).
- No 专业 VIEWER launch (EIS radiation path); thumbnails preview in-page only.
- 多人对比 icon stays a placeholder; rail popovers/selection unchanged.

## Decisions

1. **New `ReportCompareDrawer` component; the Modal inside HistorySideRail is removed.** HistorySideRail keeps rail + popovers + selection state and hands the drawer `{ pickedItems, current }`; the drawer owns card-toggle state per open. Alternative — rebuild inside HistorySideRail — rejected: the file is already ~970 lines and the compare form is a self-contained work surface.

2. **Uniform `CompareColumn` model.** `{ source: 'current' | 'picked', meta, content, images }`: current column assembled from page state (meta from the worklist row + instance; draft → 签发时间/报告医生 blank per no-data-no-display), picked columns from `ReportHistoryItem` + `readReportHistoryDetail`. One shape → the table renderer is source-agnostic.

3. **Card strip doubles as the sticky column header.** EIS renders both a card strip and a sticky per-column info row; merging them removes a redundant band and keeps toggle + header alignment in one place. The 检查信息 row group stays in the table (field-aligned comparison of 检查号/时间 across columns is the point of the form).

4. **Transposed table hand-rolled on CSS grid + design tokens** (house pattern: ConsoleStationTable precedent — antd Table retired for bespoke grid tables). First column fixed ~120px labels, data columns `min-width: 320px` in a horizontal-scroll container, drawer width capped to viewport. Row groups 检查信息 / 测量 / 报告信息 with group band rows; prose cells as read-only autosize text; long-text cells grow, the container scrolls.

5. **Measure rows = union of section·measure codes across included columns**, ordered by the current column's skeleton (falls back to the first included column). Columns match by `measure.code` (stable anchor), never by label; a missing code renders a blank cell. Section subhead rows span the full width.

6. **Write-back seam: the drawer never mutates content — the page does.** The drawer exposes `onWriteBack(mode: 'insert' | 'replace', pair, sourceMeta)`; the page implements insert as the onAppend newline-concat merge and replace behind `Modal.confirm` naming the source (检查号 + 检查项目). Single-writer state ownership is preserved (same path as template apply), autosave debounce + verb-flush semantics apply unchanged. Actions render only when the page passes `editable` and the column is non-current; a pair that is empty on both sides renders no write-back actions. Same-name columns keep write-back (EIS parity) — the confirm dialog's named source is the guard.

7. **Data fetching per open.** Opening the drawer fetches details for the current picked set (`Promise.all`), discarding nothing between opens; card toggles operate purely on the already-fetched columns. No cache, no stale-guard complexity — each open re-fetches.

## Risks / Trade-offs

- [Wide tables overflow the drawer] → horizontal scroll + viewport-capped width; phone-width pages are out of scope (diagnosis workbench is desktop-only).
- [Per-report fetches on open] → 2–5 sequential round-trips in parallel; acceptable at this N; the batched endpoint remains a future option if N grows.
- [Write-back from another patient's report (同名)] → explicit confirm naming the source report; same as EIS; revisiting the rule is a product decision, not blocked here.
- [Measure union mismatch across templates] → blank cells, not filler — matches the no-data-no-display rule; misaligned skeletons are the doctor's real-world data, not an error state.

## Migration Plan

Frontend-only swap: the compare Modal is replaced by the drawer in the same release; rollback = revert the commit. No data, API, or flag migration.

## Open Questions

None — scope rulings settled with the user (含替换/插入反写；当前报告钉首参与；含分节测量行).
