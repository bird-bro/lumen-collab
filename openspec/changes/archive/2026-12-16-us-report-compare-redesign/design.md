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

3. **Panel form supersedes the card strip + transposed table (user ruling 2026-12-16, 方案 A — prototype `docs/prototypes/us-compare-drawer-layouts.html`).** Each included report renders as one self-contained panel: header (检查项目 / 患者 / 签发时间 / 检查号 / 报告医生, draft fields blank) + write-back ops (non-current, editable-gated) + hide control; hidden panels surface as restore chips above the panels (min one panel). The EIS card strip and the transposed rows=fields table are dropped — the transposed form made the drawer very long (one row per measure) and the panel form halves the height while matching the report-sheet reading habit. The compare renders as a standalone centered Modal above the still-open 历史/同名 selection popover (user ruling 2026-12-16): the earlier drawer-on-drawer form closed the selection behind it, forcing a reopen + re-check for every re-pick.

4. **Panel body = print-sheet density.** Per section: a band + a two-column measure grid (label left, value with unit right), then 所见/意见 prose, then 贴图 thumbnails. Grid/band atoms follow the prototype's CSS (token-mapped: fill-quaternary bands, 1px gap grid on border-light).

5. **No cross-report measure union.** Each panel mirrors its own stored skeleton (sections/measures/values verbatim); a measure without a value renders a blank cell. The code/label anchor machinery from the transposed design is deleted — cross-report alignment happens visually when both sides share the template, which the department accepted with 方案 A.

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
