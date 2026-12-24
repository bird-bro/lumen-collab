# Spec Delta

## MODIFIED Requirements

### Requirement: History Compare Side Rail

The far-right icon rail SHALL carry 历史检查 / 同名检查 (with a red-dot badge when results
exist) / 多人对比 (placeholder panel — scope settled at apply) / 操作记录 (moved off the
action bar, ruling #14); clicking an icon toggles its leftward popover. The 历史/同名
popovers list the cross-order completed reports (report-domain history endpoint) with
whole-row checkboxes feeding a per-panel 对比（n） button. The compare opens as a
standalone centered modal above the still-open 历史/同名 selection popover (user ruling
2026-12-16: closing the compare must not close the selection — re-picking rows and
re-comparing happens in place, no drawer reopen; the panel form per 方案 A, prototype
`docs/prototypes/us-compare-drawer-layouts.html`): one panel per report — the current
report always participating and pinned first with a "当前" corner tag (read-only in any
state), picked reports ordered newest first. Each panel header carries the report's meta
(检查项目, 患者 姓名/性别, 签发时间, 检查号, 报告医生 — draft fields blank per
no-data-no-display) and, on non-current panels, the write-back ops (见下) plus a hide
control that removes the panel from the comparison while at least one panel remains;
hidden reports surface as restore chips above the panels. Each panel body renders the
report's OWN document in the print-sheet density — per section a band followed by a
two-column measure grid (label left, value with unit right; a measure without a value
renders a blank value cell), then 影像学所见 / 影像学意见 as read-only prose, then 贴图
thumbnails in paste order (a report without images renders no image block) — with no
cross-report measure union. Write-back rides the panel's 替换 / 插入 ops, available only
while the current report is editable (诊断中 draft) and the panel is non-current:
插入 appends the pair onto the current prose fields (newline join, the template-append
precedent); 替换 overwrites both prose fields behind a confirm dialog naming the source
report (ruling #9 — the writing surface owns confirm-before-overwrite).

#### Scenario: Checking history rows enables the compare drawer

- **WHEN** the operator checks two rows in the 历史检查 popover and clicks 对比（2）
- **THEN** the compare modal opens in the panel form above the still-open selection
  popover: the current report's panel first (当前 tag) followed by the picked reports
  (newest first), every panel header carrying the report's meta, lock-free

#### Scenario: Hiding and restoring report panels

- **WHEN** the operator clicks a panel's hide control
- **THEN** that panel leaves the comparison and a restore chip for it appears above the
  panels, while the last remaining panel cannot be hidden; clicking a restore chip brings
  the panel back

#### Scenario: Measure sections render per panel

- **WHEN** a panel's report content carries section measures
- **THEN** each section renders a band followed by a two-column measure grid (label
  left, value with unit right), the panel's own stored values fill the cells, a measure
  without a value renders a blank value cell, and a panel whose content has no sections
  renders no measure block

#### Scenario: 贴图 thumbnails preview per panel

- **WHEN** a panel's report has pasted images
- **THEN** the panel renders the thumbnails in paste order and clicking a thumbnail opens
  the image preview; a report without images renders no image block

#### Scenario: 插入 appends the picked report's prose pair

- **WHEN** the current report is editable and the operator clicks 插入 on a non-current
  panel whose 所见/意见 pair is not both empty
- **THEN** the pair appends onto the current findingsText/impression (each side joined
  with a newline, empty sides skipped) and the next autosave persists the merged document

#### Scenario: 替换 overwrites behind confirm

- **WHEN** the current report is editable and the operator clicks 替换 on a non-current
  panel
- **THEN** a confirm dialog naming the source report (检查号 + 检查项目) warns both prose
  fields will be overwritten; on confirm findingsText/impression carry the picked pair and
  the next autosave persists the overwrite; on cancel nothing changes

#### Scenario: Write-back hides without an editable surface

- **WHEN** the current report is not editable (signed, printed, or viewing a completed
  report)
- **THEN** no panel exposes 替换/插入 ops and the compare drawer stays fully readable
