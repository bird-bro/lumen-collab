# Spec Delta

## ADDED Requirements

### Requirement: Report Partition API Surface

The report API surface SHALL expose the partition semantics (report-partition-sev
tasks 4/5/6.1; coordination doc 2026-12-30): enter answers the ORDER's instance
BUNDLE `{orderId, instances[]}` (one view per report row, status-row id ascending —
never-entered rows surface as skeleton views); every per-row verb (draft, submit,
compound print, critical value report/confirm/cancel, record doctor, image
paste/unpin/reorder, pdf latest) rides a `{repId}`-pathed route where repId is the
report row (exam_report.id); the order-keyed legacy routes keep their signatures and
refuse a multi-row order with A0400 (多报告检查单必须携带 repId) — never an implicit
first-row guess. The compound print signs the ACTIVE tab's row via the per-row submit
(the order flips COMPLETED only when that row is the last unsigned one, otherwise it
stays 诊断中); abandon refuses with A0400 when ANY row of the order is 已出; the
manual split/merge verbs answer the refreshed bundle. Legacy single-report orders
(K=1) answer through every route unchanged.

#### Scenario: Enter answers the order bundle

- **WHEN** `POST /api/v1/{station}/reports/{orderId}/enter` succeeds for an order
  whose partition has K rows
- **THEN** the envelope carries `{orderId, instances: [K views]}` in status-row id
  ascending order, existing content rows carrying their saved documents and
  never-entered rows the empty skeleton

#### Scenario: The per-row submit completes the order at the last row

- **WHEN** `POST /api/v1/{station}/reports/{orderId}/submit/{repId}` signs a row of a
  K-row order while another row is unsigned
- **THEN** the row lands signed (报告医师 stamped) and the ORDER stays 诊断中
- **WHEN** the last unsigned row signs
- **THEN** the same request flips the order to 已完成

#### Scenario: The order-keyed legacy routes refuse a multi-row order

- **WHEN** a K ≥ 2 order addresses a legacy order-keyed route (draft, submit, print,
  critical value, record doctor, image, pdf latest)
- **THEN** the refusal is A0400 naming the missing repId — no row is guessed

#### Scenario: Abandon refuses once any row is issued

- **WHEN** `POST /api/v1/{station}/reports/{orderId}/abandon` fires for an order with
  at least one 已出 row
- **THEN** the refusal is A0400 (已有已出报告) and every row is unchanged

#### Scenario: Split and merge answer the refreshed bundle

- **WHEN** `POST /api/v1/{station}/reports/{orderId}/split/{repId}` or
  `POST /api/v1/{station}/reports/{orderId}/merge` succeeds inside the pre-writing
  window
- **THEN** the envelope carries the refreshed bundle (one view per surviving row,
  the exactly-once coverage holding)
- **WHEN** either verb fires outside the window (a row locked / written / 已出)
- **THEN** the refusal is A0400 naming the guard (报告锁定中 / 已有书写内容 /
  已有已出报告)
