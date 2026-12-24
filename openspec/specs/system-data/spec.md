# system-data Specification

## Purpose

Defines the platform-shared system data: dictionary catalogs/details (single-text
`value` entries for dropdowns and rendering; the catalog anchors its details by `caId`)
and operation-log storage/query - living in the shared `public` schema of the single
`lumen` database, managed through lumen-system, with the copied framework log machinery
finally wired to real tables.

<!-- synced from: system-data 2026-11-03 -->

## Requirements

<!-- synced from: rename-auth-to-system 2026-11-04 -->
<!-- V12 dict_catal_code_drop synced DIRECTLY (user ruling 2026-11-05: no change needed) -->

### Requirement: Dict Catalog Management
The service SHALL provide CRUD on `dict_catal` (dictionary catalog: `name` unique among
live rows - V12 dropped the `code` column outright, making the display name the only
human-facing key - plus `enable`, `sort`, `remark`, `cls`) exposed under
`/api/v1/system/dicts/catal/**` and guarded by the copied security chain. The duplicate
`name` SHALL be rejected with an `A`-class code (partial unique index
`uk_dict_catal_name WHERE deleted = 0`; V9 dropped the pinyin `initial` column).

#### Scenario: Create a catalog
- **WHEN** an authenticated administrator creates a catalog with a fresh `name`
- **THEN** it persists in `public.dict_catal` with `create_by` filled from the audit
  bridge

#### Scenario: Duplicate catalog name rejected
- **WHEN** a catalog is created with an existing live `name`
- **THEN** the service rejects it with an `A`-class code

### Requirement: Dict Detail Management
The service SHALL provide CRUD on `dict_detail` (dictionary detail: `caId` anchor to its
live catalog, `code` machine key, `value` as THE single text field carrying both the
display and the stored text, `tag`/`flag` spare slots, `color`, `css`, `sort`, `enable`,
`remark`) exposed under `/api/v1/system/dicts/detail/**`. The detail-level uniqueness is
the live `(caId, value)` pair, enforced service-side with an `A`-class rejection and
backstopped by the partial unique index `uk_dict_detail_ca_id_value WHERE deleted = 0`.
The by-id list endpoint takes a `?caId=` query parameter (V12 dropped the catalog
`code` column outright, so every anchor is `caId` - the seed catalog ids are stable:
1000 common_status, 1001-1007 the six real dictionaries; V9 had already removed the
denormalized `caCode` column and the duplicated `label` column, carrying the seeded
display text into `value`).

#### Scenario: Create a detail under a catalog
- **WHEN** a detail is created for a live catalog with `caId` and a fresh `value`
- **THEN** it persists anchored by `caId` with `value` as its text
- **AND** `create_by` is filled from the audit bridge

#### Scenario: Duplicate detail value under a catalog rejected
- **WHEN** a detail is created with a `value` that already exists as a live detail under
  the same catalog
- **THEN** the service rejects it with an `A`-class code

#### Scenario: List details by catalog id
- **WHEN** a client requests the details of a catalog `caId`
- **THEN** only live details of that catalog return, ordered by `sort`

### Requirement: Dict Seed Data
The Flyway migrations SHALL seed the starter dictionary set with explicit ids and
guarded statements (idempotent under re-run): `common_status` (启用/停用, its two
details carrying the display text in `value`, catalog re-based to id 1000) plus six real
person/org dictionaries curated from the rcp reference database - `bloodType`, `marital`,
`gender`, `jobTitle`, `idType`, `orgType` (catalog ids 1001-1007, detail ids offset by
100000), PLUS the user-profile business catalogs seeded by the user-page change:
the exam-type visibility vocabulary (CT/MR/US/... modality abbreviations,
single-text `value` = the abbreviation — seeded as catalog 1021 「检查类型」 by V26,
RETIRED by the V27 unification: the vocabulary lives solely in catalog 1024
「设备类型」, the single modality source, and consumers anchor it by ID) and
「审核权限」 (the report-workflow authority tier vocabulary — 报告医生/初审医生/终审医生,
plus the RCP 不参与 row), deterministic ids clear of the seeded bands (V23 house
style: catalog id 1021/1022, detail ids +200000 offset), every statement
ON CONFLICT-guarded. The set stays extensible through the management endpoints
without hand-inserted rows.

#### Scenario: Fresh database carries the starter dictionary

- **WHEN** the migrations run against an empty database
- **THEN** the seeded catalogs of this requirement exist with their details, all
  enabled, in the stable id bands

#### Scenario: Re-run is a no-op

- **WHEN** any seed migration statement executes a second time
- **THEN** no duplicate rows appear (the guarded-statement discipline)

