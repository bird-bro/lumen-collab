# Spec Delta

## MODIFIED Requirements

### Requirement: Exam Body Page with In-Page Group Management

The console SHALL render the 检查部位 page (component `setting/exam-body/index`) as
a BODY TREE EDITOR (body-tree-unify 2026-12-22 — the former in-page 部位分组
management retires with the group layer; former group rows are ordinary top-level
nodes): ONE tree from the server's `up_id` forest covering the whole modality —
部位 / 编码 / 备注 — 编码 rendered centered; 备注 prose-aligned and ellipsized; NO
上级部位 column — the hierarchy expresses the parent, NO 创建时间 column. Every
level SHALL start expanded, users may collapse; the tree re-opens on refetch. The
工具行 carries 新建根部位 (plus the 检查类型 select and the 部位 keyword filter);
every node carries 新建子部位 / 编辑 / 删除 gated by `setting:body:*` (删除 carrying
the delete glyph), and a node delete the backend refuses (children exist) surfaces
the backend's blocking message. The 编辑 drawer keeps (检查类型 readout, 上级部位
tree picker excluding the edited node's own subtree, 部位名称, 部位编码, 排序). The
部位 keyword filter SHALL prune the forest to hits plus their ancestor chains (a
no-hit keyword empties the tree). The 操作 column SHALL ride the station ops chrome
(the shared `ConsoleStationTable`): icon-only row verbs 编辑 / 删除, with the
refresh affordance pinned to the right edge of the 操作 header re-fetching the
whole forest.

#### Scenario: Left column manages groups without leaving the page

*Deprecated 2026-12-22 — superseded by the 「Tree editor manages the body tree in
place」 scenario below (body-tree-unify: the group column retires — former groups
are top-level part nodes). Body preserved for history.*

- **WHEN** the user creates a group in the left column
- **THEN** the group list and the page's group filter refresh in place

#### Scenario: Tree editor manages the body tree in place

- **WHEN** the user creates a root or child body through the tree editor
- **THEN** the forest refetches in place with the new node rendered at its position

#### Scenario: Blocked group delete shows the reason

- **WHEN** a node delete is refused by the backend because child bodies exist
- **THEN** the page shows the backend's refusal message and keeps the node

#### Scenario: 操作 header carries the refresh affordance

- **WHEN** the bodies tree renders
- **THEN** the 操作 header shows the refresh glyph at its right edge
- **AND** clicking it re-fetches the whole forest from the real backend

#### Scenario: Centered columns

- **WHEN** the bodies tree renders
- **THEN** the 编码 headers and cells render centered
- **AND** the 部位 and 备注 columns keep their default alignment
- **AND** the 排序 and 创建时间 columns do not render

#### Scenario: Forest renders as an expanded tree

- **WHEN** the tree renders a forest whose bodies carry `up_id` hierarchy
- **THEN** parent rows render with expand controls and every level is expanded by
  default
- **AND** the 上级部位 column does not render

#### Scenario: Keyword filter prunes to hits plus ancestors

- **WHEN** the user searches a 部位 keyword that matches a child body
- **THEN** the matching row and its ancestor chain render
- **AND** branches without a match drop entirely; a no-hit keyword empties the tree

### Requirement: Exam Item Page

The console SHALL render the 检查项目 page (menu component `setting/exam-item/index`)
against the real `/api/v1/setting/exam-items` endpoints: a filter bar (检查类型
select from dict 1021, keyword search over 名称/编码 — the former 部位分组 select
RETIRES with the group layer, body-tree-unify 2026-12-22 — NO 常用项目 toggle), a
table (项目 — the in-hospital 编码 rides the SAME cell STACKED on two lines: the
name truncates on the first line and the code renders below it in the tertiary
small font — / 对照码 / 检查部位 / 检查方法 / 单价 / 折扣 / 计费数量 / 诊断得分 /
审核得分 / 备注 — 计费数量, 诊断得分 and 审核得分 rendered centered; 备注 ellipsized
with hover title, — for null; NO 创建时间 column), row affordances gated by
`setting:item:*` riding the shared console-table chrome (icon-only 编辑 / 删除 —
删除 carries the delete glyph; the 操作 header carries the refresh affordance at its
right edge re-running the current page query), and a Drawer form: 检查类型 readout,
REQUIRED 编码, 名称 (60-character cap), 检查部位 as a TREE PICKER over the body
forest (any node selectable — former group nodes are ordinary containers), 检查方法
multi-select, 对照码 BELOW 检查方法, 排序 on its own row, 单价（元） / 折扣 / 计费数量
as real-labeled fields in one 3-up row, 诊断得分 / 审核得分 likewise (tooltip 留空 =
不计), 备注 TextArea, and the 常用项目 option line CLOSING the form below 备注 (label
pinned left, switch pinned right). Create and update payloads carry `externalCode`
(null when unset).

#### Scenario: Group selection cascades the body options

*Deprecated 2026-12-22 — superseded by the 「The 检查部位 picker is a body tree」
scenario below (body-tree-unify: the 分组→部位 cascade retires with the group
layer). Body preserved for history.*

- **WHEN** the drawer's 部位分组 select changes
- **THEN** the 检查部位 tree select reloads with that group's bodies and the stale
  body value clears

#### Scenario: The 检查部位 picker is a body tree

- **WHEN** the drawer's 检查部位 picker opens
- **THEN** it renders the body forest as a tree with every node selectable —
  former group nodes are ordinary containers, leaf parts exact matches

#### Scenario: Create posts to the real backend

- **WHEN** the user saves a valid new item
- **THEN** the page POSTs to `/api/v1/setting/exam-items` and refreshes the table from
  the response of a fresh page query — no mock data anywhere in the flow

#### Scenario: Filter bar omits the 常用项目 toggle

