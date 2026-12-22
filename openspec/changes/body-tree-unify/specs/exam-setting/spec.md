# Spec Delta

## REMOVED Requirements

### Requirement: Exam Body Group Columns

The `system` schema SHALL NOT contain `exam_body_group` once the merge ships: the
group registry retires and its organizational role becomes ordinary top-level
body-tree nodes.

**Reason**: The pure body-tree ruling (body-tree-unify 2026-12-22) merges every
group into a top-level `exam_body` node — a separate group registry has no
remaining consumer (items, templates, MWL all anchor to bodies only), and the
group/part dual concept caused real binding mismatches.

**Migration**: The merge migration turns each `exam_body_group` row into a
top-level `exam_body` node (name/sort/enable carried over), re-parents its bodies
(`group_id` → `up_id`), drops the `group_id` column, and retires the table. Fresh
installs converge (the V29/V53 seed shape feeds the merge). The group's
organizational role lives on as ordinary parent nodes.

#### Scenario: The group registry retires with the merge

- **WHEN** the merge migration runs on a schema carrying `exam_body_group`
- **THEN** the table no longer exists and every former group is a top-level
  `exam_body` node with its bodies nested beneath it

### Requirement: Body Group and Body Endpoints

The service SHALL NOT expose the `/api/v1/setting/exam-body-groups` endpoints
after the merge ships; the body endpoints re-home unchanged (minus the `groupId`
filter) under the ADDED "Body Endpoints" requirement below.

**Reason**: The group endpoints die with the group layer; the body endpoints are
re-homed unchanged (minus the `groupId` filter) under the ADDED "Body Endpoints"
requirement below.

**Migration**: `/api/v1/setting/exam-bodies` keeps every verb and its
`setting:body:*` perms family; the `GET /list` response becomes the whole
up_id-nested forest (former groups are top-level nodes). Consumers of the group
list (the item page filter, the drawer cascades) move to the body tree.

#### Scenario: The group endpoints retire with the merge

- **WHEN** the merge ships
- **THEN** the `exam-body-groups` endpoints answer 404 and their former consumers
  (the item page filter, the drawer cascades) read the body forest instead

## ADDED Requirements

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

## MODIFIED Requirements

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
