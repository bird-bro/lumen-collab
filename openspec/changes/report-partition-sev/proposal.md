# Proposal: report-partition-sev

## Why

Multi-item exam orders hard-merge into one report (`exam_report_document.order_id
UNIQUE`), but hospitals differ — some merge a modality's items into one report, others
split per item (endo: gastroscopy/colonoscopy separate). Coverage and ownership of the
shared design live in `openspec/coordination/report-partition.md` (READ FIRST).

## What Changes

- **BREAKING** Report rows become a per-order partition: `exam_report` +
  `exam_report_document` gain `item_ids jsonb NOT NULL`; the `order_id` UNIQUE
  constraint is dropped (kernel canonical + us/endo/radiology ledger mirrors).
- Registration transaction partitions reports per a per-modality strategy read from
  the setting domain (`MERGE_ALL` | `SPLIT_ALL`; missing row = `SPLIT_ALL` default
  split — only merge needs an explicit row).
- New setting-domain config table + internal read endpoint (X-Internal-Key
  permit-all single-path, registrarName provider precedent) so department services'
  registration transactions can fetch the strategy.
- New kernel split/merge services: whole-partition re-partition, allowed only while
  no report of the order has entered writing (no lock held, no content saved).
- All per-order single-row report reads (`selectOne(orderId)` — 6 kernel sites)
  become list/repId semantics; report APIs keyed `orderId + repId` or list returns.
- Order completion becomes an aggregation: COMPLETED only when every report row of
  the order is ISSUED. Enter lock and IN_DIAGNOSIS transition stay per-order.

## Capabilities

### New Capabilities

(none — partition behavior extends existing capabilities)

### Modified Capabilities

- `exam-workflow-kernel`: Exam-Order Aggregate partitions report rows at registration
  per strategy; order completion aggregates over report rows.
- `exam-report`: Report Instance Lifecycle covers K instances per order (enter lock
  per-order, read/list by repId, manual split/merge pre-writing window).
- `exam-setting`: adds the report partition strategy config (per-modality, two
  states, no-row default) + internal read endpoint.

## Impact

- Kernel schema + each department Flyway ledger (dual-ledger rule); every
  "take THE report by order" call site in lumen-core; api spec deltas for report
  endpoints; MWL / queue / pricing / accession untouched (order-level, per
  coordination doc).
- Frontend follow-up tracked in `report-partition-web` (backend-first dispatch).