- **WHEN** the filter bar renders
- **THEN** only the 检查类型 select, the keyword input and the query button appear —
  no 常用项目 checkbox and (body-tree-unify) no 部位分组 select
- **AND** the page query carries no `isCommon` parameter and no `groupId` parameter

#### Scenario: 项目 cell carries the code on a second line

- **WHEN** the table renders an item whose in-hospital code is set (or null)
- **THEN** the 项目 column stacks two lines: the name truncates on the first line and
  the code renders below it in the tertiary small font (name alone when the code is
  null); no standalone 项目编码 column renders

#### Scenario: Centered count and score columns, renamed headers

- **WHEN** the table renders
- **THEN** the headers read 项目 / 对照码 / 检查部位 / 检查方法 / 单价（元） / 折扣 /
  计费数量 / 诊断得分 / 审核得分 / 备注 / 操作
- **AND** 计费数量, 诊断得分 and 审核得分 headers and cells render centered
- **AND** no 创建时间 column renders

#### Scenario: Table renders the remark column

- **WHEN** the table renders an item whose remark is set (or null)
- **THEN** the 备注 column shows the remark ellipsized with a hover title (— for
  null), between 审核得分 and 操作

#### Scenario: 操作 header carries the refresh affordance

- **WHEN** the table renders
- **THEN** the 操作 header shows the refresh glyph at its right edge
- **AND** clicking it re-runs the current page query
- **AND** 删除 carries the delete glyph (编辑 the edit glyph)

#### Scenario: Drawer order and the closing 常用项目 line

- **WHEN** the drawer form renders
- **THEN** 编码 (required — an empty save blocks with 编码不能为空) and 名称
  (maxLength 60) lead the form, 检查部位 (the tree picker) replaces the former
  cascade pair, 检查方法 is followed by 对照码, 排序 renders on its own row before
  the 3-up 单价（元） / 折扣 / 计费数量 band, and 备注 is the last TextArea
- **AND** 常用项目 closes the form below 备注 as an option line with the label
  pinned left and the switch pinned right

#### ~~Scenario: Drawer tail lays out the option line and banded numbers~~

*Deprecated 2026-11-18 — superseded by the 「Drawer order and the closing 常用项目
line」 scenario above (exam-item-table-polish-web 2026-11-17 drawer review). Body
preserved for history.*

- **WHEN** the drawer form renders
- **THEN** 常用项目 renders as an option line (label and switch on one line)
  between 检查方法 and the numeric bands, 排序 joins 单价（元）/ 折扣 /
  诊断计费数量 as real-labeled fields in one 4-up row, and 诊断得分 / 审核得分
  render likewise (tooltip 留空 = 不计)
- **AND** 备注 is the closing full-width TextArea

#### ~~Scenario: External mapping code round-trips~~

*Deprecated 2026-11-18 — superseded by the 「项目 cell carries the code on a second
line」 and 「Drawer order」 scenarios above (exam-item-table-polish-web: the field
reads 对照码 BELOW 检查方法, the column reads 对照码 after the merged 项目 cell).
Body preserved for history.*

- **WHEN** the drawer renders for create or edit
- **THEN** a 对照编码 field (optional, maxLength 32) sits right after 项目编码
- **WHEN** the user saves with a mapping code entered
- **THEN** the create/update payload carries that `externalCode`
- **WHEN** the table renders an item whose mapping code is set (or null)
- **THEN** the 对照编码 column shows it (— for null), right after 项目编码

### Requirement: Template Folder Body Anchor Binding

The 报告模板 page's directory drawer (新建目录 / 新建子目录 / 编辑目录) SHALL carry
an optional 检查部位 binding in the 公共 scope through a TREE PICKER over the body
forest (body-tree-unify 2026-12-22 — the former 部位分组 → 检查部位 cascade retires
with the group layer): every body-tree node is selectable — a CONTAINER node
covers all its descendant parts through the ancestor hit rule, a leaf matches
exactly; clearing (空 option) unbinds; the 个人 scope shows no 检查部位 field
(anchors are public-only server-side). The left tree's folder rows SHALL echo the
bound node's display name as muted secondary text beside the folder name (server
display-resolved — no client-side join). The anchor drives the report workbench's
tree expansion (web-us-station); the console never implies an automatic binding.

#### Scenario: The directory drawer binds an optional body part

- **WHEN** a public folder is created or edited with a chosen body-tree node
- **THEN** the binding saves with the row and the folder row shows the node's
  display name after reload

#### Scenario: Clearing the select unbinds the folder

- **WHEN** an anchored folder is edited with the 检查部位 select cleared
- **THEN** the binding clears and the folder row no longer shows a body name

#### Scenario: The drawer binds through the 部位分组 → 检查部位 cascade

*Deprecated 2026-12-22 — superseded by the 「The binding picker is a body tree」
scenario below (body-tree-unify: the cascade retires with the group layer). Body
preserved for history.*

- **WHEN** the directory drawer opens in the 公共 scope
- **THEN** a 部位分组 select offers the current 检查类型's enabled body groups and
  the 检查部位 select lists the chosen group's enabled body parts (sub-parts
  indented), disabled until a group is chosen
- **AND** editing an anchored folder echoes the stored binding's group and body

#### Scenario: The binding picker is a body tree

- **WHEN** the directory drawer opens in the 公共 scope
- **THEN** the 检查部位 picker renders the body forest as a tree with every node
  selectable — a container node covers its descendant parts, a leaf matches
  exactly; the 个人 scope renders no 检查部位 field

#### Scenario: The folder tree echoes the bound body name

- **WHEN** a folder row carries a body anchor
- **THEN** the left tree renders the node's display name as muted secondary text
  beside the folder name; unbound rows show the name only
