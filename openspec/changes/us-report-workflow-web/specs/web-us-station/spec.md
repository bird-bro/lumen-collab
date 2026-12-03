# web-us-station Delta

## ADDED Requirements

### Requirement: Diagnosis Page Shell

The US station SHALL provide the 诊断页 report-writing workbench at a queue-card-driven
route (`/us/report/:orderId`), an整页锁视口 surface (2026-11-25 ruling — page scroll is
absorbed into cards) laid out as: left = the full diagnosis queue rail, center = the report
paper, right = the template/image panel, and — at the page's FAR RIGHT edge — the side
icon rail (RCP report-page side-list 同构, user ruling #14: 偶发查阅靠边，弹层面板盖辅助栏
不盖书写纸面). Column gaps and the tool strip follow the 4px spacing rhythm (ruling #17).

#### Scenario: Entering from a queue card opens the locked workbench

- **WHEN** the operator clicks a 待诊断 queue card
- **THEN** the page routes to the report workbench, calls enter (acquiring the lock), and
  renders the three-column shell plus the far-right icon rail with no page-level scroll

#### Scenario: A foreign lock renders the frosted mask

- **WHEN** enter responds with the lock-conflict error (another operator holds the report)
- **THEN** the workbench renders the frosted-glass mask over the whole surface with the
  lock owner identity and the acquisition moment, and the only way out is the exit control

### Requirement: Diagnosis Queue Rail

The diagnosis queue rail SHALL be the SAME shared rail component family as the
registration narrow card flow (us-ocard 同源, user ruling #13 — one extraction, registration
refactored as a byte-faithful consumer, this page consuming with swapped slots): the card
DOM anatomy (20px/500 name lead + 16px tertiary identity line + pregnancy suffix, hairline,
items line, 16px mono ids row with source tag + icon-prefixed 影像号/检查号, bottom time
band, 4px dict-hue stripe) stays identical, while the slots swap to: the 1032 report-status
chip set (待诊断 merged chip over REGISTERED+IN_EXAM), the 呼叫 action icon (占位 — the
叫号域 is out of scope), the 进入/诊断 timestamps, and the 我·锁定 badge on the held card.
The rail head carries the status chips + the quick search row = the OR quick-search box
(姓名/检查号/影像号) PLUS the 检查室 dropdown (Station Room Directory, default 全部检查室).

#### Scenario: Queue cards render with report-status slots

- **WHEN** the diagnosis queue loads
- **THEN** cards render the shared anatomy with the 1032 chip set and statuses
  (待诊断/诊断中/已诊断/已打印/已取消), the held card carries 我·锁定, and the quick
  search row shows the room dropdown beside the search box

### Requirement: Report Paper Three-Block Writing

The report paper SHALL present the report body as THREE blocks — 节 / 影像学所见 /
影像学意见 (user ruling #9 终态): measure sections render as standalone paragraphs led by
their bare section name (no 「节 N」 numbering, no block caption, no card chrome), each
followed by its measure rows; the findings text (影像学所见) and the impression
(影像学意见) are large free-text areas with the findings area TALLER than the impression
(260px vs 160px min-heights). The writing surface SHALL NOT add/remove/reorder sections —
sections ride the applied template (the add/delete/clear-section controls are
template-editor-only), and all prose outside measure rows lives in the findings area. The
paper drops the document-title row to save a line of height: the status chip floats inside
the patient strip's top-right (beside the ✎ edit affordance) and the US watermark sits
inside the strip's bottom-right (right 10 / bottom 4). The patient strip rows read:
identity row (姓名 / 性别·年龄 / 影像号 / 检查号) → 检查室·设备 + 申请医生（科室 · 医生）
+ 临床诊断 on one row → 检查项目 alone on the last row.

#### Scenario: The paper renders the three blocks from the applied template

- **WHEN** a report with a sectioned template content opens
- **THEN** the paper shows one paragraph per template section (bare section-name lead +
  measure rows), the 影像学所见 textarea (min-height 260px), and the 影像学意见 textarea
  (min-height 160px), with no section add/delete controls anywhere on the paper

#### Scenario: Prose typed on the paper lands in findingsText

- **WHEN** the operator types into the 影像学所见 area and the autosave fires
- **THEN** the text persists to the content's findingsText field (not a pseudo-section)

### Requirement: Measure Input Control

Measure rows SHALL render one measure per grid cell in an auto-fill grid
(`minmax(300px, 1fr)` — two columns at paper width, more when wider), each cell = the
measure label cell + an InputNumber-style value control whose UNIT is a read-only suffix
INSIDE the control (from the template measure — never editable) with the stepper handlers
appearing on hover (AntD default idiom), and NO reference-range column on the writing
surface (normal v2 drives only the over-range state: the control turns red-bordered with a
red value when the server's over-range flag is set — flags never block save or submit).

#### Scenario: Measure rows flow two-per-row with unit suffixes

- **WHEN** a section carries four measures
- **THEN** the rows render two per grid row, each value control showing the unit suffix
  (e.g. mm) read-only inside, and a measure whose server flag marks over-range renders
  red-bordered with a red value while remaining editable

### Requirement: Capture Float Window

The image capture SHALL be a floating window (getUserMedia camera — EIS YmCamera 同款,
user ruling #3 终态 after the 固定取景区 rejection): draggable to avoid occlusion,
maximizable to 600×480 with window settings persisted to localStorage, and minimizable to
the hanging chip that hosts the pre-capture path (免锁旁路 — capture from the queue before
entering the page). The capture action = the 采集影像 button carrying its configurable
shortcut badge (default F7) — the key is handled globally via document keydown with
debounce (EIS YmCamera mechanics: shortcutKey prop, debounce canvas grab). Video recording
is out of scope (v2).

#### Scenario: F7 grabs a frame into the staging pool

- **WHEN** the capture window is open and the operator presses the configured key (F7)
- **THEN** a debounced frame grab stores the PNG into the staging pool and the strip
  preview and the panel count advance — without touching the report lock

#### Scenario: Minimized window keeps capturing from the queue

- **WHEN** the operator minimizes the capture window while on the diagnosis queue
- **THEN** the hanging chip stays visible, F7 keeps grabbing into the staging pool, and
  entering the report page merges the pool for pasting

### Requirement: Staging Pool and Paste

The image panel SHALL present the two-stage chain (ruling #4): the 报告贴图 group (pinned
images with number badges, drag-to-reorder grips) and the 采图临时池 group (staging thumbs
with paste affordances), with the video tab retired (v2). Double-click (or ＋) pastes a
staging thumb into the report images; double-click on a pinned thumb unpins it; dragging a
pinned thumb reorders and renumbers instantly (the paper image strip mirrors the same
list — one data source, ruling #5).

#### Scenario: Drag reorder renumbers both surfaces

- **WHEN** the operator drags the second pinned thumb ahead of the first in the panel
- **THEN** the panel numbers recompute 1..N immediately and the paper's image strip shows
  the same order from the same list state

#### Scenario: Pasting a staged frame promotes it to a numbered image

- **WHEN** the operator double-clicks a staging thumb
- **THEN** the file becomes a pinned report image with the next numberNo and disappears
  from the pool group; unpinning returns it to the pool without deleting the file

### Requirement: Template Tree and Apply

The right panel's template tree (公共/个人 tabs, search, folder/leaf structure) SHALL list
US templates from the aggregated report-template endpoint; 套用 rebuilds the section area
from the template content AND backfills the 影像学所见/影像学意见 textareas from the
template's finding/impression pair after a confirm dialog (覆盖前确认 — the server exposes
content and the prose pair, the client owns the confirmation; backfill per rep-temp-content-v3
2026-12-03 — the template's fixed prose rides the apply so the doctor never retypes it).
预览 opens the template's content read-only.

#### Scenario: Applying a template rebuilds the section area and backfills the pair after confirm

- **WHEN** the operator picks 套用 on a leaf template
- **THEN** a confirm dialog warns the section area AND the 影像学所见/影像学意见 texts will
  be overwritten; on confirm the paper's measure paragraphs re-render from the template
  skeleton (values cleared), findingsText/impression carry the template's pair, and the next
  autosave persists the rebuilt content

### Requirement: History Compare Side Rail

The far-right icon rail SHALL carry 历史检查 / 同名检查 (with a red-dot badge when results
exist) / 多人对比 (placeholder panel — scope settled at apply) / 操作记录 (moved off the
action bar, ruling #14); clicking an icon toggles its leftward popover. The 历史/同名
popovers list the cross-order completed reports (report-domain history endpoint) with
whole-row checkboxes feeding a per-panel 对比（n） button; the compare drawer shows the
picked reports side by side for cross-report review.

#### Scenario: Checking history rows enables the compare drawer

- **WHEN** the operator checks two rows in the 历史检查 popover and clicks 对比（2）
- **THEN** the compare drawer opens with the two reports' contents side by side, lock-free

### Requirement: Action Bar and Autosave

The action bar tiles SHALL follow the enablement matrix: 退出 leads the bar (leftmost,
its own group — navigation action separated from document actions, ruling #15); 保存草稿 /
完成报告 / 放弃 enable in 诊断中; 打印 enables in 已诊断 (entry only — print proposal
deferred); 危急值 is a toolbar toggle tile (neutral default, solid red when reported —
red reserved for clinical alarm) and 申请单 / 存为模板 stay always-on. The autosave
indicator lives at the bar's right end (green dot + time): section/measure/findings/
impression changes debounce 5s into draft saves, effective only in 诊断中. 完成报告
submits (提交即签) and the order card returns to the queue as 已诊断.

#### Scenario: Autosave fires on findings edits in 诊断中

- **WHEN** the operator edits the findings text and stops for 5s
- **THEN** the draft PUT fires once, the indicator stamps the save time, and the queue
  card's status is unchanged

#### Scenario: Submit signs and the exit tile stays leftmost

- **WHEN** the operator clicks 完成报告 on a valid 诊断中 report
- **THEN** the report signs (提交即签), the paper status chip turns 已诊断, the print tile
  enables, and the 退出 tile remains the bar's first group