#### Scenario: Exam-type vocabulary renders abbreviations

- **WHEN** a consumer resolves the modality vocabulary through the catalog
  id 1024 lookup
- **THEN** the details are the modality abbreviations (CT, MR, US, ...) as the
  single text values, ordered by sort

#### Scenario: Audit-authority vocabulary carries the three tiers

- **WHEN** a consumer resolves the 审核权限 catalog through the by-name lookup
- **THEN** the details cover the report-workflow tiers (报告医生/初审医生/终审医生 and
  the RCP 不参与 row) as the single text values with numeric codes

<!-- synced from: user-edit-delete-profile-api 2026-11-11; anchor updated by
     modality-dict-id-anchor-sev 2026-11-20 (V27-unification reality) -->

### Requirement: Operation Log Recording
<!-- synced from: audit-log-unify-api 2026-11-10 (absorbs the former Sign Event
     Recording requirement — sign events are log_info rows now, V25 dropped log_sign) -->
The `public.log_info` table (append-only audit log: `date_ym`, title, descr, `type`
INTEGER, uid, account, actionTime, spent, method, url, session, mobile, ip, os, browser,
engine, record, param, result, exception, app — no audit block) SHALL receive rows for
BOTH event families through the copied machinery: `@Log`-annotated write endpoints record
operation events via `LogAspect` + `AsyncFactory.recordAction`, and the login/logout flow
records sign events (login success/failure, logout) into the SAME table. The `type`
column carries Integer codes: operations 1=新增 2=修改 3=删除 4=授权 5=重置密码; sign
events 10=登录成功 11=登录失败 12=登出 (the copied `Constants` pair extended by the
platform). The annotation-declared String type is translated to its code exactly once,
in the operation-log insert path; a sign event passes its code through unchanged. The
sign event's session-token anchor (UUID, never the JWT) SHALL be written to the `session`
column and SHALL NOT appear in any admin query response.

#### Scenario: Annotated endpoint writes an operation log
- **WHEN** an authenticated administrator calls a `@Log(type = "新增")`-annotated write
  endpoint
- **THEN** a `public.log_info` row appears with that user's `uid`/`account`, the
  request's method/url, and `type = 1`

#### Scenario: Login records a sign event
- **WHEN** a login attempt succeeds or fails against the login endpoint
- **THEN** a `public.log_info` row appears with the account, the event code
  (10 success / 11 failure), and action time

#### Scenario: Logout records a sign event
- **WHEN** an authenticated session logs out
- **THEN** a `public.log_info` row appears with `type = 12`

#### Scenario: Credential anchor never reaches admin responses
- **WHEN** any admin query endpoint returns log rows
- **THEN** no row carries the `session` column value (the credential anchor stays
  server-side)

### Requirement: System Log Tables
<!-- synced from: audit-log-unify-api 2026-11-10 (log_sign half dropped by V25) -->
The `public.log_info` table SHALL be declaratively partitioned by `RANGE (date_ym)`
(the int yyyymm key column) with yearly child partitions (`log_info_2026`/`log_info_2027`/
..., bounds `FROM (YYYY00) TO (YYYY99)`) PLUS a default partition `log_info_def` as the
write safety net for years without a pre-created child. The primary key SHALL remain
composite `(id, date_ym)`; `id` remains the global identity sequence so entity-level
reads and the append-write path are unchanged. The tables stay append-only.

`public.log_sign` SHALL BE DROPPED (roll-forward migration: partitioned parent,
yearly children, default partition, any parked-conversion residue, and the id sequence).
No data migration is performed — the early-stage table holds no data worth keeping
(user ruling 2026-11-10).

#### Scenario: Log table exists on fresh database
- **WHEN** a fresh database receives the migrations
- **THEN** `public.log_info` exists in the `public` schema as a partitioned table keyed
  `RANGE (date_ym)` with yearly partitions for 2026 and 2027 plus one default partition
- **AND** `public.log_info.type` is `integer`

#### Scenario: log_sign is gone
- **WHEN** the migration chain completes on any database
- **THEN** no `log_sign` relation remains in the `public` schema (parent, partitions,
  parked residue, and sequence all absent)

#### Scenario: Rows survive the conversion
- **WHEN** the partition conversion migration runs on a database that already has
  log_info rows
- **THEN** every previously visible row remains readable through the parent table

#### Scenario: Write into an unpartitioned year lands in the default partition
- **WHEN** a sign or operation event writes a row whose `date_ym` year has no child
  partition
- **THEN** the row lands in `log_info_def` instead of the write failing

