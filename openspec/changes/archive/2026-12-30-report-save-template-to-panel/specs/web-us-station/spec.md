# web-us-station — Save-Template Entry Moves to the Template Panel (delta)

## MODIFIED Requirements

### Requirement: Action Bar and Autosave

The action bar tiles SHALL follow the enablement matrix: 退出 leads the bar (leftmost,
its own group — navigation action separated from document actions, ruling #15); 保存草稿 /
完成报告 / 放弃 enable in 诊断中; 打印 enables in 已诊断 (entry only — print proposal
deferred); 信息修改 (the patient-snapshot amend entry — a bench-top tile after 申请单,
moved off the strip's corner by us-report-edit-tile 2026-12-11) enables in 诊断中 and
dims `.off` + disabled otherwise (tiles never appear and vanish — the 2026-12-10 ruling);
危急值 is a toolbar toggle tile (neutral default, solid red when reported —
red reserved for clinical alarm) and 申请单 stays always-on. 存为模板 no longer rides the
action bar — its entry lives in the template panel header (Personal Template Scope and
Save Action). The autosave
indicator lives at the bar's right end (green dot + time): section/measure/findings/
impression changes debounce 5s into draft saves, effective only in 诊断中. The
content-acting verbs — 预览, 完成 and 打印 (the dialog's compound sign included) — SHALL
first flush the autosave window before acting on stored state: a pending debounce fires
the draft PUT immediately with the latest editor content, serialized after any in-flight
save so the version-carrying PUTs never race; an in-flight save resolves; a failed flush
degrades to the verb on the last saved state. 完成报告 submits (提交即签) and the order
card returns to the queue as 已诊断.

#### Scenario: Autosave fires on findings edits in 诊断中

- **WHEN** the operator edits the findings text and stops for 5s
- **THEN** the draft PUT fires once, the indicator stamps the save time, and the queue
  card's status is unchanged

#### Scenario: Submit signs and the exit tile stays leftmost

- **WHEN** the operator clicks 完成报告 on a valid 诊断中 report
- **THEN** the report signs (提交即签), the paper status chip turns 已诊断, the print tile
  enables, and the 退出 tile remains the bar's first group

#### Scenario: 预览 inside the autosave window shows the unsaved edits

- **WHEN** the operator edits the findings and clicks 预览 within the 5s debounce window
- **THEN** the pending draft PUT fires immediately (the latest content) and the preview
  dialog opens after it lands — the first preview renders the edits, never the stale
  stored report

#### Scenario: 完成 inside the autosave window signs the edits

- **WHEN** the operator edits the findings and clicks 完成报告 within the 5s debounce window
- **THEN** the pending draft PUT fires immediately (serialized after any in-flight save)
  and the sign reads the fresh draft — the signed content is what the editor showed

### Requirement: Personal Template Scope and Save Action

The report workbench's template panel SHALL provide 公共 and 个人 tabs. The 个人 tab SHALL
list and apply the operator's personal US templates. The 另存为模板 entry SHALL ride the
panel header — a star icon button on the right end of the 公共/个人 Segmented row (Tooltip
另存为模板), disabled by the panel's `readOnly` gate — and SHALL open the save modal
that prefills the current 影像学所见/影像学意见, accepts a name and optional personal folder,
and saves the current section skeleton without measure values. A successful save SHALL switch
to 个人, refresh the template tree, and close the modal. The bench tail tiles and the
narrow-viewport 更多操作 dropdown SHALL NOT carry the entry.

#### Scenario: The personal tab lists and applies personal templates

- **WHEN** the operator selects 个人
- **THEN** the panel loads the personal tree and the 替换/追加 verbs call the personal content
  endpoint

#### Scenario: Saving the current report creates a personal template

- **WHEN** the operator opens the save modal from the panel header star and names the
  template and confirms the save modal
- **THEN** the request carries the prose pair and the current section skeleton with values
  stripped, and the personal tab refreshes after success

#### Scenario: Save errors remain visible

- **WHEN** the save request fails
- **THEN** the modal stays open with the backend error message and the report content is not
  changed

#### Scenario: The entry is absent from the bench

- **WHEN** the report bench renders (docked or the collapsed 更多操作 variant)
- **THEN** no 另存模板 tile or menu item exists, and the panel header star is disabled
  whenever the panel is read-only
