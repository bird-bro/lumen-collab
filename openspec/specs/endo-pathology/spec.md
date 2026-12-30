# endo-pathology Specification

## Purpose
TBD - created by archiving change endo-special-content-sev. Update Purpose after archive.

## Requirements

### Requirement: Pathology Record Shape

Each ENDO report SHALL have at most one pathology/infection record — a 1:1 extension of
the report instance living in the `endo` schema (department-specific content, not a
kernel-canonical table), created lazily on first save and never blocking a report
without one. The record carries: 病理号, 活检部位, 病理所见, 病理诊断, 幽门螺杆菌 HP
(阴性/阳性/未做), and the four infection screens 乙肝表面抗原/丙肝抗体/艾滋抗体/梅毒抗体
(each 阴性/阳性/未查) as closed token values — no physical foreign keys (house
zero-FK contract). All fields are optional; a report with no record answers an empty
pathology face (没有数据不要显示).

#### Scenario: A report without a pathology record reads empty

- **WHEN** the pathology read is called for a report that has never saved a pathology record
- **THEN** the response is an empty record face (all fields null) with no error and no
  row is created

#### Scenario: First save creates the single row

- **WHEN** a pathology save is called for a report with no record yet
- **THEN** exactly one record row is created for that report; every later save updates
  that same row (never a second row)

### Requirement: Pathology Edit Envelope

During 诊断中 (IN_DIAGNOSIS), the full record (infection screens, HP, 活检部位, and the
result section) SHALL be editable through the 病理信息 drawer under the
`endo:report:pathology` permission, guarded by the same envelope as the draft save:
the report must be IN_DIAGNOSIS and the caller must be the lock owner; a refused save
mutates nothing. Saves during 诊断中 ride the existing report-edit operation-log
envelope (SAVE_DRAFT tracking) — no separate verb.

#### Scenario: Lock-owner save during diagnosis succeeds

- **WHEN** the lock owner saves the pathology record (e.g. 感染四项 + 活检部位) while
  the report is IN_DIAGNOSIS with `endo:report:pathology`
- **THEN** the record persists and the report status and lock are unchanged

#### Scenario: Non-owner or non-diagnosis save is refused

- **WHEN** the pathology save is called by a non-lock-owner, or while the report is not
  IN_DIAGNOSIS (REGISTERED/IN_EXAM/COMPLETED/PRINTED for this envelope)
- **THEN** the save is refused with the same error contract as a refused draft save and
  the record is unchanged

### Requirement: Post-Sign Pathology Backfill

For a signed report (status COMPLETED or PRINTED), the result section only — 病理号,
病理所见, 病理诊断 — SHALL be editable through the independent 病理回填 entry under the
`endo:report:backfill` permission (the drawer's other sections render read-only). The
backfill SHALL NOT recall the report to 诊断中, SHALL NOT change the report status or
any signed field, and SHALL stamp one PATHOLOGY_BACKFILL operation-log row with a
summary and the structured field-level changes (before/after) of the result section.
The record SHALL keep the backfill attribution (operator + time) of the latest
backfill; the report page renders it in the signing area. A refused backfill (wrong
state, missing permission) writes no operation-log row.

#### Scenario: Backfill updates only the result section after sign-off

- **WHEN** `endo:report:backfill` saves 病理号/病理所见/病理诊断 for a COMPLETED report
- **THEN** those fields persist, the report status stays COMPLETED, the record gains
  the backfill attribution, and one PATHOLOGY_BACKFILL log row with structured changes
  lands on the order's operation log

#### Scenario: Backfill cannot touch diagnosis-window fields

- **WHEN** a backfill request attempts to change 感染四项, HP, or 活检部位 on a signed
  report
- **THEN** those fields are ignored or refused (implementation choice pinned in design),
  the signed values survive, and the log row reflects only the result-section delta

#### Scenario: Refused backfill leaves no trace

- **WHEN** the backfill is refused (report not signed, missing `endo:report:backfill`)
- **THEN** no PATHOLOGY_BACKFILL row is written and the record is unchanged

### Requirement: Backfill Re-Archives the PDF

Every successful post-sign backfill SHALL append a new version row to the report's
PDF archive chain (version N+1, trigger source PATHOLOGY_BACKFILL) via the existing
versioned archive pipeline — the archived PDF follows the page content (user ruling
2026-12-29: 回填后自动出新版本). A degrade in the archive pipeline never fails the
backfill transaction (the same degrade contract as the sign-time archive); the
backfill and its version-row insert commit, and the row settles ARCHIVED/FAILED
after commit.

#### Scenario: Backfill appends version N+1 after commit

- **WHEN** a backfill succeeds on a signed report whose newest version row is N
- **THEN** a version N+1 row with trigger PATHOLOGY_BACKFILL is inserted and the
  after-commit pipeline settles it; version N and earlier rows remain unchanged

#### Scenario: Archive degrade does not roll the backfill back

- **WHEN** the post-backfill render degrades (sidecar unreachable, storage error)
- **THEN** the backfill transaction stays committed, the pathology changes persist, and
  the new version row settles FAILED (readable as no current PDF per the archive chain
  contract)
