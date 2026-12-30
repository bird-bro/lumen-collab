# Spec Delta — endo-pathology

## MODIFIED Requirements

### Requirement: Pathology Record Shape

Each ENDO report SHALL have at most one pathology/infection record — a 1:1 extension of
the report instance living in the `endo` schema (department-specific content, not a
kernel-canonical table), created lazily on first save and never blocking a report
without one. The record carries: 病理号, 活检部位, 病理所见, 病理诊断, 幽门螺杆菌 HP
(validated against the live values of the seeded HP结果 dictionary, catalogue id 1039,
logical code `hp-result`), and the four infection screens 乙肝表面抗原/丙肝抗体/艾滋
抗体/梅毒抗体 (each validated against the live values of the seeded 筛查结果 dictionary,
catalogue id 1040, logical code `screen-result` — see the「Pathology Result Dictionary
Seed」requirement) — no physical foreign keys (house zero-FK contract). All fields are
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
  catalogue 1039, or a screen value that is not a live value of catalogue 1040
- **THEN** the write is refused with a validation error naming the dictionary
- **AND** the seeded values NEGATIVE/POSITIVE/NOT_TESTED (HP) and
  NEGATIVE/POSITIVE/NOT_CHECKED (screens) keep passing

#### Scenario: The pathology dialog options follow the dictionaries

- **WHEN** the web pathology dialog renders the HP and screen option sets
- **THEN** the options come from the two dictionaries (display labels from the `tag`
  column) in dictionary order, not from internal constants — dict-load failure degrades
  to an empty option set, never invented values

## ADDED Requirements

### Requirement: Pathology Result Dictionary Seed

The `system` ledger SHALL seed two result catalogues following the tag-color-dict-driven
seed discipline: `public.dict_catal` id 1039 (name HP结果, logical code `hp-result`)
with details 1039001-1039003 (NEGATIVE/阴性, POSITIVE/阳性, NOT_TESTED/未测) and id 1040
(name 筛查结果, logical code `screen-result`) with details 1040001-1040003
(NEGATIVE/阴性, POSITIVE/阳性, NOT_CHECKED/未查) — the `tag` column carries the Chinese
display label seeded WITH the row (the V81 lesson: never an empty label), deterministic
ids, explicit `public.` qualification, ON CONFLICT guards, setval tails, every statement
re-running as a row-count no-op.

#### Scenario: Seed applies to a fresh database and re-runs as a no-op

- **WHEN** the `system` ledger migrates a fresh database and then re-runs the seed
  migration
- **THEN** both catalogues and their detail rows exist exactly once with deterministic
  ids and populated `tag` labels, and the second run inserts nothing

#### Scenario: Extending a result vocabulary at runtime

- **WHEN** an administrator adds a dict_detail row under catalogue 1039 or 1040 through
  dict management
- **THEN** the new value passes validation on the next pathology write without any deploy
