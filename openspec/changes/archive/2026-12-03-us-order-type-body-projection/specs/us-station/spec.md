# Spec Delta — us-station (us-order-type-body-projection)

## ADDED Requirements

### Requirement: Order Page Catalog Projection

The US order page read SHALL carry each row's 检查类型/检查部位 as resolved display
values (`examType` / `examBody`) joined read-time from the setting exam-item catalog —
the frontend consumes row facts and NEVER joins the catalog itself. The join rides the
registrar-name join's shape (us-order-registrar-column): ONE batched catalog lookup per
page over the page's DISTINCT itemId set (the room-name join precedent — never one call
per row); the provider resolves each item's modality token (dict-1024 values ARE the
raw tokens — rendered as-is by the UI) and its body part's display name.

#### Scenario: The page rows carry the exam type and body part

- **WHEN** the page query returns rows
- **THEN** each row carries `examType` — the row's items' catalog modality tokens
  aggregated per order — and `examBody` — the row's items' catalog body-part display
  names, display-resolved by the setting side (no client-side joins)
- **AND** a multi-item row aggregates the DISTINCT resolved values with 「、」
  (a row whose items resolve to one value carries it once, never duplicated)

#### Scenario: An unresolvable item degrades to a null projection

- **WHEN** a row's itemIds cannot resolve (dangling id, logically-deleted item) or the
  whole page's catalog lookup fails
- **THEN** the affected values are null (the UI renders blank — no fabricated type,
  no filler), never a failed page
- **AND** a row with NO resolvable items at all carries null `examType` and null
  `examBody`

#### Scenario: The catalog lookup is one batched call per page

- **WHEN** a page of rows resolves its catalog values
- **THEN** the consumer performs exactly ONE internal catalog lookup carrying the
  page's DISTINCT itemId set (duplicates across rows collapse), never one call per
  row or per item
