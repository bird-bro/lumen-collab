# exam-setting Specification

## Purpose
<!-- synced from: merge-setting-into-system 2026-11-13 (hosting wording per the 2026-11-13 merge ruling) -->
The 检查设置 domain hosted inside the `lumen-system` service (the 2026-11-13 merge
ruling dissolved the standalone `lumen-setting` service): the hospital-wide exam
catalog (部位分组 / 检查部位 / 检查方法 / 检查项目, carrying billing and
performance-score weight fields) and the report-template knowledge base (公共/个人
scopes), stored in the hosting service's `system` schema and served under
`/api/v1/setting/**`.

## Requirements

### Requirement: Setting Schema Ownership

<!-- synced from: merge-setting-into-system 2026-11-13 -->

The exam-setting domain SHALL be HOSTED in the `lumen-system` service (2026-11-13 merge
ruling; the standalone `lumen-setting` service is dissolved): its six tables live in the
hosting service's `system` schema, migrated by the hosting service's ONE Flyway ledger
(V29 joins the chain), with no dedicated `setting` schema, no `lumen_setting_role`, and
no second `spring.flyway.schemas` value. The domain keeps its own URL prefix
(`/api/v1/setting/**`), perms family (`setting:*`), and package root
(`org.birdbro.lumen.setting`) inside the hosting module.

#### Scenario: Service migrates only its own schema

- **WHEN** the `lumen-system` service boots against a fresh database
- **THEN** Flyway applies the single ledger in `system.flyway_schema_history` through
  V29, and the six exam tables are created in the `system` schema
- **AND** no migration touches a separate schema or the unqualified public default

#### Scenario: Role isolation denies cross-schema access

- **WHEN** a deployment is initialized from `docs/deployment/pg-init.sql`
- **THEN** no `setting` schema and no `lumen_setting_role` exist
- **AND** the exam tables follow the `lumen_system_role` grant set like every other
  `system` table

### Requirement: Exam Body Columns

The `system` schema SHALL contain `exam_body` as the body-part registry — the PURE
BODY TREE (body-tree-unify 2026-12-22): `id` integer PK, `modality` NOT NULL,
`up_id` NULL (parent body — the SOLE hierarchy; former group rows are top-level
nodes), `name` NOT NULL, `code`, `device_body_part` varchar(32) NULL (the DICOM
Body Part Examined defined term — CHEST / ABDOMEN / LSPINE …, the device-recognized
term the MWL composer sends verbatim), `sort`, `enable`, and the EntityBase audit
columns. Zero physical FKs. The body's device field set is this single column —
no Latin-name column exists. Body names carry NO uniqueness constraint (the former per-group uniqueness
retired with the group registry — the pure tree tolerates sibling collisions,
matching the pre-change behavior).

#### Scenario: Body belongs to a group and may nest

*Deprecated 2026-12-22 — superseded by the 「Body nests under its parent part」
scenario below (body-tree-unify: the group layer retires — nesting is the only
hierarchy). Body preserved for history.*

- **WHEN** a body row is created under a group with no parent
- **THEN** `group_id` is set and `up_id` is NULL
- **WHEN** a body row references a parent body of the same group
- **THEN** `up_id` carries that parent and the hierarchy resolves within the group

#### Scenario: Body nests under its parent part

- **WHEN** a body row is created with a parent body of the same modality
- **THEN** `up_id` carries that parent and the hierarchy resolves through the
  ancestor chain
- **WHEN** a body row is created with no parent
- **THEN** `up_id` is NULL — a top-level node (the former groups' organizational
  role)

#### Scenario: Body carries the device-facing fields

- **WHEN** an administrator maintains a body with a `deviceBodyPart`
- **THEN** the row stores it verbatim and the admin echo returns it
- **WHEN** it is not provided
- **THEN** the column stays NULL (the Chinese `name` remains the only required
  identity — the device field is optional until an administrator fills it)

#### Scenario: The merge migration converges

- **WHEN** the merge migration runs on a schema carrying `exam_body_group` rows
  and bodies with `group_id`
- **THEN** each group becomes a top-level `exam_body` node, its bodies re-parent
  under that node, `group_id` drops, and the table retires
- **AND** re-running the migration set on a fresh install (seed → merge) lands the
  same shape

### Requirement: Exam Method Columns

The `system` schema SHALL contain `exam_method` with `id` integer PK, `modality` NOT
NULL, `name` NOT NULL, `code`, `device_desc` varchar(128) NULL (the Latin method
text for charset-strict devices), `sort`, `enable`, and the EntityBase audit
columns. Zero physical FKs.

#### Scenario: Fresh deployment creates the method columns

- **WHEN** Flyway runs on an empty `system` schema
- **THEN** `exam_method` exists with the ruled columns (including
  `device_desc` NULL)

#### Scenario: Method carries the device-facing description

- **WHEN** an administrator maintains a method with a `deviceDesc`
- **THEN** the row stores it verbatim and the admin echo returns it
- **WHEN** it is not provided
- **THEN** the column stays NULL (the link table `exam_item_method` carries no
  text — the method dictionary owns the device wording)

### Requirement: Exam Item Columns

