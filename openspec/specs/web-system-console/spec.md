# web-system-console Specification

## Purpose

Defines the system administration console: pages that manage the entities lumen-system serves -
org tree, departments, users, roles and their menu grants, the menu tree, dictionaries, and
operation logs. Every page talks to the endpoints the `api` capability documents (mocked in
development until backend wiring) and follows the OPS console pattern: a left organization-tree
aside plus a right work area where applicable.

## Requirements

<!-- synced from: password-transport-encryption-web 2026-11-09 -->

### Requirement: Console Station Table

The console lists SHALL ride the station table grammar
(console-station-table-web 2026-12-03, user direction 其他控制台页跟车站表格语法):
the shared additive `ConsoleStationTable` (the `/us/worklist` `us-otable` grammar
generalized) renders EVERY console list — the sticky opaque-composite header
(centered weight-500 titles), the injected row-hover fill, width+minWidth
double-pinned columns with the horizontal scrollbar as the release valve, the
identity column pinned LEFT and the ops column pinned RIGHT (the refresh glyph in
the header verbatim), the selected-row rule for master-detail surfaces, the plain
tertiary empty row, and 没有数据不要显示 (project rule 2026-12-03): absent values
render BLANK cells — never an em-dash filler, never a placeholder word; semantic
state notes (未绑定 / 全局 / 不带 / 未放号) are content, not fillers, and stay.
NO row stripe anywhere (a stripe needs per-row hue data). Tree surfaces
(exam-body bodies, menus) ride the hand-rolled expand/indent idiom: the forest
flattens to visible rows, the pinned first cell carries the depth×16 indent and
the rotating caret (stopPropagation, aria-expanded), leaves keep an equal-width
spacer. The former AntD `ConsoleTable` chrome is RETIRED (zero consumers).

#### Scenario: A console list renders the station grammar

- **WHEN** any console list page renders its table
- **THEN** the sticky header centers its titles, rows highlight on hover, columns
  hold their width+minWidth floors (the horizontal scrollbar releases), and an
  absent cell value renders BLANK

#### Scenario: A tree surface renders the hand-rolled idiom

- **WHEN** the exam-body bodies tree or the menus tree renders
- **THEN** every level starts expanded, the caret rotates on open without
  leaking to a row click, and leaf rows align through an equal-width spacer

<!-- synced from: dict-batch-map-web 2026-12-03 (MODIFIED) -->

### Requirement: User Management

The console SHALL provide user management backed by paged list
(`POST /api/v1/system/users`), profile detail (`GET /api/v1/system/users/{id}`), profile
edit (`PUT /api/v1/system/users/{id}`), delete (`DELETE /api/v1/system/users/{id}`),
password reset (`PUT /api/v1/system/users/{id}/password`), and
enable/disable (`PUT /api/v1/system/users/{id}/enable`). A duplicate-username rejection SHALL
surface the backend's `A`-class `msg` on the form. The create request's `password` and the
reset request's `newPassword` SHALL be SM2-encrypted with the session-cached public key from
`GET /api/v1/system/auth-key` (C1C3C2 hex — coordination password-transport-encryption D4/D6)
inside the API-client boundary (`src/api/users.ts` keeps raw-password signatures; the typed
value never reaches the wire as plaintext). A backend `A0400` rejection SHALL surface
through the same message path as other `A`-class failures on the form. The list SHALL render
the columns 用户+账号 / 角色 / 科室 / 职称 / 手机号 / 邮箱 / 启用 / 创建人+创建时间 / 操作; the
role chips come from the row payload's `roleNames` (no session-profile substitute). The
create and edit dialogs SHALL carry the shared profile form (姓名/手机号/邮箱/性别/职称/
所属科室/角色/检查类型/审核权限/签名) — the edit dialog prefills from the detail endpoint
and keeps 登录账号 disabled. Gender/title/exam-type/audit-tier options SHALL resolve through
the id-anchored session dict resolver (the batch map per the web-app-shell Dict Vocabulary
Batch Resolution requirement: 性别 = catalog 1004, 职称 = catalog 1005, the 检查类型 field =
the unified 设备类型 catalog 1024 per the 2026-11-12 modality unification ruling - the form
LABEL stays 检查类型, 审核权限 = catalog 1022) with raw-code fallback; the department options
SHALL come from the departments list client; the signature SHALL upload through the common
image upload endpoint as a controlled form control. Edit and delete affordances SHALL be
gated by the seeded `system:user:update` / `system:user:delete` button permissions; delete
SHALL confirm before calling the endpoint and a protected-account rejection SHALL surface the
backend's `msg`.

#### Scenario: Paged user list

- **WHEN** an administrator opens the user page
- **THEN** the user list renders and re-queries on filter/page change

#### Scenario: List columns render the profile payload

- **WHEN** the list returns rows with profile fields and `roleNames`
- **THEN** the 用户 column shows the display name above the account (the first-login
  password hint follows the name), the 手机号 and 启用 cells are centered, the 角色 chip
  text uses the table's body font size, and the 用户/角色/科室/职称/手机号/邮箱/创建人/
  创建时间 cells render the payload values (an unbound value renders BLANK —
  没有数据不要显示, project rule 2026-12-03; the empty-dash wording superseded); the operation verbs order 重置密码/修改/删除 and every icon-only action
  exposes its verb as a body-size styled hover tooltip

#### Scenario: Role chips come from the row

- **WHEN** any row carries `roleNames`
- **THEN** the chips render exactly those names — including rows that are not the
  current session user (the former 未提供 chip no longer appears)

#### Scenario: Duplicate username feedback

- **WHEN** a user is created with an existing username
- **THEN** the backend's duplicate-username message is shown and the dialog stays open

#### Scenario: Create dialog carries the profile form

- **WHEN** the administrator opens the create dialog
- **THEN** it offers 用户名/姓名/手机号/邮箱/性别/职称/所属科室/角色/检查类型/审核权限/
  签名/初始密码 with the required-field markers on 用户名/姓名/初始密码, and a successful
  submit returns to the refreshed list

#### Scenario: Exam-type and audit-tier selects are dict-driven

- **WHEN** the 检查类型 multi-select or the 审核权限 select renders its options
- **THEN** the options resolve through the id-anchored session dict resolver (the 检查类型
  field from catalog 1024, 审核权限 from catalog 1022) with the raw-code fallback on a
  missing catalog or failed fetch (the role-type-dict-web D4 precedent); 检查类型 submits a
  code array serialized as CSV

#### Scenario: Signature upload reuses the common transport

- **WHEN** the administrator picks a signature image in either dialog
- **THEN** the image flows through the common image upload endpoint, the control
  previews the stored path, and the dialog submits the path value (client-side
  extension/size validation mirrors the logo control; the path stays verbatim in the
  profile payload)

#### Scenario: Edit opens prefilled with detail

- **WHEN** the administrator presses 编辑 on a row
- **THEN** the dialog opens prefilled from `GET /api/v1/system/users/{id}` with 登录账号
  disabled, and a successful submit calls the profile update and refreshes the list

#### Scenario: Edit failure keeps the dialog

- **WHEN** the update is rejected (A-class msg or validation)
- **THEN** the dialog stays open with the backend `msg` on the form; no list reload

#### Scenario: Delete confirms then removes

- **WHEN** the administrator presses 删除 and confirms the Popconfirm
- **THEN** the delete endpoint is called and the row disappears from the list

#### Scenario: Protected-account delete rejection surfaces

- **WHEN** the backend rejects a delete (self or seed admin) with an `A`-class msg
- **THEN** the message surfaces as an error toast and the row stays

#### Scenario: Dict-driven gender and title with raw-code fallback

- **WHEN** the 性别/职称 options resolve (dict catalogs 1004/1005)
- **THEN** the selects render dict labels for stored codes; a code missing from the dict
  or a failed fetch renders the raw code as the label and one error message, never
  blocking the page (the role-type-dict-web D4 precedent)

#### Scenario: Department select lists departments

- **WHEN** the create or edit dialog opens
- **THEN** the 所属科室 select lists the live departments from the departments list
  client (label = department name, value = department id)

#### Scenario: Password and enable actions

- **WHEN** an administrator resets a user's password or toggles enable
- **THEN** the corresponding documented endpoint is called and the list reflects the result

#### Scenario: Encrypted password fields on create and reset

- **WHEN** the create dialog submits or the reset action confirms
- **THEN** the captured request body's `password` / `newPassword` value is a hex SM2
  ciphertext that differs from the typed value
- **AND** the backend accepts it (decrypt-then-BCrypt), so the operation succeeds exactly

#### Scenario: Edit and delete follow the new button permissions

