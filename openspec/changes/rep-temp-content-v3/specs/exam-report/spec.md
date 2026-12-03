# Spec Delta — exam-report

## MODIFIED Requirements

### Requirement: Template Aggregation for the Writing Surface

The report page's template tree and apply action SHALL be served by the US report surface
aggregating the lumen-system exam-setting template domain over Feign
(`GET /api/v1/us/report-templates?modality=US`): the US service reads the template
content model (sections/measures/normals — the v3 measurement skeleton) PLUS the
template's finding/impression prose pair, and applies a template by returning its
content skeleton TOGETHER WITH the prose pair for the client to rebuild the section
area AND backfill the 影像学所见/影像学意见 textareas (ruling #9 — the server
exposes template content, the writing surface owns the confirm-before-overwrite
dialog; backfill added by rep-temp-content-v3 2026-12-03 — the template's fixed
pair rides the apply so the doctor never retypes it). The enter-path skeleton is
the empty content document — section areas and prose are rebuilt ONLY through the
client-driven apply and never depend on the Feign read. Template reads are
lock-free.

#### Scenario: Template list aggregates from the setting domain

- **WHEN** the template tree is queried with modality US
- **THEN** the response carries the US-visible templates (tree folders + leaves) with
  their content summaries (section count), sourced from the lumen-system template domain

#### Scenario: Applying a template yields the section skeleton

- **WHEN** a template is applied for an order's report
- **THEN** the response carries the template content skeleton (sections with measures
  code/label/unit/normal, empty values) AND the template's finding/impression texts,
  which the client merges into the report content after user confirmation — the
  section area rebuilt with values cleared and findingsText/impression backfilled
  from the pair
