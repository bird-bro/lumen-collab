# Spec Delta

## ADDED Requirements

### Requirement: Template Folder Body Anchor Binding

The 报告模板 page's directory drawer (新建目录 / 新建子目录 / 编辑目录) SHALL carry
an optional 检查部位 select in the 公共 scope — extending the 2026-11-18
hierarchy-only drawer ruling with one field: options are the current 检查类型's
enabled body parts; saving writes `bodyId` through the existing create/update
bodies and clearing (空 option) unbinds; the 个人 scope shows no 检查部位 field
(anchors are public-only server-side). The left tree's folder rows SHALL echo the
bound body name as muted secondary text beside the folder name (server
display-resolved — no client-side join). The anchor drives the report workbench's
tree expansion (web-us-station); the console never implies an automatic binding.

#### Scenario: The directory drawer binds an optional body part

- **WHEN** a public folder is created or edited with a chosen 检查部位
- **THEN** the binding saves with the row and the folder row shows the body name
  after reload

#### Scenario: Clearing the select unbinds the folder

- **WHEN** an anchored folder is edited with the 检查部位 select cleared
- **THEN** the binding clears and the folder row no longer shows a body name

#### Scenario: The drawer binds through the 部位分组 → 检查部位 cascade

- **WHEN** the directory drawer opens in the 公共 scope
- **THEN** a 部位分组 select offers the current 检查类型's enabled body groups and the
  检查部位 select lists the chosen group's enabled body parts (sub-parts indented),
  disabled until a group is chosen (the exam-item drawer's cascade pattern — the flat
  body list is unreadable against a grouped 部位字典, user ruling 2026-12-22)
- **AND** editing an anchored folder echoes the stored binding's group and body
- **AND** the drawer opened in the 个人 scope renders neither field

#### Scenario: The folder tree echoes the bound body name

- **WHEN** a folder row carries a body anchor
- **THEN** the left tree renders the body part's display name as muted secondary
  text beside the folder name; unbound rows show the name only