- **WHEN** the session holds (or lacks) `system:user:update` / `system:user:delete`
- **THEN** the 编辑 / 删除 affordances render (or hide) accordingly, matching the
  button-perm-enforcement gating of the other row actions

<!-- synced from: user-edit-delete-profile-web 2026-11-11 -->

<!-- synced from: dict-batch-map-web 2026-12-03 (MODIFIED) -->

### Requirement: Role Management and Menu Assignment

The console SHALL provide role management backed by `GET /api/v1/system/roles/list`,
create (`POST /api/v1/system/roles`), edit (`PUT /api/v1/system/roles/{id}`), and delete
(`DELETE /api/v1/system/roles/{id}`). For each role, menus SHALL be assignable via a tree
with checkboxes that full-replaces the grant through `PUT /api/v1/system/roles/{id}/menus`.
The list is served by the real backend endpoint (the former dev-mock arrangement is
retired); its rows carry the `menuIds` grant echo that drives the assignment dialog's
initial checked set. The 类型 vocabulary SHALL be resolved from the data dictionary
(catalog 1020 「角色类型」 through the id-anchored session dict resolver - the
dict-lookup-by-id ruling 2026-11-19; the former by-name endpoint call is retired) instead
of a compile-time label map: the column renders the dict `value` matched by the row's
`type` code, and the create/edit drawers offer the dict's items as a Select (option value =
`code`, initialValue 10). When the dictionary lacks a code or the lookup fails, the
column falls back to raw-code rendering and one error message is surfaced — the page
never blocks, and the drawer's Select stays empty without breaking the CRUD round-trip
(the backend accepts the int as-is).

#### Scenario: Role CRUD round-trip
- **WHEN** an administrator creates, renames, and deletes a role
- **THEN** the documented endpoints are called and the list reflects the result

#### Scenario: Menu assignment is full-replace
- **WHEN** an administrator checks a set of menus for a role and saves
- **THEN** the checked set is sent as the role's complete grant
- **AND** reopening the dialog shows exactly that set

#### Scenario: Type label resolved from the dict
- **WHEN** the roles list loads with the 「角色类型」 dict carrying
  code 10 → 系统角色 and code 11 → RCP角色
- **THEN** each row's 类型 cell shows the dict value matched by its `type`
  with the established tag chrome (code 10 blue, other codes cyan)

#### Scenario: Unknown code falls back to the raw number
- **WHEN** a row's `type` has no entry in the dict items
- **THEN** the 类型 cell renders the raw numeric code — no blank cell

#### Scenario: Dict fetch failure degrades without blocking
- **WHEN** the dict lookup request fails
- **THEN** one error message is surfaced, the table still renders with raw
  codes, and the drawer's 类型 Select is empty but the CRUD round-trip still works

#### Scenario: Drawer offers dict categories
- **WHEN** the create drawer opens with the dict loaded
- **THEN** 类型 is a Select whose options are the dict items
  (label = value, value = code) with 系统角色 preselected (initialValue 10)
- **AND** submitting posts the selected numeric code unchanged

#### Scenario: One wire call per catalog per session
- **WHEN** the roles page re-lists, reopens a drawer, or the user navigates
  away and back within the session
- **THEN** the dict vocabulary resolves from the session batch map without any
  further dict wire call

#### Scenario: Status switch reflects and toggles the enable flag
- **WHEN** the roles table renders with the 状态 column and a row carries
  `enable = 1` (or `0`)
- **THEN** the centered switch shows 启用 (on) or 停用 (off) with the
  aria-label 启用 {role name}
- **AND** toggling sends `PUT /api/v1/system/roles/{id}/enable` with
  `{"enable": 1|0}` and the list re-reads the persisted value

#### Scenario: Toggle failure reverts the switch
- **WHEN** the toggle call fails (backend rejection or network error)
- **THEN** the switch reverts to its previous visual state and the backend
  message is surfaced — no optimistic persistence

<!-- synced from: role-type-dict-web 2026-11-09 -->

<!-- synced from: role-list-api 2026-11-09 -->

<!-- synced from: menu-management-web 2026-11-06 - REPLACES the former read-only
     "Menu Tree Visibility" requirement (see archive/menu-management-web delta). -->

### Requirement: Menu Management

The console SHALL provide menu management backed by the menu family
(`GET /api/v1/system/menus/tree`, `POST /api/v1/system/menus`,
`PUT /api/v1/system/menus/{id}`, `DELETE /api/v1/system/menus/{id}`) so administrators
can shape the directory/menu/button tree and author button permission strings:

- The page SHALL render the full tree (标题/类型 tag/`perms`/排序/可见) with per-node
  actions 新增下级, 编辑, 删除, gated client-side by the `system:menu:list` permission.
- The create/edit dialog SHALL collect type (目录 M / 菜单 C / 按钮 F), parent node
  (offering 根目录 (`upId = 0`) plus every non-`F` node and, when editing, not the
  node's own subtree), 标题, `perms`
  (buttons; free text with the `模块:资源:动作` convention), `path`/`component`
  (directories/menus), `icon`, `sort`, and `visible`.
- The 上级菜单 selector SHALL render on every create entry (toolbar 添加 defaults to
  根目录; row 添加子菜单 defaults to the clicked node) and in edit, where a top-level
  node displays 根目录.
- Deleting a node SHALL require confirmation; backend rejection messages (e.g. live
  children) SHALL surface on the page.

#### Scenario: Tree renders with types and perms

- **WHEN** an administrator opens the menu page
- **THEN** the directory/menu/button hierarchy renders with each node's type tag and,
  where present, its `perms` string

#### Scenario: Button node CRUD round-trip

- **WHEN** an administrator creates a button node under a menu with a `perms` string,
  edits it, and deletes it
- **THEN** each operation calls the documented endpoint and the tree reflects the result

#### Scenario: Delete rejection surfaces

- **WHEN** an administrator deletes a node that still has live children
- **THEN** the backend's rejection message is shown and the node remains in the tree

#### Scenario: Dialog guards the parent choice

- **WHEN** the create/edit dialog renders its parent TreeSelect
- **THEN** button nodes are not selectable as parents
- **AND** when editing a node, the node itself and its descendants are not selectable

#### Scenario: Toolbar create defaults to root

- **WHEN** an administrator opens the 添加 drawer from the toolbar
- **THEN** the 上级菜单 selector is visible and prefilled with 根目录
- **AND** saving sends `upId = 0`

#### Scenario: Root stays selectable in edit

- **WHEN** an administrator edits a top-level node
- **THEN** the 上级菜单 selector displays 根目录
- **AND** 根目录 remains a selectable choice so a node can be moved back to top level

<!-- synced from: menu-root-parent-option 2026-11-18 -->
<!-- synced from: web-foundation-auth-console 2026-11-05 -->

### Requirement: Dictionary Management
The console SHALL provide dictionary catalog management
(`/api/v1/system/dicts/catal/**`: list, create, edit, delete with duplicate-`code` feedback) and
per-catalog detail management (`/api/v1/system/dicts/detail/**`: list ordered by `sort`, create,
edit, delete).

#### Scenario: Catalog list and duplicate feedback
- **WHEN** an administrator creates a catalog with an existing live `code`
- **THEN** the backend's duplicate message is shown
- **AND** fresh codes persist and appear in the list

#### Scenario: Details ordered by sort
- **WHEN** an administrator opens a catalog's details
- **THEN** details return ordered by `sort` and CRUD round-trips through the documented endpoints

<!-- synced from: web-foundation-auth-console 2026-11-05 -->
<!-- synced from: audit-log-unify-web 2026-11-10 (the merged audit page) -->
<!-- synced from: log-query-date-range 2026-11-12 (日期段 filter bar, uid/月份 removed) -->

### Requirement: Operation Log Query
The console SHALL provide a SINGLE paged audit-log view of `GET /api/v1/system/logs` at
the route `/system/logs`, reachable as the 审计日志 menu entry in the 安全 group
(supersedes the separate 日志查询 / 登录日志 entries), gated by `system:log:list`,
rows newest first, no write affordances (append-only data). The page SHALL show BOTH
event families in one table with: 日期, 操作人, 类别 (dict-driven label from the
「审计日志类型」 catalog, raw-code fallback), 标题, 描述, IP, 操作系统, 浏览器, and
the operation-only 方法/URL columns rendering — for sign rows. The filter bar SHALL
offer: 类别 (dict-driven Select whose options render the dict VALUES — never the raw
codes), 账号 (account), and 日期段 (an antd RangePicker with the presets 今日 / 近7天 /
近30天 / 本月); the former 操作人ID (uid) and 月份 (dateYm) filters are REMOVED from
the page. The page SHALL send `beginDate`/`endDate` (`yyyy-MM-dd`) only when both
bounds are picked; filters AND-combine server-side. The page SHALL NOT render any
`session` field (credential anchor, server-excluded).

#### Scenario: Filtered log query
- **WHEN** an administrator queries the audit page with any filter combination
  (类别, 账号, 日期段)
- **THEN** rows from both event families return newest-first with paging

#### Scenario: Date-range drives beginDate/endDate
- **WHEN** the administrator picks a range and clicks 查询
- **THEN** the query carries `beginDate` and `endDate` as `yyyy-MM-dd` strings and the
  list resets to page 1

#### Scenario: Presets populate both bounds
- **WHEN** the administrator picks the 今日 preset
- **THEN** both bounds fill with today's date (近7天/近30天/本月 populate their spans
  the same way)