<!-- synced from: audit-log-unify-api 2026-11-10 (supersedes the sign-log-query wording) -->
<!-- synced from: log-query-date-range 2026-11-12 (adds beginDate/endDate date-range filters) -->

### Requirement: Log Query Endpoint
The service SHALL expose the SINGLE paged audit-log query under `/api/v1/system/logs`
(filters: `type` Integer, `uid`, `account`, `dateYm`, and — added by this change —
`beginDate` and `endDate` `yyyy-MM-dd` strings; ordered by `actionTime` descending,
`id` descending tie-break), gated server-side by `system:log:list`. Responses SHALL
select-exclude the `session` column — credential material never reaches admin screens.
The sign-log endpoint `GET /api/v1/system/logs/sign` and the `system:signlog:list`
permission are REMOVED. The operation-log WRITE path (`LogAspect` + `AsyncFactory` +
entities/mappers/service) stays in the shared `framework` library; `lumen-system` hosts
the admin query facade. There is deliberately no mutation endpoint.

The `beginDate`/`endDate` bounds are each optional and AND-combined with the other
filters. Day bounds are double-closed: `beginDate` includes the whole start day
(`action_time >= begin 00:00:00`), `endDate` includes the whole end day (implemented as
`action_time < endDate+1d 00:00:00`). An unparseable date value or a `beginDate` after
`endDate` SHALL reject with `A0400`. The range predicate SHALL constrain `date_ym` to
the spanned month keys so `RANGE (date_ym)` partition pruning is preserved. The pre-
existing `uid`/`dateYm` filters are RETAINED unchanged (additive contract).

#### Scenario: Query operation logs
- **WHEN** an administrator holding `system:log:list` queries the log endpoint with any
  combination of the filters
- **THEN** `log_info` rows (both event families) return newest-first with the filters
  applied

#### Scenario: Account filter matches sign and operation rows
- **WHEN** the `account` filter is applied
- **THEN** rows from BOTH event families whose account matches return (sign-page parity)

#### Scenario: Integer type filter
- **WHEN** the `type` filter carries an Integer code (e.g. 11)
- **THEN** only rows with that code return; a non-integer value is rejected as a bad
  request parameter

#### Scenario: Sign-log endpoint is gone
- **WHEN** any client calls `GET /api/v1/system/logs/sign`
- **THEN** the endpoint no longer exists (404)

#### Scenario: Session column excluded
- **WHEN** audit rows are returned by the endpoint
- **THEN** no row carries a `session` field

#### Scenario: Date-range bounds filter action_time
- **WHEN** an administrator holding `system:log:list` queries with
  `beginDate=2026-10-20&endDate=2026-11-11`
- **THEN** rows whose `action_time` falls in `[2026-10-20 00:00:00, 2026-11-12 00:00:00)`
  return newest-first with paging
- **AND** the query constrains `date_ym` to the spanned month keys (202610, 202611) —
  partitions outside the span are pruned

#### Scenario: Single-bound range
- **WHEN** only `endDate` is sent
- **THEN** rows are bounded by `action_time < endDate+1d 00:00:00` with no start bound
- **WHEN** only `beginDate` is sent
- **THEN** rows are bounded by `action_time >= beginDate 00:00:00` with no end bound

#### Scenario: Invalid range rejected
- **WHEN** a bound is unparseable as `yyyy-MM-dd`, or `beginDate` is after `endDate`
- **THEN** the endpoint rejects with `A0400` and returns no rows

#### Scenario: Existing filters unchanged (additive guarantee)
- **WHEN** the endpoint is queried with `uid` and/or `dateYm` alone, or combined with
  the new range bounds
- **THEN** they filter exactly as before this change (regression guard)

### Requirement: Shared Placement in the Public Schema
<!-- synced from: audit-log-unify-api 2026-11-10 (four → three: V25 dropped log_sign) -->
The three system-data tables (`log_info`, `dict_catal`, `dict_detail`) SHALL live in the
`public` schema of the `lumen` database and
SHALL be created by lumen-system's Flyway migration with explicit `public.` qualification;
every service connection SHALL resolve the unqualified entity names via
`search_path = <service-schema>, public` (the `ice.` prefix of the copied entities is
removed - recorded adaptation (7)).

#### Scenario: Unqualified entity names resolve
- **WHEN** a service connection with `currentSchema=<own-schema>,public` reads
  `log_info` / `dict_catal` through the copied entities
- **THEN** the rows resolve from the `public` schema without schema qualification

<!-- synced from: dict-city-reference 2026-11-04 -->

