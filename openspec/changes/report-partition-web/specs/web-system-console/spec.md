# Spec Delta

## MODIFIED Requirements

### Requirement: 预约设置 Page

The console SHALL render the 预约设置 page (menu component `setting/exam-slot/index`, the
检查配置 family leaf ② seeded; menu title 登记设置 as of the report-partition menus
migration — the requirement name keeps the original leaf identity) behind
`setting:slot:list`, listing the per-modality pre-registration policies from the real
`/api/v1/us/slot-configs`: columns 模态 / 开台时段粒度（分钟）/ 每时段容量 / 开台时间窗
(the windows rendered as the structured `08:00–12:00` pair list) / 报告划分. The
报告划分 column renders the per-modality partition strategy from the setting-domain
strategy endpoints: a two-state switch per modality row where OFF = 拆分 (the no-row
default — the switch shows off even though no row exists server-side) and ON = 合并
(the MERGE_ALL row); toggling ON posts the MERGE_ALL upsert, toggling OFF deletes the
row (switch semantics — the table only ever holds merge rows, and the split default
is structural). 新建/编辑 SHALL open ONE drawer (平铺单列分节, no Tabs — the drawer
rulings: closable end-top-right, maskClosable false, the Switch 一行式 where
applicable, ConsoleFormHint for the fail-closed semantics) collecting the modality
token (a dict-1024 SELECT; immutable on edit with the stored token shown disabled),
the granularity (default 30) and capacity (default 4), and the open windows (a
start/end time-pair editor; empty = 未开台). Every affordance SHALL gate on
`setting:slot:{create,update,delete}` and the strategy switch on the partition
perm (seeded with the setting family); the backend's A0400 refusals (the duplicate
modality, the immutable token) render verbatim and keep the drawer open.

#### Scenario: The page lists the live policies

- **WHEN** a user holding `setting:slot:list` opens the 预约设置 leaf
- **THEN** the live per-modality policies render with the modality tokens, the
  granularity/capacity values, the decoded window pairs, and the 报告划分 switch
  (off for modalities with no strategy row, on for MERGE_ALL rows) from the real
  backend

#### Scenario: The partition switch flips to merge

- **WHEN** the operator turns the 报告划分 switch ON for a modality with no row
- **THEN** the MERGE_ALL upsert posts to the strategy endpoint and the row list
  refreshes with the switch on

#### Scenario: The partition switch flips back to split

- **WHEN** the operator turns the 报告划分 switch OFF for a modality whose MERGE_ALL
  row exists
- **THEN** the row-delete request posts and the switch renders off (the modality
  returns to the structural split default)

#### Scenario: The partition switch hides without the perm

- **WHEN** the user lacks the partition strategy perm
- **THEN** the 报告划分 column renders read-only and the toggle affordance is hidden

#### Scenario: Create saves a trimmed policy

- **WHEN** the operator creates a policy (dict-picked modality, granularity, capacity,
  windows)
- **THEN** the drawer posts to the slot-configs create endpoint and the refreshed list shows
  the trimmed token with its windows

#### Scenario: The modality token is immutable on edit

- **WHEN** the operator edits an existing policy
- **THEN** the modality SELECT renders disabled with the stored token and only the policy
  fields submit

#### Scenario: Delete soft-deletes with confirmation

- **WHEN** the operator deletes a policy with the `setting:slot:delete` perm
- **THEN** a confirmation runs first, the row leaves the live list, and the modality's
  pre-registration fail-closes server-side (the safe default the UI surfaces as a hint)

#### Scenario: Affordances hide without perms

- **WHEN** the user lacks the matching `setting:slot:{create,update,delete}` perm
- **THEN** the corresponding affordance is hidden and the backend refusal path is never
  reachable from the UI