#### Scenario: Clearing the range removes both params
- **WHEN** the administrator clears the 日期段 picker and queries
- **THEN** the query carries neither `beginDate` nor `endDate`

#### Scenario: Dict values render in the 类别 dropdown (guard)
- **WHEN** the 类别 Select opens with the loaded 「审计日志类型」 catalog
- **THEN** each option displays its dict value (新增 / 登录失败 / …), not the raw code

#### Scenario: Dict-driven category filter and labels
- **WHEN** the page loads the 「审计日志类型」 dict
- **THEN** the 类别 filter is a Select of the catalog's items and the 类别 column
  renders the matching label
- **AND** when the dict fetch fails or lacks an entry, the column degrades to the raw
  code and one error message surfaces — the page never blocks

#### Scenario: Sign rows render BLANK for operation-only columns
- **WHEN** the table renders a sign-family row (type 10/11/12)
- **THEN** the 方法/URL cells render BLANK (没有数据不要显示, project rule
  2026-12-03 — the em-dash wording superseded); an operation row's cells show the
  values

#### Scenario: Read-only surface
- **WHEN** the audit page renders
- **THEN** it offers no mutation controls for log rows

#### Scenario: Menu-driven visibility follows the page permission
- **WHEN** a signed-in user's permission set lacks `system:log:list`
- **THEN** the 审计日志 menu entry is not visible to that user

### Requirement: Hospital Profile and Campus Table Management

The organization page SHALL render a hospital profile card on the left and a campus table on
the right. The hospital card SHALL show key profile fields and an edit action. The campus
table SHALL support keyword/status filtering and campus create/edit/default/delete actions.
The page SHALL NOT offer generic root creation, reparenting, or type changes during normal
operation. Mutation affordances SHALL follow `system:org:list`.

#### Scenario: Hospital and campuses render

- **WHEN** an administrator opens organization management
- **THEN** the left hospital profile card renders
- **AND** the right campus table renders one row per campus with code, default state, and
  status distinguishable

#### Scenario: Campus CRUD round-trip

- **WHEN** an administrator creates a campus, edits its profile, and deletes an empty campus
- **THEN** each operation calls the documented endpoint and the campus table reflects the
  result

#### Scenario: Root creation is not a normal action

- **WHEN** a hospital administrator opens the organization page
- **THEN** no generic new-root affordance is available
- **AND** creating another root through the API remains rejected by the backend

#### Scenario: Organization rejection surfaces

- **WHEN** the backend rejects a create, update, or delete because of controlled-tree rules
- **THEN** the page shows the backend message
- **AND** the hospital card and campus table are unchanged until a successful mutation

### Requirement: First-run Organization Profile Completion

The console SHALL support Option B initialization by rendering the seeded editable hospital
root and default campus. While the hospital root remains in its bootstrap state, the page
SHALL show a first-run completion hint. Administrators SHALL complete hospital details through
the existing hospital edit form; the page SHALL NOT offer root creation.

#### Scenario: First-run state renders

- **WHEN** an administrator opens organization management on a fresh deployment
- **THEN** the first-run hospital card and default campus row render
- **AND** a completion hint is shown without a generic root-creation control

#### Scenario: First-run profile is completed

- **WHEN** an administrator updates the hospital name, code, and profile through the edit form
- **THEN** the refreshed hospital card and campus table show the completed values
- **AND** the first-run hint is no longer shown

### Requirement: Campus Profile Management

The organization page SHALL collect and display hospital/campus profile fields:

- hospital and campus records: code, name, short name, status, province/city/district,
  address, contact, phone, email, logo URL, and sort;
- campus records additionally support marking one default campus per hospital.

Code SHALL be required for a new hospital or campus. Status SHALL default to enabled. Type
and parent SHALL not be edited in the form.

#### Scenario: Create campus profile

- **WHEN** an administrator submits a campus with code, name, region, address, contact, and
  status
- **THEN** the new campus appears in the campus table with those values

#### Scenario: Code is required

- **WHEN** an administrator submits a new campus without a code
- **THEN** the form blocks submission with a field-level required message

#### Scenario: Default campus remains unique

- **WHEN** an administrator marks a different campus as the default campus
- **THEN** the hospital has exactly one default campus after refresh

<!-- synced from: org-status-toggle-web 2026-11-06 -->

### Requirement: Organization Status Switch Uses Status Endpoint

The organization campus table SHALL render status as a switch consistent with user
management. Toggling the switch SHALL call `PUT /api/v1/system/orgs/{id}/status` with
`status: 0` or `status: 1`, then refresh the organization tree.

#### Scenario: Campus status toggle

- **WHEN** an administrator flips an enabled campus switch off
- **THEN** the client calls the dedicated status endpoint with `status: 0`
- **AND** the refreshed tree determines the switch state

### Requirement: Department Campus Filter Tree

The department page SHALL render a left hospital/campus tree as a filter. The tree SHALL
contain only the hospital and campus nodes, never departments. Selecting the hospital SHALL
mean "all campuses"; selecting a campus SHALL filter departments to that campus.

#### Scenario: Departments of a selected campus

- **WHEN** an administrator selects a campus in the filter tree
- **THEN** the department table queries and displays only that campus's departments

#### Scenario: Hospital selection means all campuses

- **WHEN** an administrator selects the hospital root in the filter tree
- **THEN** the department table queries all campuses
- **AND** cross-campus rows show their campus names

#### Scenario: Tree is not a department editor

- **WHEN** an administrator views the left hospital/campus tree
- **THEN** no department nodes are rendered in the tree
- **AND** department actions are available from the right table context rather than tree
  department nodes

### Requirement: Department Table Management

The department page SHALL render a right-side department table with server-side pagination,
keyword filtering, and status filtering. It SHALL allow department creation and editing
through a dialog that requires a live, enabled campus owner. Mutation affordances SHALL
follow `system:dep:list`.

#### Scenario: Department table is paginated

- **WHEN** many matching departments exceed the page size
- **THEN** the table shows only the requested page
- **AND** the pager reports the total matched department count

#### Scenario: Keyword and status filtering

- **WHEN** an administrator filters by keyword and status
- **THEN** the table queries matching live departments by code/name and status
- **AND** changing the filter resets to the first page

#### Scenario: Department create campus context

- **WHEN** an administrator creates a department from a campus-filtered view
- **THEN** the dialog prefills that campus and requires it to be a live, enabled campus
- **AND** when the hospital-root view is selected, the dialog requires an explicit campus

#### Scenario: Hospital cannot own a department

- **WHEN** the selected node is the hospital root
- **THEN** the create dialog does not treat the hospital as the owner
- **AND** it requires a campus before submission

### Requirement: Department Code Handling

Department creation SHALL include the campus context, and the department code SHALL be
immutable after creation. Same-campus duplicate-code rejection SHALL surface on the code
field. Campus reassignment MAY be allowed, but the target campus SHALL be validated and the
code SHALL remain unchanged.

#### Scenario: Same code across campuses

- **WHEN** campus A and campus B each contain a department with code `radiology`
- **THEN** selecting campus A shows only campus A's department
- **AND** selecting campus B shows only campus B's department

#### Scenario: Code cannot be edited after creation

- **WHEN** an administrator opens the edit dialog for an existing department
- **THEN** the code field is read-only
- **AND** submitting the edit does not change the stored code

#### Scenario: Duplicate code in one campus

- **WHEN** an administrator creates a second `radiology` in the same campus
- **THEN** the backend rejection message appears on the code field
- **AND** the dialog remains open

<!-- synced from: button-perm-enforcement-web 2026-11-06 -->

### Requirement: Button-Level Affordance Gating

Console management pages SHALL gate each action affordance by its own button-level
permission string (the coordination inventory): the action renders only when the
session permission set contains that string. The action column itself remains gated by
the page permission. Affordances sharing one endpoint share one perm string (新建机构
with 新建根机构; 新建根节点 with 新增下级). Disabled-until-selected affordances keep
their existing disabled logic and additionally require the perm. Read-only pages (log
queries) carry no gated affordances.

