# exam-setting — Body Base-Map & Lesion Tag Configuration (delta)

## ADDED Requirements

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

The `system` ledger SHALL seed the 部位示意图配置 C page under the settings domain chain
(the current-menu reality: the historical L2 「检查设置」 row was soft-retired by V30's
settings-root restructure, so the anchor resolves the live settings domain root) with
the `setting:bodymap:*` F buttons, following the established seed discipline: content-only
anchors (type/component/perms — never ids, never the shared list perm), explicit `system.`
qualification, grant carry-over, admin auto-grant, setval tails, and every statement
re-running as a row-count no-op on a fresh or migrated database.

#### Scenario: Seed applies to a fresh database and re-runs as a no-op

- **WHEN** the `system` ledger migrates a fresh database and then re-runs the seed migration
- **THEN** the config page and its buttons exist exactly once under 检查设置 with their
  perms, role 1 holds the whole chain, and the second run inserts nothing