### Requirement: City Reference Table
The service SHALL provide the administrative-divisions reference table `public.dict_city`
in the 随访 lineage shape - 13 columns including `pinyin`/`lng`/`lat`/`initial`, no audit
block (static reference data) - seeded by lumen-system's V4 migration from the lineage
database snapshot: 3751 rows (level 0 ×1, level 1 ×35, level 2 ×373, level 3 ×3342). The
`Long` primary key is a recorded lineage-fidelity deviation from the Integer convention.

#### Scenario: Seeded divisions match the lineage checksum
- **WHEN** a fresh database receives the migrations
- **THEN** `public.dict_city` holds 3751 rows - level 1 ×35, level 2 ×373, level 3 ×3342
- **AND** every copied column resolves (13-column shape asserted) and the 中国 root
  (level 0, `up_id` 0) is present as the tree root

### Requirement: City Reference Query
The service SHALL expose READ-ONLY query endpoints under `/api/v1/system/dicts/city/**`:
`GET /tree` (assembled from `up_id` = 0) and `GET /list` filtered by `level`/`upId`. NO
mutation endpoints SHALL exist for the table (user decision 2026-11-03: no frontend CRUD
pages - the seed migrations are the data source; updates arrive as later seed migrations).

#### Scenario: Tree query returns the nested divisions
- **WHEN** a client requests the city tree
- **THEN** the 中国 root returns with its province children nested from `up_id`

#### Scenario: List a city's districts
- **WHEN** a client requests the list filtered by the 北京市 city node (level 2)
- **THEN** only its level-3 districts return
- **AND** no write endpoint exists for the table

<!-- synced from: role-type-dict-api 2026-11-09 -->

### Requirement: Role Type Dict Catalog

The platform dict seed SHALL carry a 「角色类型」 catalog (id 1020) whose details
define the `role_info.type` vocabulary: code **10 = 系统角色**, code **11 =
RCP角色** — mirroring the copied `RoleConstants` lineage (`TYPE_GLOBAL`,
`TYPE_RCP`). Seeded deterministically with ON CONFLICT guards (V6 house style) so
re-runs are no-ops; further categories are operator-managed rows in 字典管理
(no code change required — user ruling 2026-11-09).

#### Scenario: Seed provisions the role type catalog

- **WHEN** a fresh deployment replays the migration chain through V23
- **THEN** `dict_catal` contains 「角色类型」 (id 1020, enabled) and
  `dict_detail` contains its two items (code 10 / code 11) with deterministic ids
  1020001 / 1020002

#### Scenario: Seed re-run is a no-op

- **WHEN** the migration chain replays on a database that already carries the
  catalog
- **THEN** no duplicate rows appear and Flyway reports success

#### Scenario: Operator extends the vocabulary

- **WHEN** an administrator adds a detail (code + value) to the 「角色类型」
  catalog in 字典管理
- **THEN** the new category is immediately part of the type vocabulary served by
  the by-name lookup — no deployment or code change involved

### Requirement: Org Device Core Columns

The `system` schema SHALL contain `system.org_device` as the device-asset registry
with `id` integer PK, `code`, `name`, `type` varchar(16) NOT NULL storing the
dict-1024 VALUE (the modality token 'CT'/'DR' - business matching joins on the token,
ruling 2026-11-12), `status` (dict 1025), `tag` (dict 1026),
`brand/model/spec/serial_num/manufacturer/production_date/
purchase_date/acceptance_date/responsible/responsible_phone/start_date/end_date/
remark`, `oid` NOT NULL, `did` NULL, and the EntityBase audit columns. It SHALL be
created additively with zero physical FKs.

#### Scenario: Fresh deployment creates the device asset columns

- **WHEN** Flyway runs the new migration on an empty `system` schema
- **THEN** `org_device` exists with the ruled asset, ownership, and audit columns
- **AND** it carries no physical foreign key

### Requirement: Org Device Access and Acquisition Columns

`system.org_device` SHALL carry the DICOM access block `ae`, `ip`, and `port`, plus
the acquisition block `box_adapter`, `box_ip`, `box_port`, `box_mac`, `box_print`,
`capture_w`, `capture_h`, `prune` (boolean), `prune_u`, `prune_d`, `prune_l`, and
`prune_r`. These columns SHALL live on the device, not on the room.

#### Scenario: Device is the access and acquisition source

- **WHEN** a device row is created with its access and acquisition settings
- **THEN** those settings are stored on `org_device`
- **AND** they can be resolved for consumers from the device reference, not copied to
  `org_room`

### Requirement: Org Room Core Columns