#### Scenario: Ungranted action stays hidden

- **WHEN** a user's session holds the 角色管理 page perm but not `system:role:delete`
- **THEN** the role list renders with 新建角色/编辑角色/菜单授权 (as granted) but no
  删除角色 affordance

#### Scenario: Granted action appears

- **WHEN** the session additionally contains `system:role:delete`
- **THEN** the 删除角色 affordance renders for role rows

#### Scenario: Page perm still gates the column

- **WHEN** a session holds button perms but somehow lacks the page perm
- **THEN** no action column renders (the page surface itself is route-gated by the
  page perm; the server remains authoritative either way)

<!-- synced from: workstation-context-web 2026-11-06 - W-node model (user ruling
     2026-11-06: workstation = menu tree node type W, granted through roles; the
     per-user assignment requirement drafted in this change was dropped before
     implementation - see archive/workstation-context-web) -->

### Requirement: Workstation Type in Menu Management

The menu management type option SHALL include 工作站 (type W) so administrators can
create workstation nodes as L1 entries; the type tags SHALL label W as 工作站. The
per-user workstation assignment affordance in 用户管理 SHALL be absent (workstation
access flows through roles — the roles-page 菜单授权 tree covers W nodes).

#### Scenario: Workstation nodes are menu content

- **WHEN** an administrator creates an L1 node with the 工作站 type
- **THEN** the node renders with the 工作站 type tag in the tree
- **AND** no workstation assignment affordance exists in 用户管理

<!-- synced from: org-logo-upload-web 2026-11-06 -->

### Requirement: Organization Logo Upload Control

The organization profile dialogs (hospital + campus) SHALL bind the logo field to an
image upload control backed by `POST /api/v1/system/common/upload/image` (api spec §
Common Image Upload Endpoint): an AntD picture-card Upload, one image, validated
client-side (png/jpg/jpeg/webp, ≤2MB) BEFORE any request, with the successful
response's `data.path` stored as the form's `logoUrl` value (the org-save contract is
unchanged — still the `logoUrl` field of the org create/update body). The control
SHOULD render the current value as the tile image; a legacy absolute `http(s)`
value displays as-is, a stored relative `/profile/...` value resolves through the
static read-back segment. The former `Logo 地址` URL text input SHALL NOT remain.

#### Scenario: Upload round-trip fills the form value

- **WHEN** an administrator picks a valid 1MB png in the logo tile and the upload
  succeeds
- **THEN** `uploadImage` was called exactly once and the form's `logoUrl` equals the
  returned `data.path`
- **AND** saving the dialog submits that path in the org body (existing endpoint)

#### Scenario: Client-side validation rejects before any request

- **WHEN** the picked file is a `.gif` (or >2MB)
- **THEN** the rejection message surfaces and no network request is made

#### Scenario: Existing logo renders as the tile image

- **WHEN** the dialog opens for an org whose `logoUrl` is `/profile/avatar/.../x.png`
- **THEN** the tile shows that image (resolved same-origin via the static segment)
- **AND** an absolute `https://...` legacy value still renders as-is

#### Scenario: Upload failure keeps the dialog usable

- **WHEN** the upload request fails (backend `A0400` or transport `B0001`)
- **THEN** the error message surfaces on the page
- **AND** the previously stored `logoUrl` value is unchanged and the dialog stays
  open for retry

### Requirement: Device Archive Page Shell

The device page SHALL present the org tree as the selection context (shared `OrgTree`,
pure selection - the 科室 page shape) and a right-side paged device table for the
selected org. It SHALL support `type`, `status`, and `keyword` filtering with
server-side pagination. Labels for 设备类型 SHALL resolve by the dict VALUE token;
设备状态/归属类型 render through the by-code dict lookup with raw-code fallback.
Mutation affordances SHALL follow the `system:device:*` button perms.

#### Scenario: Org selection filters the table

- **WHEN** the administrator selects a campus node
- **THEN** the table queries that campus's devices only and the pager reports the
  matched total
- **WHEN** the hospital root is selected
- **THEN** the table queries without an org filter and shows every campus's devices
  (root = all campuses)

#### Scenario: Type and status filters

- **WHEN** the administrator filters by 设备类型 or 设备状态
- **THEN** the table queries with the type VALUE token and the status dict code, and
  resets to the first page

### Requirement: Device Archive Form and Delete

Device create/edit SHALL use a drawer organized as 基础信息 / 采购信息 / 接入与采集
sections. A successful create or edit SHALL refresh the table, and duplicate-code
rejection SHALL surface on the 编号 field with the drawer open. When the backend
rejects delete because live rooms still reference the device, the rejection message
(with the room count) SHALL surface to the user and the row SHALL remain.

#### Scenario: Create device through the drawer

- **WHEN** the administrator opens the create drawer, fills the required fields
  (编号/名称/类型/状态/归属类型/所属部门) and optional profile, access (`ae/ip/port`),
  and acquisition (`box*`, capture/prune) fields, and submits
- **THEN** the page posts to the real create endpoint, closes the drawer on success,
  and refreshes the current page

#### Scenario: Edit echoes and full-updates

- **WHEN** the administrator opens the edit drawer for a row
- **THEN** the form echoes the fetched detail and submitting performs the full update

#### Scenario: Delete guard surfaces the room count

- **WHEN** the administrator deletes a device still referenced by live rooms
- **THEN** the backend A0400 message (naming the room count) shows as an error
  notification and the table does not lose the row

### Requirement: Exam Room Page Shell

The room page SHALL present the org tree as the selection context and a right-side
paged room table (名称/编码, 状态, 绑定设备 with its AE, 负责科室) with name and
department filtering. It SHALL provide a row status toggle via the status endpoint
and delete. The status label renders through the dict lookup; the page carries no
类型 column (诊室类型 dissolved, ruling 2026-11-12). Mutation affordances SHALL
follow the `system:room:*` button perms (启停 gated by `system:room:status`).

#### Scenario: Room list shows the bound device by reference

- **WHEN** the table renders rooms for the selected org
- **THEN** each row shows the bound device's name and AE from the server-resolved
  summary (empty state when unbound)
- **AND** the page never renders device access fields from the room row itself

#### Scenario: Department filter narrows the list

- **WHEN** the administrator filters by 负责科室 or room name
- **THEN** the table queries with those parameters and resets to the first page

#### Scenario: Status toggle row action

- **WHEN** the administrator toggles a room's 启用 switch (perm-gated)
- **THEN** the page calls the status endpoint with the next dict code and reflects the
  server answer, reverting the switch on failure

### Requirement: Exam Room Device Binding

The room form SHALL be organized as 基础信息 / 绑定设备 / 叫号设置 sections. 绑定设备
SHALL pick from the org's live devices (picker dialog listing name/code/type) and
SHALL echo the bound device's AE/IP/Port read-only from the room detail response.
The page SHALL never invent or edit device access fields on the room form. The
picker SHALL mark devices already bound to another live room of the org (any
department, any enable status) as disabled with an 已绑定 tag, and SHALL keep the
room being edited's own bound device selectable (当前绑定 tag); a backend
duplicate-binding rejection still surfaces through the save error path.

<!-- synced from: room-device-exclusive-binding 2026-12-01 -->

#### Scenario: Create room with device binding

- **WHEN** the administrator creates a room, selects 负责科室, optionally binds a
  device from the picker, and submits
- **THEN** the page posts to the real create endpoint and refreshes on success
- **AND** the drawer's device echo after save comes from a fresh detail fetch, not
  local state

#### Scenario: Rebind or clear the device

- **WHEN** the edit drawer submits a different device, or clears the binding
- **THEN** the room row re-renders with the new device summary (or empty state)

#### Scenario: Picker disables devices bound to another room

- **WHEN** the picker dialog lists the responsible department's devices and one of
  them is bound to another room of the org (any department, any enable status)
- **THEN** that row renders disabled with the 已绑定 tag and cannot be picked
- **AND** the edited room's own bound device stays selectable with the 当前绑定 tag

<!-- synced from: exam-item-table-polish-web 2026-11-18 -->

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

### Requirement: Exam Method Page

The console SHALL render the 检查方法 page (component `setting/exam-method/index`):
检查类型 filter, 名称/编码 keyword search, table (方法名称 / 方法编码 / 检查类型 —
NO 创建时间 column) whose row affordances gated by `setting:method:*` ride the shared
console-table chrome (icon-only 编辑 / 删除 — 删除 carries the delete glyph; the
操作 header carries the refresh affordance at its right edge re-running the current
page query), Drawer form (检查类型 readout, 方法名称, 方法编码, 排序).

#### Scenario: Method CRUD round-trips the real API

