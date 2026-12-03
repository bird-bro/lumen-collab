# Spec Delta — exam-setting

## MODIFIED Requirements

### Requirement: Report Template Columns

The `system` schema SHALL contain `rep_temp` with `id` integer PK, `type` NOT NULL
(1 公共 / 2 个人), `owner_uid` (NOT NULL when type=2, NULL when type=1), `modality`
NOT NULL, `flag` NOT NULL (0 目录 / 1 模板), `up_id` NULL (parent folder/template
node), `name` NOT NULL, `finding` (影像学表现), `impression` (影像学意见),
`content jsonb NULL` (结构化分节内容 — the v3 measurement skeleton, GIN-indexed per
the flexible-structures architecture rule), and the EntityBase audit columns.
Directories (flag=0) carry no finding/impression/content; templates (flag=1) do.
A template row is EITHER simple (`content` IS NULL) OR structured (`content` IS
NOT NULL — the v3 section measurement skeleton); in BOTH forms the `finding`/
`impression` pair carries the template's 影像学表现/影像意见 — every template has
exactly ONE 所见 and ONE 意见 regardless of form (user ruling 2026-12-03: content
只存分节，所见/意见统一两列; the former D1 exclusivity — structured rows storing
the pair NULL — is retired). `content` is the measurement configuration ONLY; it
never carries prose.

<!-- synced from: rep-template-structured-content 2026-11-19 (D1 exclusivity superseded by rep-temp-content-v3 2026-12-03) -->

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
- **THEN** `finding`/`impression` are the template's prose surfaces (unchanged)

#### Scenario: Content and prose columns are exclusive

*Deprecated 2026-12-03 — superseded by 「The prose pair survives on structured rows」
above (rep-temp-content-v3: content 只存分节测量骨架，所见/意见所有模板统一走
finding/impression 两列 — the former D1 exclusivity retired). Body preserved for
history.*

- **WHEN** a template row stores a non-null content value
- **THEN** its `finding` and `impression` columns are NULL
- **WHEN** a template row has `content` NULL
- **THEN** `finding`/`impression` are the template's prose surfaces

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

## ADDED Requirements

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