The `system` schema SHALL contain `system.org_room` as the business-place registry
with `id` integer PK, `oid` NOT NULL, `did` NOT NULL, `name`, `code`, `enable`
(dict 1000 codes), and the EntityBase audit columns. It SHALL be created additively
with zero physical FKs. The room carries NO type column (诊室类型 dissolved - rooms
hang off departments; ruling 2026-11-12).

#### Scenario: Fresh deployment creates the room registry

- **WHEN** Flyway runs the new migration on an empty `system` schema
- **THEN** `org_room` exists with the ruled place, status, and audit columns
- **AND** it carries no physical foreign key

### Requirement: Org Room Binding and Call Columns

`system.org_room` SHALL carry `dev_id` NULL as a service-enforced reference to
`org_device.id` and the 叫号 block `call_ip`, `call_port`, `call_mac`. No column of
the OPS inline shape (room-carried `dev_ae`/`dev_ip`/`dev_port`/box/capture) SHALL
appear on `org_room`.

#### Scenario: The room table stays reference-only

- **WHEN** a room row binds a device
- **THEN** only `dev_id` links them; `ae`, `ip`, `port`, and any box/capture column are
  absent from `org_room` (the device row is the single source)

### Requirement: Device and Room Dict Catalogs

The dict model SHALL carry the deterministic catalogs 1024 设备类型, 1025 设备状态,
and 1026 归属类型 in the V26 successor band, and SHALL RETIRE the V26 catalog
1021 检查类型 (guarded delete by name): 1024 设备类型 is the SINGLE modality
vocabulary serving both device and exam references (unification ruling
2026-11-12 - no duplicate vocabulary to keep in sync). The 1023 band slot stays
UNSEEDED (the dissolved 诊室类型 - the id is retired, not reused). Detail ids follow
`ca_id * 1000 + sort`, and every statement SHALL be idempotent so the shared hot
test DB and a fresh deployment converge.

#### Scenario: Fresh and hot databases converge on the same catalogs

- **WHEN** the seed migration runs on a fresh database, or is hand-applied to the
  already-migrated shared test DB
- **THEN** the three catalogs exist with the same deterministic ids and no duplicate
  detail rows (检查类型 retired, 1023 empty)

### Requirement: Device and Room Dict Values

The seeded vocabularies SHALL be: 设备类型 (1024, ALSO the 检查类型 source - one
catalog serves both) values DR / CT / MR / DSA / US / ENDO (admin codes 1-6; the
VALUE is the machine token - org_device.type stores it verbatim and future exam
tables join on the same token, ruling 2026-11-12); 设备状态 1 在用 / 2 停用 / 3 维修 /
4 报废; and 归属类型 10 自购 / 11 租赁 (the OPS numeric codes preserved). The frontend
renders the modality catalog by VALUE and the numeric catalogs via the existing
by-name/by-code dict lookup.

#### Scenario: Catalog values are stable across deployment

- **WHEN** an operator reads each new catalog after migration
- **THEN** the enabled detail codes and labels match the ruled vocabularies exactly

### Requirement: Device and Room Menu Pages

The console menu tree SHALL gain, under 组织架构 (menu 13): the C page 设备档案
(`system:device:list`, path `device`, component `system/device/index`, sort 3) and the
C page 诊室配置 (`system:room:list`, path `room`, component `system/room/index`,
sort 4). Both C-page inserts SHALL be CONTENT-guarded (NOT EXISTS among live rows by
up_id + type + perms) with serial ids and a setval tail - the V15 discipline, since
V14's setval tail means serial F/W nodes may already occupy any low explicit id on a
fresh deployment. Menu ids are data, never contract; the perms strings are.

#### Scenario: Administrator sees the new pages after migration

- **WHEN** the menu migration has run and the seed admin requests its menu tree
- **THEN** 设备档案 and 诊室配置 render as children of 组织架构
- **AND** the inserts re-run as no-ops on a database where later serial menus already
  advanced the id sequence

### Requirement: Device and Room Button Perms

The new pages SHALL gain F button nodes 新建/编辑/删除 under menu 18
(`system:device:create/update/delete`) and 新建/编辑/删除/启停 under menu 19
(`system:room:create/update/status/delete`). The F nodes SHALL be serially inserted
without fixed ids and NOT EXISTS-guarded; the administrator role SHALL be auto-granted
the new nodes via guarded inserts.

#### Scenario: Admin button perms arrive with the menus

- **WHEN** the menu migration has run and the seed admin requests its permission set
- **THEN** all device and room button perm strings are present and bound to role 1
  without any manual grant

<!-- synced from: menu-settings-root 2026-11-13 -->

<!-- synced from: us-registration-redesign-api 2026-11-24 -->

