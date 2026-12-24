# exam-report Delta

## ADDED Requirements

### Requirement: Personal Template Tree

The US report surface SHALL expose the caller's personal template tree at
`GET /api/v1/us/report-templates/personal/tree?modality=US`, gated by `us:report:enter`.
A blank modality SHALL refuse. The existing public aggregation endpoints SHALL remain
unchanged.

#### Scenario: The personal tree lists only the caller's rows

- **WHEN** the operator requests the personal tree
- **THEN** the response contains only `type=2` rows whose `owner_uid` is the caller's uid,
  nested by folder, with section counts on structured leaves

#### Scenario: The personal tree degrades to empty

- **WHEN** the setting domain is unavailable
- **THEN** the response is an empty tree rather than a refusal

### Requirement: Personal Template Apply

The US report surface SHALL apply one owned personal template at
`GET /api/v1/us/report-templates/personal/{id}/content`, gated by `us:report:enter`.
A structured template SHALL return its section skeleton with empty values; a prose template
SHALL return an empty section skeleton. Both SHALL carry the prose pair. Missing, foreign,
folder, and dead templates SHALL fail closed.

#### Scenario: Applying a structured personal template rebuilds the skeleton

- **WHEN** the operator applies an owned structured personal template
- **THEN** the response carries empty-value sections plus the template's prose pair

#### Scenario: Applying a prose personal template backfills the prose pair

- **WHEN** the operator applies an owned prose personal template
- **THEN** the response carries an empty section skeleton plus the template's prose pair

#### Scenario: A foreign or missing personal template fails closed

- **WHEN** the operator applies a template that is not an owned live leaf
- **THEN** the response refuses without fabricating a skeleton

### Requirement: Save Current Report As Personal Template

The US report surface SHALL create one owned personal template leaf at
`POST /api/v1/us/report-templates/personal`, gated by `us:report:draft`. The save SHALL
carry the section skeleton and 影像学所见/影像学意见 pair; the owner SHALL come from the
JWT. The setting domain SHALL validate modality, parent, and content.

#### Scenario: Saving the current report creates a personal template

- **WHEN** the report operator saves a template with a name, optional owned folder, prose
  pair, and optional non-empty v3 sections
- **THEN** the response carries the new template id and the stored row is owned by the
  operator

#### Scenario: Save fails closed

- **WHEN** the setting domain is unavailable or refuses the parent/content
- **THEN** the report surface returns the business refusal and never reports success
