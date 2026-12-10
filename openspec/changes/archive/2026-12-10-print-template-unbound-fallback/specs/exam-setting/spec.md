# Spec Delta — exam-setting

## RENAMED Requirements

- FROM: `### Requirement: Print Template Resolution and Default Fallback`
- TO: `### Requirement: Print Template Resolution and Unbound Fallback`

## MODIFIED Requirements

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
