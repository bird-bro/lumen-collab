# Coordination: report-partition

> Cross-stack parent. Shared design/decisions + per-stack change registry.
> Per-stack changes are soft-tagged via `openspec new change <name> --goal "report-partition"`.

## Why

Multi-item exam orders currently hard-merge into ONE report per order
(`exam_report_document.order_id UNIQUE`). Hospitals differ: some merge all items of
a modality into one report, others split per item (endo: gastroscopy and colonoscopy
always separate). EIS reference mechanism (researched 2026-12-30): registration always
creates one report PER item; merge is a manual report-stage flag (`main_rep_uid` +
`is_show_alone` shadow rows), only same-order + pre-diagnosis + pre-push. lumen adopts
a cleaner coverage-partition model with a per-modality strategy config, defaulting to
split.

## Shared Design

### Coverage partition model (single source — per-stack artifacts reference, never duplicate)

- `exam_report` (status row) and `exam_report_document` (content row) gain
  `item_ids jsonb NOT NULL` — the report declares which exam items it covers.
- `exam_report_document.order_id UNIQUE` is DROPPED. K report rows per order partition
  the order's `exam_order.exam_items` exactly once (service-layer validation; zero-FK
  contract per [[setting-schema-zero-fk-contract]]).
- No shadow rows (EIS `main_rep_uid`/`is_show_alone` rejected). Every report row is
  real; status authority is per-row; order-level completion = ALL rows ISSUED.

### Strategy config (setting domain, hosted in lumen-system)

- Per-modality two-state strategy: `MERGE_ALL` | `SPLIT_ALL`. NO row = `SPLIT_ALL`
  (default split, 2026-12-30 ruling). Only merge needs an explicit row; the config
  UI switch on = MERGE_ALL row inserted, off = row deleted.
- Stored in the `system` schema, served under `/api/v1/setting/**`, perms family
  `setting:*`. Department services read it via an internal endpoint
  (X-Internal-Key + `security.permit-all` single-path entry — registrarName provider
  precedent). New migration joins each service's ONE Flyway ledger (dual-ledger rule:
  kernel canonical + us/endo/radiology mirrors).
- Existing deployments seed nothing (test data, 2026-12-30 ruling: historical data is
  not a concern). Endo needs no seed under default-split.

### Registration behavior

- Registration transaction (ExamOrderAggregateServiceImpl.createAggregate) partitions
  per strategy: MERGE_ALL → 1 report covering all items; SPLIT_ALL → one report per
  item. Same transactional boundary as today.
- Order amendment / cancel of items while reports exist: out of scope v1 (existing
  amendment rules unchanged; partition is fixed at registration).

### Manual split/merge (report stage, pre-writing window only)

- Allowed only while NONE of the order's report rows have entered writing
  (no lock held, no content saved — kernel enforces; EIS analog: 待诊断-only).
- Merge = union partition: absorbed row's items fold into the kept row, absorbed row
  deleted. Split = re-partition the kept row's items into per-item rows. Both are
  kernel services; whole-partition operations only (no partial drag of one item —
  re-split covers it).
- Accession / MWL / queue / pricing stay order-level and untouched (EIS-verified
  grain; four-number model ruling 2026-11-30).

### Report surface semantics

- Enter lock stays PER ORDER (one operator works the order's K report tabs);
  IN_DIAGNOSIS transition unchanged. All `selectOne(orderId)` report reads become
  list/repId semantics (6 kernel sites inventoried in the sev change).
- Order status aggregation: COMPLETED only when every report row of the order is
  ISSUED (EIS `getFinishedCount` semantics; merged-in shadow rows in EIS do not block
  — here every row is real and must complete).
- Report APIs keyed `orderId + repId` or return lists; api spec delta in sev change.

### Frontend

- 登记设置 page (ex 放号设置, `pages/setting/exam-slot/`): menu title renamed via
  menus-table V migration (by-perms locate + dual-guard idempotent, V61/V62
  precedent); per-modality table gains a 报告划分 column (switch: off=拆分 default
  shown when no row, on=合并 inserts row).
- Report workbench: entering an order exposes K report tabs (not one); worklist
  status column shows the order-aggregated status. Radiology/endo pages mirror US.
- EIS UI reference: MergeReport.vue switch + checkbox dialog on the report writing
  page header (NOT registration page).

## Decisions

- Coverage partition model (item_ids jsonb, drop order_id UNIQUE, no shadow rows) -
  cleaner than EIS main_rep_uid flagging; split supports partial naturally; existing
  single-report rows are a legal partition (zero data migration) - 2026-12-30
- Default = SPLIT_ALL (no row); only merge rows exist - atomic-correct default,
  merge is a recoverable aggregation, misconfig visible in worklist; user ruling -
  2026-12-30
- Config grain = modality, two states, no MANUAL v1 - user ruling - 2026-12-30
- No historical-data migration (dev-phase test data only) - user ruling - 2026-12-30
- Config page = ex 放号设置 renamed 登记设置 + one column (no new page) - user
  ruling - 2026-12-30
- Manual split/merge pre-writing only; enter lock per-order; completion = all rows
  ISSUED - user-ratified design - 2026-12-30

## Change Registry

| Stack    | Change               | Status    | Verify |
|:---------|:---------------------|:----------|:-------|
| backend  | report-partition-sev | proposing | -      |
| frontend | report-partition-web | proposing | -      |

## Gate

Verify each stack independently. When ALL registered changes have an acceptable verify
credential (`PASS`, or user-confirmed `PASS_WITH_ISSUES`), preflight all credentials and
batch-archive them.
