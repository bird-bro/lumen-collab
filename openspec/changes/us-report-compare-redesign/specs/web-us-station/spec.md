# Spec Delta

## MODIFIED Requirements

### Requirement: History Compare Side Rail

The far-right icon rail SHALL carry 历史检查 / 同名检查 (with a red-dot badge when results
exist) / 多人对比 (placeholder panel — scope settled at apply) / 操作记录 (moved off the
action bar, ruling #14); clicking an icon toggles its leftward popover. The 历史/同名
popovers list the cross-order completed reports (report-domain history endpoint) with
whole-row checkboxes feeding a per-panel 对比（n） button. The compare drawer opens in the
version-compare form (the EIS model, us-report-compare-redesign 2026-12-15): a horizontal
card strip — one card per report (检查项目, 患者 姓名/性别, 签发时间, 检查号), the current
report always participating and pinned first with a "当前" corner tag (read-only column in
any state), picked reports ordered newest first — over a transposed headerless table whose
rows are fields grouped into 检查信息 (检查号 / 检查项目 / 报告医生 / 签发时间), 测量 (one
row per section·measure, each column rendering its stored value) and 报告信息 (影像学所见 /
影像学意见 as autosize read-only text, 贴图 thumbnails), the first column being the fixed
field-label column; empty values render blank (no-data-no-display). Clicking a card
includes/excludes its column, never dropping below one column. Each non-current column
carries 替换 / 插入 write-back actions for that report's 所见/意见 pair — available only
while the current report is editable (诊断中 draft): 插入 appends the pair onto the current
prose fields (newline join, the template-append precedent); 替换 overwrites both prose
fields behind a confirm dialog naming the source report (ruling #9 — the writing surface
owns confirm-before-overwrite).

#### Scenario: Checking history rows enables the compare drawer

- **WHEN** the operator checks two rows in the 历史检查 popover and clicks 对比（2）
- **THEN** the compare drawer opens in the version-compare form: the card strip carries the
  current report first (当前 tag) plus the two picked reports (newest first), and the
  transposed table renders one column per included report across the 检查信息 / 测量 /
  报告信息 row groups, lock-free

#### Scenario: Toggling report cards reshapes the table

- **WHEN** the operator clicks a report card in the strip
- **THEN** that report's column joins or leaves the transposed table immediately, while at
  least one column always remains (the last remaining column cannot be excluded)

#### Scenario: Measure rows render per column

- **WHEN** the included reports' content documents carry section measure values
- **THEN** each section renders a subhead row followed by one row per measure (label with
  unit), every column showing its own stored value, and a column without a value for a
  measure renders that cell blank

#### Scenario: 贴图 thumbnails preview per column

- **WHEN** an included report has pasted images
- **THEN** its 报告信息 group renders the image thumbnails in paste order and clicking a
  thumbnail opens the image preview; a report without images renders no image row content

#### Scenario: 插入 appends the picked report's prose pair

- **WHEN** the current report is editable and the operator clicks 插入 on a non-current
  column whose 所见/意见 pair is not both empty
- **THEN** the pair appends onto the current findingsText/impression (each side joined with
  a newline, empty sides skipped) and the next autosave persists the merged document

#### Scenario: 替换 overwrites behind confirm

- **WHEN** the current report is editable and the operator clicks 替换 on a non-current
  column
- **THEN** a confirm dialog naming the source report (检查号 + 检查项目) warns both prose
  fields will be overwritten; on confirm findingsText/impression carry the picked pair and
  the next autosave persists the overwrite; on cancel nothing changes

#### Scenario: Write-back hides without an editable surface

- **WHEN** the current report is not editable (signed, printed, or viewing a completed
  report)
- **THEN** no column exposes 替换/插入 actions and the compare drawer stays fully readable