The `system` schema SHALL contain `exam_item` with `id` integer PK, `modality` NOT
NULL, `exam` (项目名称) NOT NULL, `code`, `device_desc` varchar(128) NULL (the Latin
procedure description — the Scheduled Procedure Step Description / Procedure Code
Meaning the MWL composer sends; the item's `code` serves as the Procedure Code
Value), `external_code` varchar(32) NULL (对照编码 —
the generic external-system mapping anchor; HIS is the first consumer), `body_id`
NOT NULL (convention reference to `exam_body`), `price` numeric, `rate` numeric
(折扣), `tag` (诊断计费数量), `score_rep` NULL (诊断得分 weight), `score_aud` NULL
(审核得分 weight), `is_common` boolean, `sort`, `enable`, `remark`, and the EntityBase
audit columns. An item code SHALL be unique within its modality among non-deleted
rows. The external mapping code SHALL carry NO uniqueness constraint — a one-to-many
mapping (one HIS charge item ↔ several catalog items, 打包计费) is legal. Zero
physical FKs. The item carries NO denormalized group reference and NO method/body
name copies.

#### Scenario: Item stores the catalog facts and the score weights

- **WHEN** an item is created with price, rate, tag, score_rep, and score_aud
- **THEN** the row stores them verbatim for downstream performance weighting
- **AND** the item's group is derivable only through its body's group

#### Scenario: Item code uniqueness

- **WHEN** a create or update would produce two non-deleted items with the same
  modality and code
- **THEN** the service rejects the write

#### Scenario: Item stores the external mapping code

- **WHEN** an item is created with an `externalCode`
- **THEN** the row stores it verbatim and the detail echo returns it
- **WHEN** an item is created without an `externalCode`
- **THEN** the column stays NULL and no default is applied

#### Scenario: Duplicate external mapping codes are accepted

- **WHEN** two live items in the same modality carry the same `externalCode`
- **THEN** both rows persist — the write is NOT rejected (打包计费 mapping)

#### Scenario: Item carries the device-facing description

- **WHEN** an administrator maintains an item with a `deviceDesc`
- **THEN** the row stores it verbatim and the admin echo returns it (the future
  MWL composer reads it by the item id — the order flow never copies it)
- **WHEN** it is not provided
- **THEN** the column stays NULL (the Chinese `exam` name remains the only
  required identity)

### Requirement: Exam Item Method Binding

The `system` schema SHALL contain `exam_item_method` with `id` integer PK,
`exam_id` NOT NULL, `method_id` NOT NULL, unique on (exam_id, method_id). An item
update SHALL replace the binding set within the same transaction as the item row.

#### Scenario: Item update rewrites method bindings atomically

- **WHEN** an item update changes its method selection from A,B to B,C
- **THEN** the join rows after the update are exactly B,C
- **AND** a failure inside the transaction leaves the item and its bindings at the
  pre-update state

### Requirement: Report Template Columns

