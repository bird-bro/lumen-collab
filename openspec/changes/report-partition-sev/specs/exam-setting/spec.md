# Spec Delta

## ADDED Requirements

### Requirement: Report Partition Strategy Config

The 检查设置 domain SHALL own a per-modality report partition strategy registry: one
table in the hosting service's `system` schema (report-partition coordination doc,
2026-12-30) — `report_partition_strategy`: `id` integer PK, `modality` NOT NULL with
a per-modality UNIQUE constraint, `strategy` NOT NULL constrained to the two-token
set `MERGE_ALL` / `SPLIT_ALL`, plus the EntityBase audit columns. Zero physical FKs
(zero-FK contract). There is NO default seed: a modality with no row resolves to
`SPLIT_ALL` (default split — only merge needs an explicit row, 2026-12-30 ruling),
so the table holds merge rows only, and deleting a row returns that modality to
split. The registry is served under `/api/v1/setting/**` with the `setting:*` perms
family (list + upsert per modality: an upsert with `MERGE_ALL` inserts/updates the
row, an upsert with `SPLIT_ALL` deletes the row — the switch-off path), and a
department-neutral INTERNAL read endpoint returns the full modality→strategy map for
department services' registration transactions (X-Internal-Key +
`security.permit-all` single-path entry, registrarName provider precedent). The
table joins the hosting service's ONE Flyway ledger; department schemas carry no
mirror of this table (it is read over the internal endpoint, never queried
cross-schema).

#### Scenario: Merge is an explicit row; absence means split

- **WHEN** a modality has a `MERGE_ALL` row
- **THEN** the internal map resolves that modality to `MERGE_ALL`
- **WHEN** a modality has no row (or its row was deleted)
- **THEN** the internal map resolves that modality to `SPLIT_ALL`

#### Scenario: Upsert switch semantics

- **WHEN** the console saves `MERGE_ALL` for a modality
- **THEN** the row for that modality is inserted or updated to `MERGE_ALL`
- **WHEN** the console saves `SPLIT_ALL` for a modality that has a row
- **THEN** the row is deleted (the modality returns to the no-row split default)

#### Scenario: Internal read serves the strategy map

- **WHEN** a department service calls the internal endpoint with a valid
  X-Internal-Key
- **THEN** the response carries every configured row as a modality→strategy map
- **AND** the endpoint is NOT reachable without the internal key (public JWT surface
  excludes it)

#### Scenario: Per-modality uniqueness

- **WHEN** a second row is written for a modality that already has one
- **THEN** the write is an upsert of the existing row, never a duplicate
