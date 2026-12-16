# Execution Contract

> Auto-generated compact bridge from planning artifacts.
> Do not duplicate full proposal/spec/design/tasks content here; cite source paths and line refs.
> Review AI-marked sections before applying. guard.sh checks contract existence + freshness.

## Source Map

- Proposal: `proposal.md`
- Specs: `specs/*/spec.md`
- Design: `design.md`
- Tasks: `tasks.md`

## Intent Lock

- **Change name**: us-report-compare-redesign
- **Problem to solve**:
The US report page's history compare (历史检查/同名检查 → 对比) renders picked reports as stacked two-column cards in a 760px modal: no current-report column, no field-aligned rows, no measure values, and reading a history text means retyping it into the editor by hand. EIS (the in-hospital reference system) solves the same job with a version-compare form — a report card strip over a transposed "rows = fields, columns = reports" table — plus one-click 替换/插入 of a history report's prose into the current editor. That form is the department-validated interaction model for cross-report review; this change adopts it.

<!-- AI: summarize the above into 1-2 sentences -->
- **Summary**: Rebuild the US report page's history compare as the EIS version-compare drawer — report card strip over a transposed rows=fields/columns=reports table with the current report pinned first, measure rows, 贴图 thumbnails — plus 插入/替换 write-back into the writing surface. Frontend-only; no backend or API change.
- **In scope**:
  - `ReportCompareDrawer` (new) replacing the compare Modal in `HistorySideRail.tsx`; card strip with 当前 column pinned first and min-1 toggle
  - Transposed table: 检查信息 / 测量 (per-code union, blank-missing) / 报告信息 (prose + thumbnails) row groups
  - `onWriteBack('insert' | 'replace')` seam: page-owned append merge / confirm-overwrite, editable-gated
- **Out of scope**:
  - Batched compare endpoint / any backend change
  - 专业 VIEWER launch from compare (thumbnails preview in-page only)
  - 多人对比 icon (stays placeholder); rail popover selection/checkbox flow unchanged
  - UI prototype round (existing-page edit; visual confirm happens at task 4.3)

## Approved Behavior

<!-- AI: review and confirm these verification scenarios -->
- `specs/web-us-station/spec.md`
5:### Requirement: History Compare Side Rail
27:#### Scenario: Checking history rows enables the compare drawer
35:#### Scenario: Toggling report cards reshapes the table
41:#### Scenario: Measure rows render per column
48:#### Scenario: 贴图 thumbnails preview per column
54:#### Scenario: 插入 appends the picked report's prose pair
61:#### Scenario: 替换 overwrites behind confirm
69:#### Scenario: Write-back hides without an editable surface


## Design Constraints

- **Architecture/Decisions**:
1. **New `ReportCompareDrawer` component; the Modal inside HistorySideRail is removed.** HistorySideRail keeps rail + popovers + selection state and hands the drawer `{ pickedItems, current }`; the drawer owns card-toggle state per open. Alternative — rebuild inside HistorySideRail — rejected: the file is already ~970 lines and the compare form is a self-contained work surface.
2. **Uniform `CompareColumn` model.** `{ source: 'current' | 'picked', meta, content, images }`: current column assembled from page state (meta from the worklist row + instance; draft → 签发时间/报告医生 blank per no-data-no-display), picked columns from `ReportHistoryItem` + `readReportHistoryDetail`. One shape → the table renderer is source-agnostic.
3. **Card strip doubles as the sticky column header.** EIS renders both a card strip and a sticky per-column info row; merging them removes a redundant band and keeps toggle + header alignment in one place. The 检查信息 row group stays in the table (field-aligned comparison of 检查号/时间 across columns is the point of the form).
4. **Transposed table hand-rolled on CSS grid + design tokens** (house pattern: ConsoleStationTable precedent — antd Table retired for bespoke grid tables). First column fixed ~120px labels, data columns `min-width: 320px` in a horizontal-scroll container, drawer width capped to viewport. Row groups 检查信息 / 测量 / 报告信息 with group band rows; prose cells as read-only autosize text; long-text cells grow, the container scrolls.
5. **Measure rows = union of section·measure codes across included columns**, ordered by the current column's skeleton (falls back to the first included column). Columns match by `measure.code` (stable anchor), never by label; a missing code renders a blank cell. Section subhead rows span the full width.
6. **Write-back seam: the drawer never mutates content — the page does.** The drawer exposes `onWriteBack(mode: 'insert' | 'replace', pair, sourceMeta)`; the page implements insert as the onAppend newline-concat merge and replace behind `Modal.confirm` naming the source (检查号 + 检查项目). Single-writer state ownership is preserved (same path as template apply), autosave debounce + verb-flush semantics apply unchanged. Actions render only when the page passes `editable` and the column is non-current; a pair that is empty on both sides renders no write-back actions. Same-name columns keep write-back (EIS parity) — the confirm dialog's named source is the guard.
7. **Data fetching per open.** Opening the drawer fetches details for the current picked set (`Promise.all`), discarding nothing between opens; card toggles operate purely on the already-fetched columns. No cache, no stale-guard complexity — each open re-fetches.
- **Technical constraints**:
  - Frontend stack only (`lumen-web`); no API contract change — history list/detail reads already carry the full `ReportContent` incl. `sections`
  - Ant Design 5 + design tokens only (no ad-hoc hex); empty values render blank (no-data-no-display rule)
  - TDD red-first per behavior; test classes never block the build loop; contract-change test fixes land in the same batch
  - Drawer stays mutation-free — the page is the single content writer (template-apply path)

