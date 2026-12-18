# exam-setting Delta

## ADDED Requirements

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
