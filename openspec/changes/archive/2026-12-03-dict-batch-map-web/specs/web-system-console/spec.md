# Spec Delta

## MODIFIED Requirements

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