## Task Batches

<!-- AI: review task batching; adjust goals/inputs/outputs per batch -->
5:- [ ] 1.1 Red test: opening the compare drawer from the 历史检查 popover renders the card strip with the current report card first carrying the 当前 tag and one card per picked report (newest first) — `us-report-page.test.tsx`
6:- [ ] 1.2 `CompareColumn` assembly (current from page state; picked from `ReportHistoryItem` + `readReportHistoryDetail` via `Promise.all`) + `ReportCompareDrawer` shell (antd Drawer, viewport-capped width, per-open fetch); verify: green test + `pnpm vitest run src/test/us-report-page.test.tsx`
7:- [ ] 1.3 Card toggle test: clicking a card includes/excludes its column and the last remaining column cannot be excluded; implement strip toggle state — verify: green test
11:- [ ] 2.1 检查信息 rows test: per-column 检查号/检查项目/报告医生/签发时间 render field-aligned; the draft current column leaves 签发时间/报告医生 blank (no filler) — `us-report-page.test.tsx`
12:- [ ] 2.2 Grid table implementation (design decision 4): 检查信息/测量/报告信息 group bands, fixed label column, min-width data columns in a horizontal-scroll container, design tokens only; prose cells as read-only autosize text — verify: green tests + `pnpm build`
13:- [ ] 2.3 Measure rows test: row union by `measure.code` ordered on the current column's skeleton, per-column values, missing code → blank cell, section subhead rows span full width — `us-report-page.test.tsx`
14:- [ ] 2.4 贴图 test: per-column thumbnails in paste order, click opens preview, imageless column renders no image content — `us-report-page.test.tsx`
15:- [ ] 2.5 Implement measure rows + thumbnails (antd Image preview) — verify: green tests
19:- [ ] 3.1 插入 test: clicking 插入 on a picked column appends its 所见/意见 pair onto the current prose fields (newline join, empty sides skipped) — `us-report-page.test.tsx`
20:- [ ] 3.2 替换 test: confirm dialog names the source report (检查号 + 检查项目); confirm overwrites both prose fields; cancel changes nothing — `us-report-page.test.tsx`
21:- [ ] 3.3 Gating test: no 替换/插入 rendered when the current report is not editable, when the column is the current one, or when the pair is empty on both sides — `us-report-page.test.tsx`
22:- [ ] 3.4 Implement the `onWriteBack(mode, pair, sourceMeta)` seam + page handlers (append = onAppend newline-concat precedent; replace = confirm-then-overwrite per ruling #9); drawer stays mutation-free — verify: green tests
26:- [ ] 4.1 Remove the compare Modal from `HistorySideRail.tsx`, mount `ReportCompareDrawer` with picked rows + current snapshot + `editable` + `onWriteBack`; rail popovers/selection/badges untouched — verify: grep shows no compare Modal remnant, tests green
27:- [ ] 4.2 Regression: `pnpm vitest run` (lumen-web suite) green + `pnpm build` clean — report exit code + counts
28:- [ ] 4.3 Walk the delta's 7 scenarios against the real backend (`pnpm dev` → local lumen-us), text/DOM checks only; present to the user for visual confirmation (existing-page UI edit — no prototype round)

## Test Obligations

<!-- AI: identify behaviors requiring failing-test-first from scenarios above -->
- **Behaviors requiring failing-test-first**: all 7 delta scenarios — drawer form with 当前 pinned (1.1), card toggle min-1 (1.3), 检查信息 field-aligned rows w/ draft blanks (2.1), measure code-union rows (2.3), thumbnails (2.4), 插入 append (3.1), 替换 confirm (3.2), write-back gating (3.3)
- **Required edge cases**: last remaining column cannot be excluded; pair empty on both sides → no write-back actions; non-editable current report hides actions; measure code absent in a column → blank cell; draft current column → 签发时间/报告医生 blank
- **Regression-sensitive areas**: `us-report-page.test.tsx` suite; HistorySideRail rail/popovers/badges/操作记录 behavior untouched; autosave debounce + verb-flush semantics unchanged

- **Mode**: `Batch Inline`
- **Selection rationale**: 14 tasks in 4 groups, single module (lumen-web), no cross-module deps, no risk indicators → Batch Inline (per contract selection rule: >3 tasks same module, no risk flags)

## Verification Dimensions

| Dimension | Status | Findings |
|:--|:--|:--|
| Completeness | OK | 4/4 artifacts written; 7 scenarios cover all three user rulings (反写/当前钉首/测量行); `openspec validate` PASS |
| Correctness | OK | Measure matching anchors on `measure.code`; write-back gated on `editable`; fetch model per-open (design 7) consistent with spec lock-free read |
| Coherence | OK | Delta is a superset of the main-spec History Compare Side Rail requirement; design decisions map 1:1 onto tasks |

**Overall**: OK

## Review Gates

- **Mandatory review points**: DP-3 user approval of this contract before apply; task 4.3 user visual confirmation before archive
- **Blocking categories**: new scope appearing mid-apply; any backend/API change surfacing (would rewind to proposing)

## Escalation Rules

- **When to rewind to proposing**: new scope appears; key design assumption wrong; interfaces change materially
- **When NOT to continue**: contract intent lock no longer matches proposal scope
