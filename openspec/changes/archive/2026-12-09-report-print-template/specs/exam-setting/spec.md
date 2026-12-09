# exam-setting Specification (DELTA)

## ADDED Requirements

### Requirement: Print Template Columns

The setting schema SHALL own the print template tables: `rep_print_template` (id, name,
title, config jsonb, is_default, enable, plus the standard audit columns) and
`rep_print_template_type` (template_id, type_id → the report-template directory row,
unique on type_id). The config jsonb carries the layout knobs: page margins; header
block (title text, title alignment left/center/right, hospital name, QR on/off);
per-section visibility (patient strip, images, measure tables, findings, impression,
critical-value mark, signature strip, condensed continuation header); per-section font
sizes and text alignment (patient strip, images, findings, impression); patient-strip
FIELD configuration (fixed field set with 性别+年龄 configured as ONE merged unit; an
ordered field flow with insertable ROW BREAKS
- the user designs how many rows and which fields each row holds; per-unit visibility
via switch chips with drag reordering; strip-level font size and alignment only); measure-table
inline group count (1, 2, or 3); image layout (single-image width; area alignment default
centered; max 4/row is fixed by the pipeline); footer note. A print template is
department-agnostic — the same model serves every department; v1 ships the US consumer.

#### Scenario: Template config stores the full knob set

- **WHEN** a print template is created with margins, header text and alignment, section
  switches, font sizes and alignments, inline group count 2, and a single-image width
- **THEN** the config jsonb persists all knobs verbatim and reads back identically

#### Scenario: One exam type binds to exactly one template

- **WHEN** a second binding is attempted for an exam type that already has one
- **THEN** the write is rejected (unique type_id), preserving the first binding

#### Scenario: Patient-strip fields hide, reorder, and re-row freely

- **WHEN** a template hides 临床诊断, moves 申请医生 up, and inserts a row break after
  申请医生
- **THEN** the config persists the field flow with its break, the rendered strip omits
  临床诊断 and starts a new strip line after 申请医生; a segment with no visible
  fields renders no row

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

### Requirement: Print Template Resolution and Default Fallback

The print pipeline SHALL resolve the template for a report through its recorded
writing-template id (repTempId): the applied writing template's directory determines
the exam type, and the type's bound print template is used. Reports written without an
applied template (no repTempId) and types without a binding SHALL fall back to the
single default template (is_default). Exactly one default template SHALL exist (seeded
US template); enabling another as default clears the previous flag atomically. The
seeded default template ships via Flyway with a deterministic id and the US title
超声检查报告单. A multi-item order still produces ONE report instance with one
repTempId — the resolution never faces per-item ambiguity.

#### Scenario: Report with an applied template resolves through its type

- **WHEN** a report's repTempId points to a writing template whose directory has a
  bound print template
- **THEN** the print view and the print action use that template's config

#### Scenario: Free-written report falls back to the default template

- **WHEN** a report has no recorded repTempId (written without applying a template)
- **THEN** the default template (is_default) is used

#### Scenario: Unbound type falls back to the default template

- **WHEN** a report's exam type has no print-template binding
- **THEN** the default template (is_default) is used

#### Scenario: Default switch is atomic

- **WHEN** a template is set as the new default
- **THEN** the previous default's flag is cleared and the new one set in one
  transaction, and exactly one default exists afterwards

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
