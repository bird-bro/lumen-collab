# Spec Delta

## MODIFIED Requirements

### Requirement: Action Bar and Autosave

The action bar tiles SHALL follow the enablement matrix: 退出 leads the bar (leftmost,
its own group — navigation action separated from document actions, ruling #15); 保存草稿 /
完成报告 / 放弃 enable in 诊断中; 打印 enables in 已诊断 (entry only — print proposal
deferred); 危急值 is a toolbar toggle tile (neutral default, solid red when reported —
red reserved for clinical alarm) and 申请单 / 存为模板 stay always-on. The autosave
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

- **WHEN** the operator edits the findings and clicks 完成报告 within the 5s debounce
  window
- **THEN** the pending draft PUT fires immediately (serialized after any in-flight save)
  and the sign reads the fresh draft — the signed content is what the editor showed
