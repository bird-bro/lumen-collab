# web-us-station — Save-Template Entry Slot Correction (delta)

## MODIFIED Requirements

### Requirement: Personal Template Scope and Save Action

The report workbench's template panel SHALL provide 公共 and 个人 tabs. The 个人 tab SHALL
list and apply the operator's personal US templates. The 另存为模板 entry SHALL ride the
template panel's search row — a small text star button at the right end of the 模板搜索
input row (Input `flex: 1`, Tooltip 另存为模板; outside the affix wrapper so the
`allowClear` affordance stays clear), disabled by the panel's `readOnly` gate — and SHALL
open the save modal
that prefills the current 影像学所见/影像学意见, accepts a name and optional personal folder,
and saves the current section skeleton without measure values. A successful save SHALL switch
to 个人, refresh the template tree, and close the modal. The bench tail tiles, the
narrow-viewport 更多操作 dropdown, the template panel's 公共/个人 Segmented row, and the
报告侧栏 icon rail SHALL NOT carry the entry.

#### Scenario: The personal tab lists and applies personal templates

- **WHEN** the operator selects 个人
- **THEN** the panel loads the personal tree and the 替换/追加 verbs call the personal content
  endpoint

#### Scenario: Saving the current report creates a personal template

- **WHEN** the operator opens the save modal from the search-row star and names the
  template and confirms the save modal
- **THEN** the request carries the prose pair and the current section skeleton with values
  stripped, and the personal tab refreshes after success

#### Scenario: Save errors remain visible

- **WHEN** the save request fails
- **THEN** the modal stays open with the backend error message and the report content is not
  changed

#### Scenario: The entry is absent from the bench

- **WHEN** the report bench renders (docked or the collapsed 更多操作 variant) and the
  报告侧栏 icon rail renders
- **THEN** no 另存模板 tile or menu item exists anywhere on the bench or the rail, and the
  search-row star is disabled whenever the panel is read-only
