# Spec Delta — endo-pathology

## MODIFIED Requirements

### Requirement: Pathology Record Shape

Each ENDO report SHALL have at most one pathology/infection record — a 1:1 extension of
the report instance living in the `endo` schema (department-specific content, not a
kernel-canonical table), created lazily on first save and never blocking a report
without one. The record carries: 病理号, 活检部位, 病理所见, 病理诊断, 幽门螺杆菌 HP
(validated against the live values of the HP结果 dictionary, catalogue id 1037
(logical code `hp-result`, the V78-seeded catalogue converted to the 1038 grammar), and the four infection screens 乙肝表面抗原/丙肝抗体/艾滋
抗体/梅毒抗体 (each validated against the live values of the 筛查结果 dictionary,
catalogue id 1036 (logical code `screen-result`) — see the「Pathology Result Dictionary
Conversion」requirement) — no physical foreign keys (house zero-FK contract). All fields are
optional; a report with no record answers an empty pathology face (没有数据不要显示).
Existing stored values (NEGATIVE/POSITIVE/NOT_TESTED/NOT_CHECKED) remain valid
unchanged: they are seed rows of the two dictionaries, so no data migration occurs.

#### Scenario: A report without a pathology record reads empty

- **WHEN** the pathology read is called for a report that has never saved a pathology record
- **THEN** the response is an empty record face (all fields null) with no error and no
  row is created

#### Scenario: First save creates the single row

- **WHEN** a pathology save is called for a report with no record yet
- **THEN** exactly one record row is created for that report; every later save updates
  that same row (never a second row)

#### Scenario: Result tokens validate against the live dictionaries

- **WHEN** a pathology save or backfill carries an HP value that is not a live value of
  catalogue 1037, or a screen value that is not a live value of catalogue 1036
- **THEN** the write is refused with a validation error naming the dictionary
- **AND** the seeded values NEGATIVE/POSITIVE/NOT_TESTED (HP) and
  NEGATIVE/POSITIVE/NOT_CHECKED (screens) keep passing

#### Scenario: The pathology dialog options follow the dictionaries

- **WHEN** the web pathology dialog renders the HP and screen option sets
- **THEN** the options come from the two dictionaries (display labels from the `tag`
  column) in dictionary order, not from internal constants — dict-load failure degrades
  to an empty option set, never invented values

## ADDED Requirements

### Requirement: Pathology Result Dictionary Conversion

The `system` ledger SHALL convert the EXISTING V78 result catalogues to the 1038
value+tag grammar: catalogue 1037 (HP) rows 1037001-03 become value
NEGATIVE/POSITIVE/NOT_TESTED with tag 阴性/阳性/未测, catalogue 1036 (screens) rows
1036001-03 become value NEGATIVE/POSITIVE/NOT_CHECKED with tag 阴性/阳性/未查 — ids and
codes unchanged, IS DISTINCT FROM guards so every statement re-runs as an UPDATE-count
no-op, explicit `public.` qualification. No new catalogues are seeded for these
vocabularies (1039/1040 are not created). The stored pathology tokens already equal the
converted values, so no data migration occurs.

#### Scenario: Conversion applies to a migrated database and re-runs as a no-op

- **WHEN** the conversion migration applies and then re-runs
- **THEN** both catalogues' rows carry token values with Chinese `tag` labels, ids and
  codes unchanged, and the second run updates nothing

#### Scenario: Extending a result vocabulary at runtime

- **WHEN** an administrator adds a dict_detail row under catalogue 1037 or 1036 through
  dict management
- **THEN** the new value passes validation on the next pathology write without any deploy