### Requirement: Exam Setting Menu Pages

The `system` schema menu tree SHALL carry the exam-setting console group as the L1
directory 「设置」 — a sibling of the system root (menu 1, titled 「系统」 per the
same ruling), between it (sort 1) and the workstation W nodes (sort 10+) — with the
C pages grouped under two L2 icon-bearing directories 「检查配置」 (icon
`exam`, sort 1) and 「报告配置」 (icon `temp`, sort 2), all seeded in
the V28 CONTENT-guarded serial-insert discipline (ids are data, perms are the
contract; the L2 groups are type M with NULL perms). The L1 directory's rail icon
is `tune` (V31 shipped the AntD placeholder `sliders`; V34 swaps it to the RCP
reference glyph — tasks 1.3/1.6). The V28-seeded L2 「检查设置」 under the system root
is soft-deleted with its bindings carried over to the L1 row (V30), and the pages
re-group under their L2 directories (V32) whose icons take the RCP reference
glyphs (V33, task 1.5 — the rcp-test dict_menu rows for the same console domain):

- 检查配置 — icon `exam`, under the L1 设置 row
  - 检查项目 — path `exam-item`, component `setting/exam-item/index`, perms
    `setting:item:list`
  - 检查部位 — path `exam-body`, component `setting/exam-body/index`, perms
    `setting:body:list`
  - 检查方法 — path `exam-method`, component `setting/exam-method/index`, perms
    `setting:method:list`
  - 预约设置 — path `exam-slot`, component `setting/exam-slot/index`, perms
    `setting:slot:list` (us-registration-redesign-api: the per-modality
    pre-registration capacity policy, 拍板 06-A — additive leaf, no directory rename)
- 报告配置 — icon `temp`, under the L1 设置 row
  - 报告模板 — path `rep-template`, component `setting/rep-template/index`, perms
    `setting:temp:list`

#### Scenario: Fresh deployment seeds the exam-setting console group

- **WHEN** the menu migrations run on a fresh database
- **THEN** the L1 「设置」 directory carries the two L2 groups at their ruled
  icons, the five pages live under their groups at the ruled paths and perms
  strings (预约设置 under 检查配置), and the system root is titled 「系统」

#### Scenario: Migrated database keeps non-admin grants alive

- **WHEN** the V30 promotion and V32 re-grouping run on a database where a
  non-admin role holds the old L2 directory binding or a page binding
- **THEN** every binding's ancestor chain is completed (V30 re-points the old
  directory binding to the L1 row; V32 grants each page holder its new L2 group)
  so the role's page grants survive the TreeUtils orphan rule

#### Scenario: Re-execution is a no-op

- **WHEN** the V28→V34 tail re-runs on an already-migrated database
- **THEN** no duplicate live menu rows appear (the soft-deleted L2 row stays dead,
  one live row per L2 group) and the sequences converge past MAX(id)

#### Scenario: The 预约设置 leaf seeds additively

- **WHEN** the slot-config menu migration runs (fresh or already-migrated database)
- **THEN** the 检查配置 group gains the 预约设置 C page (path `exam-slot`, perms
  `setting:slot:list`) with the admin role auto-granted, the four existing leaves
  stay untouched, and the re-run adds no duplicate live rows (CONTENT-guarded)

### Requirement: Exam Setting Button Perms

Each exam-setting C page SHALL carry F button nodes 新建/编辑/删除 with perms
`setting:<resource>:{create,update,delete}` (`item` / `body` / `method` / `temp` /
`slot`), seeded in the V15 CONTENT-guard discipline keyed by perms, with the admin role
auto-granted.

#### Scenario: Admin role receives the button grants

- **WHEN** the button-node migration section completes
- **THEN** the admin role's menu set includes every exam-setting F node (the `slot`
  family 新建/编辑/删除 arriving with the 预约设置 page)

### Requirement: Report Template Scope Button Perms

The 报告模板 page (type `C`, perms `setting:temp:list`) SHALL gain four F button
nodes under it in the V28 CONTENT-guarded serial-insert discipline (ids are data,
perms are the contract, `NOT EXISTS`-guarded, no fixed ids): 公共模板可见
(`setting:temp:public:list`, sort 4), 新建公共模板
(`setting:temp:public:create`, sort 5), 编辑公共模板
(`setting:temp:public:update`, sort 6), 删除公共模板
(`setting:temp:public:delete`, sort 7). The seeded administrator role (role 1) SHALL
be auto-granted the four nodes via guarded `role_menu` inserts (V28 shape), and the
`menu_info` id sequence SHALL advance past the seeded rows (V14 setval discipline).
Business roles (e.g. 科室主任) bind the nodes at deployment time via role
authorization — no business-role seed is shipped.

