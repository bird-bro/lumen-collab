# web-us-station Delta

## ADDED Requirements

### Requirement: Personal Template Scope and Save Action

The report workbench's template panel SHALL provide 公共 and 个人 tabs. The 个人 tab SHALL
list and apply the operator's personal US templates. The 存模板 action SHALL open a save modal
that prefills the current 影像学所见/影像学意见, accepts a name and optional personal folder,
and saves the current section skeleton without measure values. A successful save SHALL switch
to 个人, refresh the template tree, and close the modal.

#### Scenario: The personal tab lists and applies personal templates

- **WHEN** the operator selects 个人
- **THEN** the panel loads the personal tree and the 替换/追加 verbs call the personal content
  endpoint

#### Scenario: Saving the current report creates a personal template

- **WHEN** the operator names the template and confirms the save modal
- **THEN** the request carries the prose pair and the current section skeleton with values
  stripped, and the personal tab refreshes after success

#### Scenario: Save errors remain visible

- **WHEN** the save request fails
- **THEN** the modal stays open with the backend error message and the report content is not
  changed