- **WHEN** the user creates, edits, then deletes a method
- **THEN** each action hits `/api/v1/setting/exam-methods` and the table reflects the
  server state after each action

#### Scenario: No 创建时间 column

- **WHEN** the table renders
- **THEN** the columns are 方法名称 / 方法编码 / 检查类型 / 操作 and no 创建时间
  header renders

#### Scenario: 操作 header carries the refresh affordance

- **WHEN** the table renders
- **THEN** the 操作 header shows the refresh glyph at its right edge and 删除
  carries the delete glyph
- **AND** clicking the refresh re-runs the current page query

### Requirement: Report Template Page

The console SHALL render the 报告模板 page (component `setting/rep-template/index`)
with a 公共/个人 Segmented scope switch (radio options) above the left folder/tree —
检查类型 select + 新建目录 in the tool row; the left tree renders DIRECTORIES ONLY
(2026-11-20 ruling: template leaves never render on the left — templates are
managed in the right table), directory nodes carry 新建子目录/编辑目录/删除节点.
The right pane keeps the paged template table (模板名称 / 影像学表现 / 影像意见)
under the selected node with the name-filter tool row; its 操作 column SHALL ride
the shared console-table chrome: icon-only row verbs 编辑 / 删除 gated by the
scope-keyed family (删除 carrying the delete glyph), with the refresh affordance
pinned to the right edge of the 操作 header re-running the current page query.
Template authoring is DUAL-FORM (2026-11-18 ruling): the 添加模板 / 编辑 surface
carries a 简单模板/分节模板 mode — BOTH modes share the SAME 影像学表现/影像意见
textareas reading/writing the prose columns (rep-temp-content-v3
2026-12-03: every template has exactly one 所见 + one 意见 regardless of form — the
pair is form-independent); 分节模式 opens the WIDE drawer rendering the
section cards FIRST with the shared pair inputs BELOW them (节区 → 表现 → 意见 —
the report paper's three-block order, order ruling 2026-12-03)
(each card: the 节名 edited IN PLACE inside the card head — a borderless
input carrying the example placeholder 节名（如：心腔、肝脏）with the gray
positional 节 N tag beside it; 测量项 row editor 项目/单位/正常范围 with add/remove (user ruling 2026-11-20 follow-up: the row field reads 项目, ex-名称)
— the 项目 code input is RETIRED, the code rides a nullable passthrough so legacy
rows keep theirs across the full-replace PUT; the per-section 所见 textarea is
RETIRED (v3 sections carry no prose); the verbs 折叠/
展开, 删除节, 删除测量项, 添加测量项 rendered ICON-ONLY with their aria-labels).
The former bottom 影像意见 block writing `content.impression` is RETIRED — the
意见 rides the shared pair input. The template
drawer width is FIXED at 960px (2026-11-19 ruling) — switching the mode never
resizes it. The 测量项 正常范围 editor is the v2 UNION editor
(rep-temp-normal-range): a per-row Select (区间/文本; user ruling 2026-11-20 —
ex-Segmented) — 区间 renders min/max InputNumbers (decimals allowed; a blank end
is a single-sided open interval) and 文本 renders a ≤64-char input; serialization
ALWAYS writes content version 3 (rep-temp-content-v3: sections carry name +
measures only, no prose keys) — 区间 with both ends empty serializes
`normal: null`, 区间 with at least one end serializes `{kind:'range',min,max}`,
文本 non-empty serializes `{kind:'text',text}`; the editor backfills the select
and inputs from the row's stored `kind` (no v1/v2 prose branch exists after the
server migration); submitting min > max is blocked client-side with a field-naming
message and NO request is issued. Converting 简单 → 分节 keeps the finding/
impression pair UNTOUCHED (both modes share the columns — the former
表现→首节所见 / 意见→content.impression mapping is retired) and starts an EMPTY
sections skeleton; converting 分节 → 简单 is
REFUSED with a warning (sections would be dropped). For structured rows the
right table's 表现 cell renders the row's finding column text UNIFORMLY with
simple rows — the former 「N 节 · M 项」 summary RETIRES (表现列全文 ruling
2026-12-03 — structured rows carry the pair too) — and the 意见 cell renders
the row's impression column. 添加模板 warns 请先选择目录 when no directory is
selected. Private-scope writes use the real owner binding; the page never offers
another user's private rows. Scope-keyed perm families gate the page
(2026-11-19 ruling): the Segmented 公共 option renders ONLY for users holding
`setting:temp:public:list` — without it the page is a personal-template library
defaulting to the 个人 scope; the default scope is 公共 only when
`setting:temp:public:list` is held; and EVERY template action
(新建目录/新建子目录/编辑目录/删除节点/添加模板/表格编辑与删除) keys its
`hasPerm` check on the CURRENT scope — 公共 scope consults the
`setting:temp:public:*` family, 个人 scope the base `setting:temp:*` family.