<!-- synced from: rep-temp-scope-perms 2026-11-19 -->

#### Scenario: Admin gains the public family without manual grant

- **WHEN** the migration has run and the seed admin (role 1) requests its
  permission set
- **THEN** all four `setting:temp:public:*` perm strings are present and bound to
  role 1, idempotent across repeated migrations

<!-- synced from: patient-domain 2026-11-18 -->

### Requirement: Patient Number Rule Menu Pages

The `system` schema menu tree SHALL carry a new L2 icon-bearing directory 「患者配置」
(type M, NULL perms, sort 3) under the L1 「设置」 row, containing the C page 号码规则
(path `number-rule`, component `patient/number-rule/index`, perms `patient:rule:list`),
seeded in the CONTENT-guarded serial-insert discipline (ids are data, perms are the
contract), with the admin role auto-granted the page binding. The L2 group's icon SHALL
be a glyph from the console icon family (exact glyph pinned in the change design), and
non-admin grants SHALL complete the ancestor chain so page bindings survive the
TreeUtils orphan rule.

#### Scenario: Fresh deployment seeds the patient config group

- **WHEN** the menu migrations run on a fresh database
- **THEN** the L1 「设置」 row carries the L2 「患者配置」 group at its ruled icon and
  sort, and the 号码规则 page lives under it at the ruled path and perms string

#### Scenario: Non-admin grants keep their chain

- **WHEN** a non-admin role holds the new page binding
- **THEN** the role's menu set includes the 「患者配置」 group ancestor so the page
  grant resolves in the menu tree

#### Scenario: Re-execution is a no-op

- **WHEN** the menu seed migration re-runs on an already-migrated database
- **THEN** no duplicate live menu rows appear and the sequence converges past MAX(id)

### Requirement: Patient Number Rule Button Perms

The 号码规则 C page SHALL carry F button nodes 新建/编辑/删除 with perms
`patient:rule:{create,update,delete}`, seeded in the CONTENT-guard discipline keyed by
perms, with the admin role auto-granted.

#### Scenario: Admin role receives the button grants

- **WHEN** the button-node migration section completes
- **THEN** the admin role's menu set includes every patient-number-rule F node

### Requirement: Number Stamp Format Dict

The system data SHALL seed an enabled stamp-format dictionary catalog (id 1029) whose stable id anchors consumer lookups; the display name is operator-editable (seeded 「号码戳格式」, renamed 「编号格式」 by the follow-up rename migration). Each live detail's `value` SHALL be the Java date/time pattern stored verbatim in `number_rule.stamp`, and later patterns SHALL be maintainable through dictionary management.

#### Scenario: Seeded formats are available by catalog id

- **WHEN** the dict-items lookup requests the stamp-format catalog 1029 (编号格式)
- **THEN** it returns the enabled seeded patterns, including `yyMMdd`, `yyyyMMdd`, minute patterns, and second-level timestamp patterns

#### Scenario: Migration replay is guarded

- **WHEN** the V43 seed statements are replayed
- **THEN** existing seeded rows are unchanged and dictionary sequences remain past the deterministic ids

<!-- synced from: number-rule-format-dict-sev 2026-11-20 (V43 seed + V45 rename; consumers anchor by the stable id per the 2026-11-19 id-anchor ruling) -->

<!-- synced from: us-registration-redesign-api 2026-11-24 -->

### Requirement: Search Filter Table

The `system` schema SHALL carry the generic saved-search table `search_filter` (拍板 07-A):
`uid` (the owning user), `page_key` (the workbench page discriminator), `name`, `query`
jsonb (the per-page filter shape, passed through verbatim), the default flag, and the house
audit columns — seeded by the system migration (V50, together with the 预约设置 menu leaf).
ONE default per (uid, page_key) among live rows. The table is workbench-agnostic — every
list page may persist filters against it; column settings deliberately stay localStorage
(frontend-only, the EIS useHeaderColumn pattern).

#### Scenario: The table lands with the house shape

- **WHEN** the system migration runs
- **THEN** `search_filter` exists in the system schema with the uid/page_key/name/query
  jsonb/default flag columns and the EntityBase audit column set

#### Scenario: One default per user and page

- **WHEN** a second row is flagged default for the same (uid, page_key)
- **THEN** the partial unique index refuses the second live default (one default per
  uid + page_key among live rows; setting a new default goes through the endpoint's
  full-replace semantics)

### Requirement: Per-modality report-status vocabulary catalogs

