# Spec Delta — exam-setting

## MODIFIED Requirements

### Requirement: Body Base-Map and Lesion Tag Config

The `system` schema SHALL carry two soft-deleted config tables anchored on the exam
body tree (zero physical FKs): one base-map row per live body (`exam_body_map`, at most
one live row per body, image stored through the existing file-storage seam and
referenced by URL) and the per-body lesion tag list (`exam_body_lesion_tag`: tag name
unique per body among live rows, color token validated against the LIVE values of the
seeded 标记颜色 dictionary (catalogue id 1038, logical code `tagColor` — see the「Tag Color Dictionary
Seed」requirement) — the seeded content carries no red, which stays reserved for
clinical warning — and dot coordinates as percentages 0–100 of the base image plus a
sort order). Both tables carry the standard audit columns and the house soft-delete
convention. Existing BLUE/GREEN/AMBER rows remain valid unchanged: the three legacy
values are seed rows of the dictionary, so no data migration occurs.

#### Scenario: One live base map per body

- **WHEN** a base map is uploaded for a body that already has a live base-map row
- **THEN** the existing row is replaced (new image URL) — never two live rows for one body

#### Scenario: Tag palette is restricted to three colors

*Deprecated 2026-12-30 — superseded by the「Tag palette is the live dictionary
values」scenario below (tag-color-dict-driven: the palette rides the 标记颜色
dictionary). Body preserved for history.*

- **WHEN** a lesion tag is created or updated with a color outside BLUE/GREEN/AMBER
- **THEN** the write is refused with a validation error

#### Scenario: Tag palette is the live dictionary values

- **WHEN** a lesion tag is created or updated with a color that is not a live value of
  the `tagColor` dictionary
- **THEN** the write is refused with a validation error naming the dictionary
- **AND** the three legacy values BLUE/GREEN/AMBER keep passing (they are seed rows)

#### Scenario: Tag names are unique per body

- **WHEN** a second live tag with the same name is created under the same body
- **THEN** the write is refused with a validation error (distinct bodies may reuse names)

## ADDED Requirements

### Requirement: Tag Color Dictionary Seed

The `system` ledger SHALL seed the 标记颜色 dictionary as a `public.dict_catal` row
(catalogue id 1038, name 标记颜色 — the id is the anchor since V12 dropped the code column) with `dict_detail` rows carrying at least the three legacy values (BLUE/蓝, GREEN/绿,
AMBER/琥珀) plus new palette entries (青/紫/金
at minimum), using deterministic detail ids 1038001-1038006 (the catalogue_id*1000+n convention) per the dict-lookup-by-id-anchor ruling and
the V6 seed discipline (explicit `public.` qualification, ON CONFLICT guards, setval
tails, every statement re-running as a row-count no-op). The seed SHALL NOT contain a
red entry. Operators extend the palette through dict management at runtime — no release
required.

#### Scenario: Seed applies to a fresh database and re-runs as a no-op

- **WHEN** the `system` ledger migrates a fresh database and then re-runs the seed
  migration
- **THEN** the id-1038 catalogue and its detail rows exist exactly once with
  deterministic ids, contain no red entry, and the second run inserts nothing

#### Scenario: Extending the palette at runtime

- **WHEN** an administrator adds a dict_detail row under catalogue 1038
  through dict management
- **THEN** the new value passes `requirePalette` on the next tag write without any
  deploy
