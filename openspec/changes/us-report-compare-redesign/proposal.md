# Proposal

## Why

The US report page's history compare (历史检查/同名检查 → 对比) renders picked reports as stacked two-column cards in a 760px modal: no current-report column, no field-aligned rows, no measure values, and reading a history text means retyping it into the editor by hand. EIS (the in-hospital reference system) solves the same job with a version-compare form — a report card strip over a transposed "rows = fields, columns = reports" table — plus one-click 替换/插入 of a history report's prose into the current editor. That form is the department-validated interaction model for cross-report review; this change adopts it.

## What Changes

- The compare drawer is rebuilt in the EIS version-compare form:
  - a horizontal report card strip (one card per report: 检查项目, 患者, 签发时间, 检查号) where clicking a card includes/excludes its column, minimum one column kept;
  - the current report always participates, pinned first with a "当前" corner tag, even in draft state (read-only column);
  - below the strip, a transposed headerless table — rows are fields grouped into 检查信息 (检查号/检查项目/报告医生/签发时间), 测量 (per section·measure rows rendering each column's stored values), 报告信息 (影像学所见/影像学意见 as autosize text, 贴图 thumbnails); the first column is the fixed field-label column.
- 替换/插入 write-back: each non-current column carries 替换 and 插入 actions writing that report's 所见/意见 pair into the writing surface — 插入 appends (newline join, the onAppend precedent); 替换 overwrites both prose fields behind a confirm dialog (ruling #9 — the writing surface owns confirm-before-overwrite). Write-back acts only while the current report is editable (诊断中 draft).
- Picked details load through the existing history detail read (one call per picked report, current column served from page state) — no backend or API change.
- Empty values render blank (no-data-no-display rule); the compare entry (rail popovers, checkboxes, 对比（n） button) stays as-is.

## Capabilities

### New Capabilities

(none)

### Modified Capabilities

- `web-us-station`: the History Compare Side Rail requirement's compare-drawer behavior is re-specified — the card strip + transposed compare table (current column pinned first, measure rows, 贴图 thumbnails) and the 替换/插入 write-back replace the stacked two-column modal.

## Impact

- `lumen-web` only, frontend stack: `src/pages/us/report/HistorySideRail.tsx` (compare modal replaced by the new compare drawer component), `src/pages/us/report/index.tsx` (mount + write-back callback wiring), new compare components, `src/test/us-report-page.test.tsx`.
- No backend change, no API contract change (history list/detail reads already carry the full `ReportContent` incl. `sections`), no new dependencies (Ant Design 5 only).
- 多人对比 rail icon stays a placeholder (unchanged scope).