The `system` schema SHALL contain `rep_temp` with `id` integer PK, `type` NOT NULL
(1 公共 / 2 个人), `owner_uid` (NOT NULL when type=2, NULL when type=1), `modality`
NOT NULL, `flag` NOT NULL (0 目录 / 1 模板), `up_id` NULL (parent folder/template
node), `body_id` NULL (检查部位 anchor to `exam_body` by id, service-enforced —
public folder rows only), `name` NOT NULL, `finding` (影像学表现), `impression` (影像学意见),
`content jsonb NULL` (结构化分节内容 — the v3 measurement skeleton, GIN-indexed per
the flexible-structures architecture rule), and the EntityBase audit columns.
Directories (flag=0) carry no finding/impression/content; templates (flag=1) do.
A template row is EITHER simple (`content` IS NULL) OR structured (`content` IS
NOT NULL — the v3 section measurement skeleton); in BOTH forms the `finding`/
`impression` pair carries the template's 影像学表现/影像意见 — every template has
exactly ONE 所见 and ONE 意见 regardless of form (user ruling 2026-12-03: content
只存分节，所见/意见统一两列; the former D1 exclusivity — structured rows storing
the pair NULL — is retired). `content` is the measurement configuration ONLY; it
never carries prose. Public folder rows (flag=0, type=1) MAY carry the `body_id`
anchor; template rows and private rows never do (us-template-body-expand
2026-12-21 — the ID anchor replacing EIS's read-time name matching).

<!-- synced from: rep-template-structured-content 2026-11-19 (D1 exclusivity superseded by rep-temp-content-v3 2026-12-03) -->
<!-- synced from: us-template-body-expand-sev 2026-12-21 (body_id anchor column added) -->

#### Scenario: Public and private templates share one tree model

- **WHEN** a template is created with type=1
- **THEN** owner_uid is NULL and the row is visible to every authorized user of the
  modality
- **WHEN** a template is created with type=2
- **THEN** owner_uid records the creating user and the row is private to that user

#### Scenario: The prose pair survives on structured rows

- **WHEN** a template row stores a non-null content value
- **THEN** its `finding` and `impression` columns STILL carry the template's
  影像学表现/影像意见 (exactly one pair per template — the write path never
  nulls them on a structured row)
- **WHEN** a template row has `content` NULL
- **THEN** `finding`/`impression` are the template's prose surfaces

#### Scenario: Content and prose columns are exclusive

*Deprecated 2026-12-03 — superseded by the 「The prose pair survives on structured
rows」 scenario above (rep-temp-content-v3: content 只存分节测量骨架，所见/意见
所有模板统一走 finding/impression 两列 — the former D1 exclusivity retired). Body
preserved for history.*

- **WHEN** a template row stores a non-null content value
- **THEN** its `finding` and `impression` columns are NULL
- **WHEN** a template row has `content` NULL
- **THEN** `finding`/`impression` are the template's prose surfaces

### Requirement: Modality Vocabulary

Every catalog and template `modality` value SHALL be a value of the shared modality
dict catalog, resolved by its deterministic catalog ID **1024** (dict-lookup-by-id
ruling 2026-11-19: the id never moves; the operator may rename the catalog freely -
the name 「设备类型」 is display text, never an anchor). The value = the modality
string (DR/CT/MR/DSA/US/ENDO); the service SHALL NOT define a parallel modality
vocabulary. Write requests referencing an unknown modality value SHALL be rejected.

#### Scenario: Unknown modality rejected

- **WHEN** a create request carries a modality value absent from the modality
  catalog id 1024
- **THEN** the service rejects the write with a validation error

#### Scenario: Catalog rename does not affect validation

- **WHEN** catalog 1024 is renamed (name is display text only)
- **THEN** modality validation still resolves through the id anchor and keeps
  accepting exactly the catalog's enabled values

### Requirement: Referenced-Row Delete Guards

Deletion is logical (soft delete). The service SHALL refuse to delete: a body group
that still has non-deleted bodies; a body that still has non-deleted child bodies or
is referenced by any non-deleted item; a method referenced by any non-deleted item.

#### Scenario: Group with bodies refused

- **WHEN** a delete is requested for a body group that still has non-deleted bodies
- **THEN** the service rejects the delete and reports the blocking reference

#### Scenario: Method in use refused

- **WHEN** a delete is requested for a method bound to any non-deleted item
- **THEN** the service rejects the delete and reports the blocking reference

### Requirement: Exam Item Endpoints

The service SHALL expose `/api/v1/setting/exam-items` with `GET /page` (filters:
modality, groupId, keyword over name/code/externalCode; paged), `GET /{id}`, `POST`
create, `PUT /{id}` full update, `DELETE /{id}` logical delete — each gated by perms
`setting:item:{list,create,update,delete}`. Create and update requests carry
`externalCode` (optional); the detail echo returns it.

#### Scenario: Page filter by group

- **WHEN** `GET /page?modality=CT&groupId=5` is requested
- **THEN** the response lists exactly the non-deleted CT items whose body belongs to
  group 5, with body and method display names resolved server-side

#### Scenario: Keyword matches the external mapping code

- **WHEN** `GET /page?modality=CT&keyword=<an externalCode value>` is requested
- **THEN** the response lists the items whose `external_code` contains the keyword

#### Scenario: Perm-gated write

- **WHEN** a create request arrives without `setting:item:create`
- **THEN** the service refuses it per the platform auth contract

### Requirement: Exam Method Endpoints

The service SHALL expose `/api/v1/setting/exam-methods` with `GET /page` (modality +
keyword filters), `GET /list` (modality required — picker feed), `POST`, `PUT /{id}`,
`DELETE /{id}` — gated by perms `setting:method:{list,create,update,delete}`.

#### Scenario: Method list feeds the item form

- **WHEN** `GET /api/v1/setting/exam-methods/list?modality=US` is requested
- **THEN** the response lists that modality's non-deleted methods in sort order

### Requirement: Report Template Endpoints

The service SHALL expose `/api/v1/setting/rep-temps` with `GET /tree` (modality +
type required — full folder/template tree for the scope), `GET /page` (templates
under one parent node, name filter, paged), `POST`, `PUT /{id}`, `DELETE /{id}` —
gated by perms `setting:temp:{list,create,update,delete}`. The create/update
request bodies and the template row payloads (page response; content is not part of
the tree node shape) SHALL carry the optional `content` object. The create/update
request bodies SHALL additionally accept the optional `bodyId` (validated per the
Template Folder Body Anchor requirement) and the tree/page node payloads SHALL
carry `bodyId` plus the display-resolved `bodyName` echo (NULL on unbound rows;
template rows carry neither). The three mutating endpoints' static pins SHALL
admit EITHER family (`hasAnyAuthority` of the base and the public button perms) —
the scope-precise family is enforced in the service layer per the Scope Enforcement
requirement (the static pins stay as defense in depth; the class gate
`setting:temp:list` is unchanged).

<!-- synced from: rep-temp-scope-perms 2026-11-19 -->
<!-- synced from: us-template-body-expand-sev 2026-12-21 (bodyId on create/update + tree/page bodyName echo) -->

#### Scenario: Tree returns both scopes independently

- **WHEN** `GET /tree?modality=DR&type=1` and `GET /tree?modality=DR&type=2` are
  requested by the same user
- **THEN** the first returns the modality's public tree and the second only the
  user's own private tree

#### Scenario: Template page under a folder

- **WHEN** `GET /page?modality=DR&type=2&upId=7&name=结节` is requested
- **THEN** the response lists the user's own non-deleted template rows whose parent
  is node 7 whose name contains 结节, paged

#### Scenario: Template payloads carry the content object

- **WHEN** a structured template is created or updated with a valid content object
- **THEN** the stored row and subsequent page responses return the same content
- **AND** a prose template's payloads carry `content: null`

#### Scenario: Static pins admit either family

- **WHEN** a user holding ONLY `setting:temp:public:create` (not the base create)
  passes the create endpoint's static pin
- **THEN** the pin admits the request and the service layer decides by the
  request's scope

#### Scenario: Tree and page echo the folder's body anchor

- **WHEN** a public folder row carries a `body_id` anchor
- **THEN** the tree and page responses for that row carry `bodyId` and the
  display-resolved `bodyName` of the bound body part
- **AND** unbound rows carry null for both

### Requirement: Structured Template Content

The `content` object SHALL follow the generic section model —
`{ "version": 3, "sections": [ { "name": string,
"measures": [ { "code": string|null,
"label": string,
"unit": string|null, "normal": null | { "kind": "range", "min": number|null, "max": number|null } | { "kind": "text", "text": string } } ] } ] }`.
The model is DEPARTMENT-AGNOSTIC: a section's `name` is free text (超声填 心脏/肝脏,
内镜填 食道/胃, 放射填 右肺上叶 — no organ/part vocabulary binding), and any
section of any modality MAY carry measures. The section object carries NO prose:
the former `finding` (节内所见) key and the former top-level `impression` (全局结论)
key are REMOVED (rep-temp-content-v3 2026-12-03 — sections configure measurements
only; the prose pair lives in the template's finding/impression columns). Validation
on write: version SHALL be 3 (the server pins it; a v1-shaped write — including a
plain-string `normal` — or a v2-shaped write carrying `sections[].finding` or
`content.impression` SHALL be rejected naming the field); every section SHALL have
a non-blank name; every measure SHALL have a non-blank label — `code` SHALL be
OPTIONAL (rep-template-ux-polish 2026-11-20: the printed B-form never shows the
项目 code and the UI retired its input; legacy rows keep theirs, new measures ride
null, API-direct writers may still supply one); a range `normal` SHALL
carry min/max as independently nullable decimals (single-sided open intervals are
expressed by leaving one end null), SHALL reject min > max, and SHALL reject both
ends null; a text `normal` SHALL be non-blank and at most 64 characters; a directory
node (flag=0) SHALL NOT carry content; `sections` SHALL NOT be empty when content is
present. Update stays full-replace: writing `content: null` over a structured row
converts it to a simple row — the finding/impression pair SURVIVES the conversion
(both forms share the pair), while the sections are dropped and the API surfaces no
content-salvage. The report-filling side's abnormal-value alerting consumes the
measure shape in a FUTURE change and is out of scope here.

#### Scenario: Structured template stores the section model

- **WHEN** a template is created with finding/impression texts and content carrying
  one 心脏 section with measures AO/LAD (code+label+unit+normal as a range union /
  a text union)
- **THEN** the stored row keeps the content verbatim (version 3) AND the
  finding/impression columns keep the row's prose pair

#### Scenario: Invalid content rejected

- **WHEN** a create/update body carries content with a blank section name, a blank
  measure label, an empty sections array, a version other than 3, a v2-shaped
  `sections[].finding` key or top-level `impression` key, a plain-string
  (v1-shaped) measure normal, a range normal with min > max, a range
  normal with both ends null, a blank or over-64-character text normal, or a
  directory node targets content
- **THEN** the service rejects the write with a validation error naming the field

#### Scenario: Blank or absent measure code writes through

- **WHEN** a create/update carries a measure with `code: ""` (or no code key at
  all) and a non-blank label
- **THEN** the write succeeds — the code is optional (legacy rows keep theirs,
  new measures ride null)

#### Scenario: Full-replace null content converts structured to prose

- **WHEN** an update sets `content: null` on a structured template row
- **THEN** the row becomes a simple row keeping its finding/impression pair, and
  its sections are irrecoverable

#### Scenario: Single-sided range normal is accepted

- **WHEN** a measure carries `{"kind":"range","min":null,"max":5}` (or
  `{"kind":"range","min":3,"max":null}`)
- **THEN** the write succeeds and the range is stored verbatim

### Requirement: Normal-Range v2 One-Shot Migration

A one-shot data migration SHALL convert every stored v1 content row to the v2
shape. The migration SHALL only touch rows whose `content.version` is 1 (replay
skips v2 rows — idempotent), SHALL use a deterministic strict pattern set on the
trimmed v1 `normal` text — `19-40` (separator `-` or `~`) becomes a range with both
ends; `<5` or `≤5` becomes a range with only `max`; `>3` or `≥3` becomes a range
with only `min`; `<5` and `≤5` share the same stored semantics (`max=5`, a recorded
flattening); any other non-empty text (qualitative phrases such as 阴性) becomes a
text variant carrying the ORIGINAL text verbatim; a null normal stays null — and
SHALL leave the jsonb column and its GIN index otherwise untouched. Fresh installs
(never-populated column) are a natural no-op.

#### Scenario: Parseable v1 normals convert to ranges

- **WHEN** the migration runs over a v1 row whose measures carry `19-40`, `<5`, and
  `>3`
- **THEN** the row is v2 with `{kind:'range',min:19,max:40}`, `{kind:'range',min:null,max:5}`,
  and `{kind:'range',min:3,max:null}` respectively

#### Scenario: Unparseable v1 normals degrade to text verbatim

- **WHEN** the migration runs over a v1 row whose measure normal is 阴性
- **THEN** the row is v2 with `{kind:'text',text:'阴性'}` — the original text is
  preserved byte-for-byte

#### Scenario: Migration replay is idempotent

- **WHEN** the migration runs again over rows already at version 2
- **THEN** those rows are untouched and the migration completes without error

#### Scenario: v1-shaped writes are rejected after migration

- **WHEN** a create/update body carries v1-shaped content (version 1 or a
  plain-string measure normal)
- **THEN** the write is rejected with a validation error naming the field

<!-- synced from: rep-temp-normal-range-sev 2026-11-19 -->

### Requirement: Exam Item Detail Binding Ids

The item detail echo (`GET /api/v1/setting/exam-items/{id}`) SHALL carry the current
binding ids (`methodIds`) alongside the display names - the edit form needs the exact
bound ids for the transactional rewrite, and name-matching against the method list is
not a contract.

#### Scenario: Detail carries the binding ids

- **WHEN** an item bound to methods 3 and 4 is fetched by id
- **THEN** the detail payload's `methodIds` is exactly [3, 4]
- **AND** the display names still resolve server-side alongside them

### Requirement: Report Template Scope Enforcement

The service SHALL enforce write ownership on private templates: create with type=2
binds owner_uid to the requesting user; update/delete of a type=2 row SHALL be
refused unless the requester is the owner. Scope-keyed families gate the surface:
private (type=2) writes SHALL require the base button perms
(`setting:temp:create/update/delete`); public (type=1) writes SHALL require the
public family (`setting:temp:public:create/update/delete`); public reads
(`GET /tree` and `GET /page` with type=1) SHALL require
`setting:temp:public:list`. The precise family is asserted in the service layer —
create branches on the request's `type`, update/delete branch on the row's stored
type after the ownership load; a missing family SHALL be refused content-free with
the A0301 permission-denied envelope. A user SHALL never see another user's private
rows in any listing.

<!-- synced from: rep-temp-scope-perms 2026-11-19 -->

#### Scenario: Non-owner private write refused

- **WHEN** user B requests update or delete of user A's private template row
- **THEN** the service refuses the write and does not leak the row's content

#### Scenario: Private create binds the owner

- **WHEN** a user creates a template with type=2
- **THEN** the stored row's owner_uid is the requesting user, regardless of the
  request body

#### Scenario: Public write without the public family refused

- **WHEN** a user holding only the base family (no `setting:temp:public:update`)
  updates a public (type=1) template row
- **THEN** the service refuses the write with the A0301 envelope, content-free

#### Scenario: Public write with the public family succeeds

- **WHEN** a user holding `setting:temp:public:create` creates a template with
  type=1
- **THEN** the public row is created (owner_uid NULL) without any base write perm

#### Scenario: Public read without public:list refused

- **WHEN** a user holding only `setting:temp:list` (no `setting:temp:public:list`)
  requests the public tree (`type=1`)
- **THEN** the service refuses the read with the A0301 envelope, content-free

### Requirement: Content v3 One-Shot Migration

A one-shot data migration SHALL convert every stored v2 content row to the v3 shape
(rep-temp-content-v3 2026-12-03, V47 one-shot precedent). The migration SHALL only
touch rows whose `content.version` is 2 (replay skips v3 rows — idempotent; fresh
installs with an empty column are a natural no-op). Per v2 row the migration SHALL:
restore the `impression` column from `content.impression` COALESCEd against the
column's stored value — a NULL or missing `content.impression` leaves the column AT
ITS STORED VALUE, never wiping a filled column (on true v2 rows the stored value is
NULL per the retired D1 exclusivity, so the restore reads as NULL→NULL; hand-aligned
rows that already carry the pair converge unchanged); leave the `finding` column untouched (v2 rows carry it
NULL and the per-section findings die with the v2 shape — there is nothing to
restore); rebuild `content` as the v3 skeleton keeping section order (WITH
ORDINALITY), every measure object verbatim (code/label/unit/normal), and
`version` set to 3 — stripping every section's `finding` key and the top-level
`impression` key. Simple rows (content NULL) and directory rows SHALL NOT be
touched, and the jsonb column and its GIN index are otherwise untouched.

#### Scenario: A v2 row converts to v3 with the impression restored

- **WHEN** the migration runs over a v2 row whose content carries a global
  impression 肝胆胰脾肾声像图未见明显异常, two sections each carrying a finding
  text and measures, and NULL finding/impression columns
- **THEN** the row is v3 with the impression column carrying the global impression,
  the finding column still NULL, and the content carrying the same sections in
  order with the same measures and NO finding/impression keys

#### Scenario: Migration replay is a no-op

- **WHEN** the migration runs a second time over a database whose rows are all v3
  (or empty)
- **THEN** zero rows are touched and the content documents are byte-identical

<!-- synced from: report-print-template 2026-12-09 -->

### Requirement: Print Template Columns

The setting schema SHALL own the print template table: `rep_print_template` (id, name,
title, config jsonb, enable, modality → the ONE dict-1024 modality VALUE token
(single-select, 2026-12-09 ruling; NULL = 通用, unique among live rows), plus the
standard audit columns). No explicit default flag exists — a template with no binding
(modality NULL) IS the 通用 fallback template. The config jsonb carries the
layout knobs: page margins; header block (title text, title alignment left/center/right,
hospital name, QR on/off); per-section visibility (patient strip, images, measure
tables, findings, impression, critical-value mark, signature strip, condensed
continuation header); per-section font sizes and text alignment (patient strip, images,
findings, impression); patient-strip FIELD configuration (fixed field set with
性别+年龄 configured as ONE merged unit; an ordered field flow with insertable ROW
BREAKS - the user designs how many rows and which fields each row holds; per-unit
visibility via switch chips with drag reordering; strip-level font size and alignment
only); measure-table inline group count (1, 2, or 3); image layout (single-image width;
area alignment default centered; max 4/row is fixed by the pipeline); footer note. A
print template is department-agnostic — the same model serves every department; v1
ships the US consumer.

#### Scenario: Template config stores the full knob set

- **WHEN** a print template is created with margins, header text and alignment,
  section switches, font sizes and alignments, inline group count 2, and a
  single-image width
- **THEN** the config jsonb persists all knobs verbatim and reads back identically

#### Scenario: One exam type binds to exactly one template

- **WHEN** a second binding is attempted for a modality token (dict-1024 VALUE, the
  exam type's token) that already has one
- **THEN** the write is rejected (unique modality), preserving the first binding

#### Scenario: Patient-strip fields hide, reorder, and re-row freely

- **WHEN** a template hides 临床诊断, moves 申请医生 up, and inserts a row break after
  申请医生
- **THEN** the config persists the field flow with its break, the rendered strip omits
  临床诊断 and starts a new strip line after 申请医生; a segment with no visible
  fields renders no row

#### Scenario: Every template accepts bindings

- **WHEN** a modality token is bound to any live template (the full-replace
  update's single-select token), including the currently 通用 unbound one
- **THEN** the write succeeds under the usual uniqueness rule — no template is
  excluded from binding

### Requirement: Print Template Endpoints

The setting domain SHALL expose print template management under
`/api/v1/setting/print-templates/**` with the perms family `setting:printTemp:*`
(list / get / save / update / delete / bind / renderer asset), following the existing
report-template endpoint conventions (envelope, perms guard, soft delete). Binding
writes are full-replace per template (the submitted exam-type id set replaces the
template's bindings; uniqueness per type is enforced). The renderer asset endpoint
serves the single-source print renderer (HTML shell + layout script + CSS) consumed by
all print outlets.

#### Scenario: Template CRUD follows the setting endpoint conventions

- **WHEN** a print template is created, updated, listed, or soft-deleted through the
  endpoints
- **THEN** responses use the unified envelope, the perms family guards each operation,
  and delete is a soft delete that also unbinds its exam-item bindings

#### Scenario: Binding replace keeps uniqueness

- **WHEN** a template's bindings are replaced with a set containing an exam type bound
  to another template
- **THEN** the replace is rejected with the conflict type identified

#### Scenario: Renderer asset is served for all outlets

- **WHEN** `GET /api/v1/setting/print-templates/renderer` is called
- **THEN** the response is the self-contained renderer asset (shell + script + CSS),
  identical for every consumer

### Requirement: Print Template Resolution and Unbound Fallback

The print pipeline SHALL resolve the template for a report by its modality token
(dict-1024 VALUE): a live binding for that token picks its template. Reports with a
blank token or an unbound token SHALL fall back to the 通用 template — the live
template carrying NO bindings; when several exist, the lowest id wins. When no binding
matches and no unbound template exists, resolution SHALL return null (the omission IS
the degrade — no fabricated config). The seeded 标准版式 template ships via Flyway with
a deterministic id and no bindings, making it the initial 通用 fallback with the US
title 超声检查报告单.

#### Scenario: Report with an applied template resolves through its type

- **WHEN** a report's modality token (dict-1024 VALUE, the exam type's token) has a
  live print-template binding
- **THEN** the print view and the print action use that template's config

#### Scenario: Free-written report falls back to the default template

- **WHEN** a report resolves with a blank token (written without applying a template)
- **THEN** the 通用 unbound template (类型 通用, lowest id) is used

#### Scenario: Unbound type falls back to the default template

- **WHEN** a report's exam type token has no print-template binding
- **THEN** the 通用 unbound template (类型 通用, lowest id) is used

#### Scenario: Default switch is atomic

- **WHEN** the operator inspects the print-template management surface
- **THEN** no default flag or switch exists (the mechanism is removed) — the unbound
  template IS the fallback, resolved deterministically by lowest id

#### Scenario: No fallback available degrades to null

- **WHEN** no binding matches the token and no unbound template exists
- **THEN** resolution returns null and the print outlet surfaces the absence (no
  template invented)

### Requirement: Print Template Menu and Perms Seed

The Flyway seed SHALL add the 打印模板 menu page under the 设置 → 报告配置 group
(component/perms anchor conventions — never title anchors) with the
`setting:printTemp:*` perms family, and grant it to role 1 with the same carry-over
rule as the sibling report-template page (roles holding `setting:temp:list`).

#### Scenario: Seed anchors by perms, not titles

- **WHEN** the menu seed migration runs on a database whose menu titles were edited by
  users
- **THEN** the new menu rows anchor on the existing perms/component contracts, and
  role 1 plus `setting:temp:list` holders gain the page

<!-- synced from: us-template-personal-sev 2026-12-18 -->

### Requirement: Machine-Facing Personal Template Reads

The setting service SHALL expose X-Internal-Key-guarded personal template tree and content
endpoints for the US service. Both SHALL answer only live `type=2` rows owned by the supplied
owner uid. A structured personal content row SHALL return v3 sections; a prose personal
content row SHALL return an empty section list plus the prose pair. Folders, dead rows,
foreign rows, and public rows SHALL answer null.

#### Scenario: Personal tree is owner-scoped

- **WHEN** the US service requests the personal tree for owner uid 5
- **THEN** the response contains only live US rows owned by uid 5 and never rows owned by
  another user or public rows

#### Scenario: Personal content answers structured and prose rows

- **WHEN** the US service requests content for an owned template
- **THEN** a structured row returns its v3 sections and prose pair; a prose row returns an
  empty section list and its prose pair; folders, dead rows, foreign rows, and public rows
  answer null

### Requirement: Machine-Facing Personal Template Create

The setting service SHALL create one private template leaf for the US service behind the
internal-key guard. It SHALL bind the supplied owner uid, set `type=2` and `flag=1`, validate
modality/content through the existing template rules, and require an optional parent to be
the same owner's live personal folder in the same modality.

#### Scenario: Internal personal create binds the owner

- **WHEN** the US service creates a personal template for owner uid 5
- **THEN** the stored row has `type=2`, `owner_uid=5`, `flag=1`, the supplied US modality,
  and the validated content/prose pair

#### Scenario: Invalid parent or content refuses

- **WHEN** the create carries a foreign/missing parent or empty/invalid v3 sections
- **THEN** the service refuses without writing a row

### Requirement: Template Folder Body Anchor

Public template folders (flag=0, type=1) MAY bind ONE 检查部位: the create/update
requests accept `bodyId` only for folder rows; the value MUST reference an enabled
`exam_body` row of the folder's own modality; template rows (flag=1) and private
rows (type=2) refuse a non-null `bodyId` content-free; a null/absent `bodyId`
unbinds the folder. The anchor is an ID reference — no name matching against body
part names anywhere in the write or read paths.

#### Scenario: A folder binds one enabled body part of its modality

- **WHEN** a public folder is created or updated with the `bodyId` of an enabled
  `exam_body` row of the folder's modality
- **THEN** the row stores the anchor and subsequent tree/page reads echo
  `bodyId` with the body part's display name

#### Scenario: Template and private rows refuse a body anchor

- **WHEN** a create/update targets a template row (flag=1) or a private row
  (type=2) with a non-null `bodyId`
- **THEN** the request fails content-free and no row is mutated

#### Scenario: Clearing the anchor unbinds the folder

- **WHEN** an anchored folder is updated with `bodyId` null
- **THEN** the anchor clears and the expand-keys computation stops matching the
  folder

### Requirement: Template Expand Keys (Internal)

The service SHALL expose the internal machine read
`GET /api/v1/setting/internal/rep-temps/expand-keys?modality=&itemIds=` (item ids,
comma-separated) returning the DISTINCT public folder ids (flag=0, type=1,
modality match, not deleted) that the caller's template tree should expand:
folders whose `body_id` is in the anchor set — the items' non-null
`exam_item.body_id` values ∪ their `exam_body.up_id` ancestor body-part chain —
plus those folders' `up_id` folder-ancestor chain and their immediate child
folders. Dangling or unknown item ids are skipped; no anchor hit answers an empty
list; the read never errors on resolution gaps. The path joins the rep-temps
internal machine-read permit-all family with its static pin test.

#### Scenario: Expand keys resolve hit folders through the body tree

- **WHEN** the queried items resolve to body parts whose own id, or an ancestor
  body part's id, is bound to public folders of the modality
- **THEN** the response lists those folders, their folder-ancestor chain, and
  their immediate child folders

#### Scenario: Dangling items and missing anchors degrade to an empty list

- **WHEN** the item ids reference unknown or deleted items, or no public folder's
  `body_id` falls in the anchor set
- **THEN** the response is an empty list — never an error

#### Scenario: The internal read stays machine-facing

- **WHEN** the expand-keys path is checked by the internal permit-all pin test
- **THEN** the path is admitted machine-facing like the rest of the rep-temps
  internal family

### Requirement: Body Endpoints

The service SHALL expose `/api/v1/setting/exam-bodies` with `GET /list` (modality
required — returns the whole `up_id`-nested body forest; former group rows are
top-level nodes), `GET /{id}`, `POST`, `PUT /{id}`, `DELETE /{id}` — gated by the
`setting:body:{list,create,update,delete}` perms family. A body delete SHALL be
refused content-free when child bodies exist (the tree must not dangle).

#### Scenario: Body list returns the whole forest

- **WHEN** `GET /api/v1/setting/exam-bodies/list?modality=DR` is requested
- **THEN** the response returns the modality's whole up_id-nested forest — every
  former group renders as an ordinary top-level node

#### Scenario: Body CRUD unchanged under the same family

- **WHEN** a body is created, updated or deleted through the endpoints
- **THEN** the behavior and the `setting:body:*` gating are unchanged from the
  former combined requirement

### Requirement: Body Base-Map and Lesion Tag Config

The `system` schema SHALL carry two soft-deleted config tables anchored on the exam
body tree (zero physical FKs): one base-map row per live body (`exam_body_map`, at most
one live row per body, image stored through the existing file-storage seam and
referenced by URL) and the per-body lesion tag list (`exam_body_lesion_tag`: tag name
unique per body among live rows, color token restricted to BLUE/GREEN/AMBER — red is
reserved for clinical warning — and dot coordinates as percentages 0–100 of the base
image plus a sort order). Both tables carry the standard audit columns and the house
soft-delete convention.

#### Scenario: One live base map per body

- **WHEN** a base map is uploaded for a body that already has a live base-map row
- **THEN** the existing row is replaced (new image URL) — never two live rows for one body

#### Scenario: Tag palette is restricted to three colors

- **WHEN** a lesion tag is created or updated with a color outside BLUE/GREEN/AMBER
- **THEN** the write is refused with a validation error

#### Scenario: Tag names are unique per body

- **WHEN** a second live tag with the same name is created under the same body
- **THEN** the write is refused with a validation error (distinct bodies may reuse names)

### Requirement: Body Map and Lesion Tag Endpoints

The service SHALL expose `/api/v1/setting/body-maps` (`GET /list?modality=` returning
the live rows with their body anchors, `PUT /{bodyId}` upserting the base map with the
uploaded image, `DELETE /{bodyId}` soft-deleting the live base-map row — tags stay
configured and the workbench sketch simply stops rendering for that body) and
`/api/v1/setting/lesion-tags` (`GET /list?bodyId=`, `POST`, `PUT
/{id}`, `DELETE /{id}`) — gated by the `setting:bodymap:{list,create,update,delete}`
perms family. Deleting a body SHALL soft-delete its base map and tag rows in the same
transaction (dependents die with the parent — no dangling config). The endpoints serve
all departments: the ENDO workbench consumes them read-only through the unified entry.

#### Scenario: List returns rows joined with body context

- **WHEN** `GET /api/v1/setting/body-maps/list?modality=ENDO` is requested with
  `setting:bodymap:list`
- **THEN** the response carries each live base map and its tags with body id/name —
  enough for the workbench to render the sketch and the tag picker without further calls

#### Scenario: Base-map removal clears only the map row

- **WHEN** `DELETE /api/v1/setting/body-maps/{bodyId}` is called with
  `setting:bodymap:delete`
- **THEN** the live base-map row is soft-deleted (the list no longer carries that body's
  map), the body's lesion tags stay configured, and re-uploading recreates the row

#### Scenario: Perms gate every write

- **WHEN** a create/update/delete is attempted without the matching `setting:bodymap:*`
  permission
- **THEN** the request is refused by the perms gate and nothing is written

#### Scenario: Body delete cascades its config rows

- **WHEN** a body is soft-deleted while it has a live base map and tags
- **THEN** those config rows are soft-deleted in the same transaction (the delete itself
  remains governed by the existing body delete guards)

### Requirement: Body Map Menu and Perms Seed

The `system` ledger SHALL seed the `setting:bodymap:*` permission anchors under the
检查部位 menu (the C row whose component column is `setting/exam-body/index`) — NOT
under a standalone 部位示意图配置 C page — by re-parenting the existing
`setting:bodymap:{create,update,delete}` F rows there AND inserting one new F row
(示意图配置, perms `setting:bodymap:list`) to carry the `list` gate the retiring C row
anchored; the merge migration SHALL ALSO retire the historical 部位示意图配置 C row
(component `setting/body-map/index`) and its role_menu rows, with admin auto-grant
covering the new F row. Perm strings, the `/api/v1/setting/body-maps|lesion-tags`
contract and both config tables' schemas are unchanged — the F buttons remain the
grantable vehicle for the API-side `setting:bodymap:*` gates. Everything follows the
established seed discipline: content-only anchors (type/perms — never ids), explicit
`system.` qualification, grant carry-over, setval tails, and every statement
re-running as a row-count no-op on a fresh or migrated database.

#### Scenario: Seed applies to a fresh database and re-runs as a no-op

- **WHEN** the `system` ledger migrates a fresh database and then re-runs the seed
  migration
- **THEN** the four bodymap F buttons exist exactly once under the 检查部位 menu with
  their perms, no 部位示意图配置 C row exists, role 1 holds the whole chain, and the
  second run inserts nothing

#### Scenario: Perm grant path survives the merge

- **WHEN** an administrator grants the re-homed bodymap buttons to a role through the
  检查部位 menu's button list
- **THEN** the API-side `setting:bodymap:*` gates accept that role's requests exactly
  as before the merge