<!-- synced from: rep-template-structured-content 2026-11-19 -->
<!-- synced from: rep-temp-scope-perms 2026-11-19 -->
<!-- synced from: rep-temp-normal-range-web 2026-11-19 -->
<!-- synced from: rep-temp-ops-chrome-web 2026-11-20 (the right-table 操作 column rides the shared console chrome: actions/onRefresh — the refresh glyph pinned to the 操作 header's right edge, 删除 carrying the delete glyph) -->
<!-- synced from: rep-temp-tree-dirs-only-web 2026-11-20 (the left tree renders DIRECTORIES ONLY: template leaves pruned at load — templates are managed in the right table) -->
<!-- synced from: rep-temp-normal-kind-select-web 2026-11-20 (the measure row's 正常范围 kind control is a per-row Select 区间/文本 — user ruling ex-Segmented; union semantics unchanged) -->
<!-- synced from: rep-temp-section-title-echo-web 2026-11-20 (section card titles echo the typed 节名 — 节名未填 while empty, gray 节 N tag kept; prototype 拍板点 1) -->
<!-- synced from: rep-template-ux-polish-web 2026-11-20 (ux-polish batch: 预览→footer-button modal, card verbs icon-only, 节名 edits in place in the card head ex-title-echo, 项目 code input retired, 节所见→影像所见→所见, 影像学意见→影像意见; sev pair relaxes code to optional) -->
<!-- synced from: rep-temp-section-label-web 2026-11-20 (the per-section findings label renames AGAIN: 影像所见→所见 — a section may itself be named 影像所见; the body label must not read as a second section name) -->
<!-- synced from: rep-temp-preview-measure-table-web 2026-11-20 (the measure row editor field renames 名称→项目) -->
<!-- synced from: rep-temp-content-v3 2026-12-03 (content v3: the pair inputs ride BOTH modes reading the columns — 分节模式 renders 节区 first with the pair BELOW it, the paper's three-block order; per-section 所见 textarea retired, bottom 影像意见 block retired ex-content.impression, conversion maps nothing, right-table 表现/意见 cells read the columns UNIFORMLY — the 「N 节 · M 项」 summary retires, serialization pins version 3) -->

#### Scenario: Tab toggle switches scope without cross-leak

- **WHEN** the user switches from 个人 to 公共 scope
- **THEN** tree and table reload with type=1 data, and switching back reloads the
  user's own type=2 tree

#### Scenario: Directory node creates a child directory

- **WHEN** the user uses a directory node's 新建子目录 action
- **THEN** the directory drawer opens pre-bound to that node in the 上级 select
  and saving shows the new directory in the left tree

#### Scenario: Tree renders directories only

- **WHEN** the tree renders for the selected 检查类型 and scope
- **THEN** only directory nodes (flag=0) appear — template leaves never render
  on the left (templates are managed in the right table's 操作 column)
- **AND** the auto-anchored selection is the first directory, so 添加模板 is
  usable without a manual pick

#### Scenario: 公共 option hidden without the public list perm

- **WHEN** a user without `setting:temp:public:list` opens the page
- **THEN** the Segmented shows only the 个人 option, the initial scope is 个人
  (no 公共 tree/table request is issued), and the page reads as a personal
  template library

#### Scenario: 公共 scope actions consult the public family

- **WHEN** a user holding `setting:temp:public:list` but neither
  `setting:temp:public:create` nor `setting:temp:public:update` switches to the
  公共 scope
- **THEN** the tree/table read fine while 新建目录/新建子目录/添加模板/编辑
  affordances are hidden — and the same affordances reappear on the 个人 scope
  when the base family is held

#### Scenario: 个人 scope actions keep the base family

- **WHEN** a user holding the base family (no public family) works on the 个人
  scope
- **THEN** 新建目录/新建子目录/添加模板/编辑/删除 all consult
  `setting:temp:*` and behave exactly as before this change

#### ~~Scenario: Card title echoes the typed 节名~~

*Deprecated 2026-11-20 — superseded by the 「节名 edits in place inside the card
head」 scenario below (rep-template-ux-polish-web: the title-echo rendering and the
standalone body row are retired — the 节名 edits directly inside the card head).
Body preserved for history.*

- **WHEN** the user types a 节名 into a section card (and while the card is empty)
- **THEN** the card title shows the typed name live — the gray positional 节 N
  tag stays beside it for reference; an empty card shows 节名未填 until filled
  (the 节名-required save guard is unchanged)

#### Scenario: 节名 edits in place inside the card head

- **WHEN** the user types a 节名 into a section card's head input (and while the
  card is fresh)
- **THEN** the borderless head input carries the example placeholder and the
  gray 节 N tag stays beside it; no standalone 节名 row renders in the card
  body (the 节名-required save guard is unchanged)

#### Scenario: 区间 normal serializes the v2 range variant

- **WHEN** the user switches a measure row to 区间, enters min 19 / max 40 (and in
  another row leaves max blank with min 3)
- **THEN** the saved content carries `{kind:'range',min:19,max:40}` and
  `{kind:'range',min:3,max:null}` at version 3 (the normal-range v2 UNION shape is
  unchanged — the name rides the normal-range v2 ruling, the content version moves to 3)

#### Scenario: 文本 normal serializes the v2 text variant

- **WHEN** the user switches a measure row to 文本 and enters 阴性
- **THEN** the saved content carries `{kind:'text',text:'阴性'}`

#### Scenario: Empty normal serializes null

- **WHEN** a measure row's 区间 inputs are both left empty
- **THEN** the saved content carries `normal: null` for that measure

#### Scenario: Inverted range is blocked client-side

- **WHEN** the user enters min 40 / max 19 and submits
- **THEN** the submit is blocked with a message naming 正常范围 and no create/update
  request is issued

#### Scenario: Backfill reads the stored kind

- **WHEN** the user edits a structured row whose measure carries a text variant
- **THEN** the row editor's kind select shows 文本 with the stored text input; a
  range variant row shows 区间 with the stored ends

#### Scenario: 操作 header carries the refresh affordance

- **WHEN** the right template table renders
- **THEN** the 操作 header shows the refresh glyph at its right edge and 删除
  carries the delete glyph (编辑 the edit glyph)
- **AND** clicking the refresh re-runs the current page query (current scope,
  directory, name filter, page)

#### Scenario: Sectioned drawer edits the shared pair

- **WHEN** the user opens a structured template's 编辑 drawer
- **THEN** the drawer shows the 影像学表现/影像意见 textareas (carrying the row's
  pair texts) BELOW the section cards (节区 → 表现 → 意见), and the cards carry NO
  per-section 所见 input and NO bottom 影像意见 block exists

#### Scenario: Conversion keeps the pair and starts an empty skeleton

- **WHEN** the user converts a simple template to 分节模板
- **THEN** the finding/impression texts stay exactly as typed and the content
  starts as an empty sections skeleton (no 表现→首节所见 mapping, no
  content.impression write)

#### Scenario: Structured row rejects v2-shaped content on save

- **WHEN** a save serializes the sectioned draft
- **THEN** the content body carries version 3 and sections of name + measures only,
  and a hand-crafted v2-shaped body (a section finding key or a top-level
  impression key) is rejected by the server naming the field

### Requirement: Number Rule Page Shell

<!-- synced from: number-rule-modality-scope 2026-11-23 (适用范围 column: 全局 vs modality token) -->
The 号码规则 page SHALL render a paged rule table (规则类型, 适用范围, 前缀, 后缀, 流水长度,
日期戳, 当前流水, 状态) against the SYSTEM service's list endpoint
(`/api/v1/system/number-rules`) with toolbar affordances gated by the `system:number:*`
button perms. The page SHALL mount under the 系统管理 subtree per the migrated menu
seeds (the 患者配置 entry retires) and follow the console page shell patterns. The
适用范围 column SHALL render 全局 for a NULL-modality rule and the modality token for a
scoped rule:

#### Scenario: Page loads against the real backend

- **WHEN** an administrator opens the 号码规则 page
- **THEN** the table queries the system service's list endpoint and renders each
  family's active rule row with its current serial value

#### Scenario: Toolbar follows button perms

- **WHEN** the signed-in user lacks `system:number:create`
- **THEN** the 新建 affordance is hidden or disabled and no create drawer opens

#### Scenario: Scope column distinguishes global and scoped rows

- **WHEN** the list renders a NULL-modality rule and a `CT`-scoped rule of one family
- **THEN** the 适用范围 column shows 全局 on the former and the modality token on the latter

### Requirement: Number Rule Form and Delete

<!-- synced from: number-rule-modality-scope 2026-11-23 (适用范围 select: '' sentinel ↔ NULL, id-anchored 1024 load, disabled edit echo, verbatim A0714) -->
Rule create/edit SHALL use a system-console drawer (`destroyOnHidden`, controls disabled while saving, footer 取消/保存 at the end) with fields 适用范围, 前缀, 后缀, 编号长度, 是否带日期/时间戳, 格式 and a 规则类型 SELECT over the platform families (影像号 / 检查号 / 预约号). The 适用范围 field SHALL be a SELECT defaulting to 全局 whose modality options come from the dict-1024 catalog loaded through the id-anchored items endpoint (rendered by their value token — the dict-1024 single-text model where the token IS the display name — and submitted as that same token, the modality-string storage shape). When stamping is enabled, the 格式 field SHALL offer live items from the 「编号格式」 dictionary catalog (id 1029) and require a selection; each option value SHALL be the Java date/time pattern submitted in `stamp`. A successful submit SHALL close the drawer and refresh the table. Number-format validation (serial length bounds, prefix charset) SHALL surface on the offending field, and delete SHALL require confirmation:

#### Scenario: Create a rule with a dict-backed stamp format

- **WHEN** the administrator enables 日期/时间戳, chooses `yyyyMMdd` from 「编号格式」, and submits a valid create body
- **THEN** the drawer posts `stamp=yyyyMMdd`, closes on success, and the refreshed row shows that format

#### Scenario: Create a stamped rule

- **WHEN** the administrator creates a rule with a prefix, 4-digit serial length, and
  the date stamp enabled
- **THEN** the drawer posts to the system create endpoint, closes on success, and the
  new row shows the stamp flag

#### Scenario: Edit echoes the stored format

- **WHEN** an administrator opens a stamped rule for edit
- **THEN** the 格式 Select preselects the rule's stored `stamp` value

#### Scenario: Missing format blocks submit

- **WHEN** stamping is enabled but no format is selected
- **THEN** the validation message renders on the 格式 field and the drawer stays open

#### Scenario: Invalid serial length surfaces on the field

- **WHEN** the form is submitted with an out-of-range 编号长度
- **THEN** the error renders on the 编号长度 field and the drawer stays open

#### Scenario: Delete requires confirmation

- **WHEN** the administrator deletes a rule
- **THEN** a confirmation step runs first and a successful delete removes the row from the table

#### Scenario: Rule type selects the platform family

- **WHEN** the administrator opens the create drawer
- **THEN** the 规则类型 field offers the platform families (影像号/检查号/预约号) instead of a fixed 影像号 value

#### Scenario: Scope defaults to global and submits the token

- **WHEN** the administrator opens the create drawer
- **THEN** the 适用范围 Select preselects 全局, and choosing a modality option submits
  that option's dict-1024 value token in `modality` (choosing 全局 submits NULL)

#### Scenario: Edit echoes the stored scope

- **WHEN** an administrator opens a scoped rule for edit
- **THEN** the 适用范围 Select preselects the rule's stored modality (rendered as its
  value token — the dict-1024 single-text model; a token outside the loaded catalog
  echoes raw)

#### Scenario: Scoped duplicate-active rejection surfaces verbatim

- **WHEN** the administrator activates a rule whose family × scope already has another
  active rule
- **THEN** the server's duplicate-active rejection renders verbatim and the drawer
  stays open

<!-- synced from: number-rule-unification-web 2026-11-19 (the page migrated to the system IA: system:number:* perms, /system/number-rules, platform-family type select; the patient-side surface retired) -->
<!-- synced from: number-rule-format-dict-web 2026-11-20 (dict-backed 格式 Select over the id-anchored 「编号格式」 catalog 1029; drawer chrome per the system-console conventions; 流水长度 renamed 编号长度) -->

<!-- synced from: dict-batch-map-web 2026-12-03 (MODIFIED) -->

### Requirement: Modality Catalog Resolution by Id

The setting pages (检查项目/检查部位/检查方法/报告模板) SHALL resolve the shared
modality dict catalog by its deterministic id 1024 through the session dict resolver's
batch map (the web-app-shell Dict Vocabulary Batch Resolution requirement) - never by
catalog name (dict-lookup-by-id ruling 2026-11-19: the id never moves, the operator may
rename the catalog). The single `items-by-id` endpoint remains the live fallback transport;
the pages' runtime wire call is the one session batch.

#### Scenario: Pages load against the id anchor

- **WHEN** a setting page loads its 检查类型 filter options
- **THEN** the options come from the session resolver's catalog-1024 lookup (the session's
  one batch wire call), and the page loads its list against the real setting endpoints

#### Scenario: Catalog rename is invisible to the pages

- **WHEN** catalog 1024 is renamed (display-text change)
- **THEN** the setting pages keep loading the same vocabulary without code change

### Requirement: Template Placeholder Convention and Live Preview

The 报告模板 editing surface SHALL keep storage PLAIN TEXT and own all
report-shape treatment at the render layer. The 【左|右】 delimited token
(doctor-typed; | separates quick-pick candidates; the whole bracket is
replaced with the actual finding at report time; an unpaired 【 degrades to
literal text) SHALL highlight with the warning-class amber tint (`.rep-ph`)
in the 报告预览 modal and in the right table's prose 影像学表现/影像意见
cells. The 报告预览 SHALL be an ON-DEMAND modal — the template drawer's
footer carries a 预览 button summoning it (the always-on bottom block is
retired, ux-polish 2026-11-20); the modal renders the current draft — one
paragraph per line with a 2em first-line indent (the print shape) and, in
分节模式, the B-form mini measure table per section followed by the 影像学所见
paragraphs and the 影像学意见 paragraph (the report paper's three-block order;
the per-section 所见 paragraphs are retired — v3 sections carry no prose,
rep-temp-content-v3 2026-12-03) — the 检验报告 TWO-UP
layout: each table row carries TWO 项目 / 结果 / 参考范围 / 单位 groups
(in that exact column order) separated by the ONE center vertical rule
(rep-temp-preview-measure-table-web 2026-11-20: the table draws its outer
frame + row lines + the center rule in the standard border token —
表格线要明显 — while every OTHER vertical column line is suppressed; the
HEADERS render CENTERED; the unit stays a SEPARATE column since complex
English units like g/l cannot fold into a header parenthesis; an odd measure
count leaves the second half blank; 结果 stays always — on the template —
the template carries the reference, the report carries the actual; 单侧开区间
`19 ~` / `~ 40`, both ends empty renders —). The 报告预览 modal body renders at a generous default
height (70vh, internal scroll). The 插入占位 affordances SHALL be retired outright
(rep-template-placeholder-insert-retire-web 2026-11-20: the card's and both
prose fields' buttons are gone — the token types by hand). The 影像学表现
textarea renders FOURTEEN rows (user ruling 2026-11-20 follow-up, 3→6→10→14 across the day; the
pair inputs are shared across both modes — the former per-section 所见 row count retires with it).
Save SHALL normalize leading whitespace per line on 影像学表现/影像意见 — the
indent belongs to the renderer, never the stored text.

<!-- synced from: rep-temp-placeholder-preview-web 2026-11-20 (the 【左|右】 placeholder convention: amber .rep-ph highlight, render-layer paragraph/indent treatment, save-time leading-whitespace normalization) -->
<!-- synced from: rep-template-ux-polish-web 2026-11-20 (报告预览 becomes an on-demand footer-button modal — the always-on bottom block retired) -->
<!-- synced from: rep-template-placeholder-insert-retire-web 2026-11-20 (插入占位 affordances retired outright — the 【左|右】 token types by hand) -->
<!-- synced from: rep-temp-section-label-web 2026-11-20 (影像所见 → 所见 across the per-section label/aria/placeholder and this requirement's wording) -->
<!-- synced from: rep-temp-preview-measure-table-web 2026-11-20 (the preview measure table lands its final shape: 检验报告 two-up layout — 项目/结果/参考范围/单位 ×2 per row, outer frame + row lines + ONE center rule, other verticals suppressed, centered headers, unit a separate column; modal body 70vh; 所见 textarea FOURTEEN rows) -->
<!-- synced from: rep-temp-content-v3 2026-12-03 (preview renders sections' tables then the shared pair paragraphs — per-section 所见 paragraphs retired; normalization covers the pair inputs only) -->

#### Scenario: Live preview renders the print shape

- **WHEN** the drawer's 影像学表现 carries two lines including a 【左|右】 token and
  the user clicks the footer 预览 button
- **THEN** the 报告预览 modal opens showing the token highlighted amber and each
  line as a paragraph with a 2em first-line indent
- **AND** in 分节模式 the modal renders each section's 节名 and mini measure table
  (reference range `19 ~ 40` for a two-sided band), followed by the 影像学所见
  paragraphs and the 影像学意见 paragraph

#### Scenario: Placeholder tokens highlight in the right table

- **WHEN** the template table renders a prose row whose 表现/意见 carries a
  token
- **THEN** the token renders highlighted inline (`.rep-ph`) within the cell

#### ~~Scenario: 插入占位 splices at the caret~~

*Deprecated 2026-11-20 — superseded by the retirement above
(rep-template-placeholder-insert-retire-web: all 插入占位 affordances are gone —
the 【左|右】 token types by hand). Body preserved for history.*

- **WHEN** the user clicks 插入占位 on an empty 表现 textarea and keeps typing
- **THEN** the token lands first and the typing continues right after it (the
  caret re-anchors after the token on the next frame)

#### Scenario: Save normalizes leading whitespace per line

- **WHEN** a save carries a line starting with full-width spaces
- **THEN** the stored prose drops them (the 2em indent is render-layer CSS)

### Requirement: 预约设置 Page

The console SHALL render the 预约设置 page (menu component `setting/exam-slot/index`, the
检查配置 family leaf ② seeded) behind `setting:slot:list`, listing the per-modality
pre-registration policies from the real `/api/v1/us/slot-configs`: columns 模态 / 开台时段
粒度（分钟）/ 每时段容量 / 开台时间窗 (the windows rendered as the structured `08:00–12:00`
pair list). 新建/编辑 SHALL open ONE drawer (平铺单列分节, no Tabs — the drawer rulings:
closable end-top-right, maskClosable false, the Switch 一行式 where applicable,
ConsoleFormHint for the fail-closed semantics) collecting the modality token (a dict-1024
SELECT; immutable on edit with the stored token shown disabled), the granularity (default
30) and capacity (default 4), and the open windows (a start/end time-pair editor; empty =
未开台). Every affordance SHALL gate on `setting:slot:{create,update,delete}` (the button
nodes ② seeded); the backend's A0400 refusals (the duplicate modality, the immutable token)
render verbatim and keep the drawer open.

#### Scenario: The page lists the live policies

- **WHEN** a user holding `setting:slot:list` opens the 预约设置 leaf
- **THEN** the live per-modality policies render with the modality tokens, the
  granularity/capacity values, and the decoded window pairs from the real backend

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
  reached

### Requirement: 检查类型 List Filter

The 预约设置 list SHALL offer a 检查类型 filter in the tool row, sourced from the
same dict-1024 items the drawer's select uses. The filter SHALL narrow the table
client-side (no additional list request); clearing the filter SHALL restore the
full list.

#### Scenario: Selecting a type narrows the list in memory

- **WHEN** the operator picks a 检查类型 in the filter
- **THEN** the table shows only that type's policy row
- **AND** no additional `GET /us/slot-configs` request is issued (the narrowing
  rides the mount-time payload)

#### Scenario: Clearing the filter restores the full list

- **WHEN** the operator clears the filter (allowClear)
- **THEN** every configured policy row renders again

### Requirement: Drawer Lifecycle Status Controls

Binary lifecycle status fields in the organization, department, and room drawers SHALL
use the number-rule drawer pattern: they SHALL NOT use a Select; the create drawer SHALL
hide status and submit the record enabled; the edit drawer SHALL render status as a
Switch in the common boolean-switch row. Organization and department switches SHALL save
through their existing profile update APIs; the room switch SHALL use the existing room
status endpoint. Dedicated table status switches SHALL remain unchanged.

#### Scenario: Create drawer hides lifecycle status

- **WHEN** an administrator opens an organization, department, or room create drawer
- **THEN** the drawer renders no status Select or status Switch
- **AND** submitting creates the record with enabled status

#### Scenario: Edit drawer uses the status Switch

- **WHEN** an administrator opens an organization, department, or room edit drawer
- **THEN** the drawer renders status as a Switch, not a Select
- **AND** changing organization or department status persists through the profile update request
- **AND** changing room status persists through the room status endpoint

<!-- synced from: exam-body-device-field-cleanup 2026-11-26 -->

### Requirement: Device-Facing Field Maintenance

The three catalog pages — 检查项目, 检查部位, 检查方法 — SHALL additionally expose
the device-facing fields in their edit/create forms and echo them in their tables:
检查项目 gains 设备描述 (`deviceDesc`), 检查部位 gains 部位token (`deviceBodyPart` —
the DICOM Body Part Examined defined term), 检查方法 gains 设备描述 (`deviceDesc`).
All are optional Latin inputs (the Chinese originals stay the required identities);
the create/update payloads carry them verbatim and the page tables render them (a
device column per page, alongside the Chinese name). 检查部位 has no 拉丁名 input —
its device field set is the single Body Part term.

#### Scenario: The catalog forms maintain the device fields

- **WHEN** an administrator edits a 检查项目 / 检查部位 / 检查方法 and fills the
  device fields
- **THEN** the update payload carries them and the refreshed table shows them in
  the device column
- **WHEN** the device fields are left blank
- **THEN** the record persists with NULL device fields and the table renders the
  device cell BLANK (没有数据不要显示, project rule 2026-12-03 — the em-dash
  wording superseded)

#### Scenario: The demo catalog ships the device values

- **WHEN** the demo catalog is seeded (the 34 bodies / 46 items / 58 method links)
- **THEN** every seeded row carries its drafted device values — body rows only the
  Body Part term (the Latin body names went away with `device_name`; item/method
  rows keep their 设备描述) — so the workbench and the future MWL composer see a
  complete device-facing catalog on a fresh install

<!-- synced from: us-rail-card-v2 2026-11-27 (ADDED requirement - the 2026-11-26
     cancel-glyph ruling: a cancel is a state transition, not a deletion) -->

### Requirement: Cancel Verb Glyph

Icon-only actions for 单据取消 verbs SHALL carry the ×-in-circle cancel glyph through
the shared ACTION_ICONS `cancel` key, and the cancel key SHALL NOT be used for
physical-deletion verbs.

#### Scenario: 单据取消 actions ride the cancel glyph

- **WHEN** a console surface renders an icon-only action for a 单据取消 verb (取消登记,
  取消预约 — any verb that transitions a persisted document into a cancelled status)
- **THEN** the action renders the ×-in-circle glyph (`CloseCircleOutlined` through the
  shared `cancel` ACTION_ICONS key) with the danger styling and the verb Tooltip

#### Scenario: 删除 verbs keep the trash glyph

- **WHEN** a console surface renders an icon-only action for a physical-deletion verb
- **THEN** the action renders the trash glyph (`remove`) — the `cancel` and `remove`
  keys never collapse into one another

<!-- synced from: report-print-template 2026-12-09 -->

### Requirement: Print Template Settings Page

The console SHALL expose the 打印模板 settings page as a new menu entry under
设置 → 报告配置 (perms `setting:printTemp:list`, seeded per the exam-setting menu
requirement), following the console settings-page conventions (ConsoleStationTable
list; drawer-form rulings for the editor; danger actions bare; empty values render
blank). The page presents: the template list (name, title, bound modality tags — an
unbound row reads the 通用 tag since the unbound template IS the fallback; enable;
the audit pair), the configurator for one template — form groups 基础 (name / title
text / title alignment / page margins), 页眉页脚
(hospital name, QR, footer note, condensed continuation line), 各区显隐与字号
(per-section switches, font sizes, alignments; patient-strip field flow with
visibility / ordering / row breaks; the measure-table row carries the inline group
count 1-3, column order 名称/测量值/参考范围/单位 fixed by the pipeline), 贴图
(single-image width) — with a live A4 preview pane driven by the
backend renderer asset and sample data that simulates the FULL multi-page pagination
(page i/N footers, continuation headers per the condensed-line setting, per-page
signature/footer pendants); the 检查类型 binding editor (full-replace selector over
the dict-1024 modality VALUE tokens with conflict feedback — every template binds,
no default-row exclusion). The page offers NO default-template switch and MUST NOT
offer free-form element positioning (no drag-and-drop canvas).

#### Scenario: Configurator edits mirror into the live preview

- **WHEN** the operator changes a knob (title text, a section switch, font size,
  inline group count) in the configurator
- **THEN** the A4 preview pane re-renders through the renderer asset reflecting the
  change before saving

#### Scenario: Binding editor replaces with conflict feedback

- **WHEN** the operator saves bindings containing a modality token already bound to
  another template
- **THEN** the page surfaces the conflict (identifying the token and the holding
  template) and keeps the editor open for correction

#### Scenario: Default switch updates the list state

- **WHEN** the operator views the template list or the configurator
- **THEN** no default-template affordance exists (no flag column, no switch verb —
  the mechanism is removed): unbound rows read the 通用 tag as the fallback marker

#### Scenario: Menu gate follows perms

- **WHEN** a role without `setting:printTemp:list` loads the console
- **THEN** the 打印模板 entry is absent from 报告配置; a role holding it sees and opens
  the page

<!-- synced from: us-same-name-date-query 2026-12-17 -->

### Requirement: Uniform Date Query Controls

The log query's date range control SHALL carry the house preset family (今天 / 昨天 /
近7天 / 近30天 — 近N天 is the N days INCLUDING today — served by the shared frontend
preset source used by every other date query control, user ruling 2026-12-17) and SHALL
fire the query immediately when the range completes or clears (pick-and-go, user ruling
2026-12-17): a completed range re-queries with beginDate/endDate, a cleared range
re-queries without them — the date control needs no separate 查询 click. The 类别/账号
filters keep the explicit 查询 button.

#### Scenario: Completing the date range fires the query

- **WHEN** the operator picks a preset or completes a manual range
- **THEN** the log query carries the full-day bounds (yyyy-MM-dd) with no 查询 click

#### Scenario: Clearing the date range re-queries without bounds

- **WHEN** the operator clears the date range
- **THEN** the log query re-runs carrying neither beginDate nor endDate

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

### Requirement: Lesion Tag Editor with Coordinate Picking

The tag editor SHALL create/edit tags with: name, color from the three-token palette
BLUE/GREEN/AMBER only (red is reserved for clinical warning — the palette offers no red),
and dot coordinates picked by clicking the base-map preview (the click point maps to the
stored percentage coordinates; clicking again re-picks). Editing an existing tag re-picks
by clicking; deletion is the console delete affordance gated by its own permission. Tag
name uniqueness per body and the palette restriction surface the backend refusals as form
errors.

#### Scenario: Click sets the tag coordinate

- **WHEN** the operator clicks a point on the base-map preview while editing a tag
- **THEN** the tag's coordinate fields update to that point's percentages of the image and
  the preview renders the tag's color dot there

#### Scenario: Palette offers no red

- **WHEN** the color picker opens for a tag
- **THEN** exactly the 蓝/绿/琥珀 three options render — no red option exists

### Requirement: Body Map Editor on the Exam Body Page

The 检查部位 page's 编辑部位 drawer SHALL carry a 示意图配置 entry — visible ONLY when
editing an EXISTING body (a body being created has no id to hang a base map on) —
opening a 720-wide Modal (the pathology-dialog family) that edits that body's base map
and lesion tags against the real `/api/v1/setting/body-maps|lesion-tags` endpoints. The
Modal SHALL present a two-pane layout: the base-map pane with upload/replace and a
移除底图 action as OVERLAY controls on the image itself (no header band, no timestamp
echo; soft-delete — tags stay configured, the sketch stops rendering), and the
lesion-tag pane with the tag list (selected-row chrome) and an INLINE tag form (name,
BLUE/GREEN/AMBER palette, sort) — no second-level drawer. Coordinate placement follows
the EIS interaction: with the inline form open a base-map click stages the pending
coordinate; with a plain selected row a base-map click repositions that tag immediately
(the save body is the full tag row — coordX/coordY stay @NotNull). Empty faces render
as genuine empty states. The standalone 部位示意图配置 page, its route
`/setting/body-maps` and its menu-paths mapping SHALL retire.

#### Scenario: The edit drawer's 示意图配置 entry opens the per-body modal

- **WHEN** the operator picks 示意图配置 in the 编辑部位 drawer of an existing body
- **THEN** the modal opens for that body showing its base-map preview (upload/replace
  when permitted) and its live lesion tags — empty faces render as genuine empty states

#### Scenario: Selecting a tag row and clicking the base map repositions it

- **WHEN** a tag row is selected in the modal and the base map is clicked
- **THEN** the tag's coordinates update to the click point's percentages and save
  immediately (no form round-trip)

#### Scenario: Base map removal keeps tags

- **WHEN** 移除底图 is confirmed in the modal
- **THEN** the base-map row soft-deletes, the tags stay listed, and the report sketch
  stops rendering for that body (no-base-image-no-render ruling)
