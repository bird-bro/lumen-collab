# Spec Delta

## MODIFIED Requirements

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

## ADDED Requirements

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