The seed SHALL provide the three per-modality report-status dict catalogs (报告状态) as the
diagnostic surfaces' label authorities (user ruling 2026-12-02, ids assigned): `1032 超声报告状态`
with FIVE details, `1033 内镜报告状态` and `1034 放射报告状态` with EIGHT details each (the
two-level audit chain — RCP `RayReportStatusEnum` shape, 含已拒绝; rows without a producing
kernel machine state today are the DORMANT vocabulary authority for the report-audit workflow).
Detail ids follow the catalId*1000 + seq family (1032001–1032005, 1033001–1033008,
1034001–1034008); detail codes follow the catalId*100 + seq family (103201–103205,
103301–103308, 103401–103408 — the 103101 anchor-family shape); `value` = the 中文 label, `tag`
= the color token, `sort` = the chip order. The stored exam-order status token is UNAFFECTED —
the catalogs are the label authority only (the 1031 stance). The generic items-by-id lookup
serves the catalogs unchanged. A re-run MUST be a no-op that never overwrites operator edits
(`ON CONFLICT (id) DO NOTHING`), and the application-side sequences MUST stay clear of the
seeded ids (the setval tails, the V44 discipline).

#### Scenario: The US catalog seeds five live rows

- **WHEN** the seed migration applies on a fresh ledger
- **THEN** catalog `1032 超声报告状态` holds five enabled details — codes 103201–103205 with
  values 待诊断/诊断中/已诊断/已打印/已取消, tags blue/amber/green/green/gray, sort 1–5 —
  where 103201 待诊断 is the merged chip covering the machine tokens `REGISTERED` and `IN_EXAM`
  (the coordination doc's bridge table is the recorded contract)

#### Scenario: The endo and radiology catalogs seed the audit chain

- **WHEN** the seed migration applies on a fresh ledger
- **THEN** catalogs `1033 内镜报告状态` and `1034 放射报告状态` each hold eight enabled
  details — codes x01–x08 with values 待诊断/诊断中/待初审/待终审/审核中/已审核/已打印/已拒绝,
  tags blue/amber/amber/amber/amber/green/green/red, sort 1–8 (x = 1033 / 1034) — of which
  待初审/待终审/审核中/已审核/已拒绝 have no producing kernel machine state today (dormant by
  ruling) and EIS's never-assigned 待二审 is not carried

#### Scenario: The lookup serves the seeded catalogs by id

- **WHEN** the items-by-id lookup is queried with `caId` 1032 / 1033 / 1034
- **THEN** each response lists that catalog's details in `sort` order carrying `code`, `value`
  and the `tag` color token — the same projection the 1031 lookup returns

#### Scenario: Re-run and operator edits survive

- **WHEN** the seed migration re-applies (or the ledger replays) after an operator has retuned
  labels/tags through 字典管理
- **THEN** the `ON CONFLICT (id) DO NOTHING` inserts skip every existing row — operator edits
  are never overwritten — and the catalog/detail sequence tails remain clear of the seeded ids

<!-- synced from: report-print-template 2026-12-09 -->
### Requirement: User Preference Storage

The system schema SHALL own a generic per-user preference store: `user_pref` (id,
user_id, pref_key, pref_value, unique on (user_id, pref_key), plus the standard audit
columns) with endpoints under `/api/v1/system/user-prefs/{key}` (GET reads the current
authenticated user's value, PUT writes it; the user always derives from the token — no
cross-user access). Keys are a server-side registry: PUT rejects unregistered keys and
values outside the key's allowed set. The first registered key is
`us.report.editorFontSize` with allowed values 13 / 15 / 16 / 18 (the editor font-size
ladder); an absent row means the default 14. The store is generic so later
preferences (window layout, defaults) reuse it without new tables.

#### Scenario: Preference persists per user

- **WHEN** the current user PUTs 16 for key `us.report.editorFontSize` and later GETs
  the same key
- **THEN** the value 16 is returned; another user's GET of the same key still returns
  their own row (or default)

#### Scenario: Unregistered key is rejected

- **WHEN** a PUT targets a key that is not in the server-side registry
- **THEN** the write is rejected with a validation error and nothing is stored

#### Scenario: Out-of-ladder value is rejected

- **WHEN** a PUT sets `us.report.editorFontSize` to 14 (not on the 13/15/16/18 ladder)
- **THEN** the write is rejected; a subsequent GET returns the previously stored value
  (or the default when none)

#### Scenario: Absent preference reads as default

- **WHEN** a GET targets a registered key with no row for the current user
- **THEN** the response carries the null value (client applies the key's documented
  default, 14 for the editor font size)
