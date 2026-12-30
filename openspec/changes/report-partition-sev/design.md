# Design: report-partition-sev

> Shared design + decisions live in `openspec/coordination/report-partition.md`.
> This file covers backend-implementation mechanics only.

## Context

Registration persists the aggregate in `ExamOrderAggregateServiceImpl.createAggregate`
(one `ExamReport` insert, kernel `lumen-core/.../exam/service/impl/`); the report
domain (`lumen-core/.../report/`) reads instances with `selectOne(orderId)` at 6
sites: `ReportLifecycleServiceImpl:651` (enter read + `acquireEnterLock(orderId)` at
:143), `ExamOrderAggregateServiceImpl:101` (snapshot ISSUED guard), `ReportCriticalValueServiceImpl:180`,
`ReportPdfArchiveServiceImpl:122,150`, `ReportImageServiceImpl:249`. Kernel tables are
mirrored per department ledger (kernel canonical V-series + us/endo/radiology
migration dirs). The strategy table lives ONLY in the `system` schema (lumen-system);
department services never query cross-schema — they read the internal endpoint.

## Goals / Non-Goals

- Goals: partition columns + constraint drop across all ledgers; strategy port +
  internal config endpoint; registration partition; per-repId lifecycle semantics;
  manual split/merge in the pre-writing window; aggregated completion.
- Non-Goals: MWL/queue/pricing changes (order-level, untouched); partial item-level
  re-carving; strategy resolution from anywhere but the internal endpoint; frontend
  work (tracked in report-partition-web).

## Decisions

- **D1 Partition representation — `item_ids jsonb NOT NULL` on both report tables.**
  Alternative considered: separate partition/group table with FK-less row refs.
  Rejected: the coverage IS the report's identity of scope; a side table adds a join
  and a second exactly-once enforcement point for no gain. `item_ids` keeps the
  invariant checkable in one place (service layer, zero-FK contract).
- **D2 Lock stays order-scoped** (`acquireEnterLock(orderId)` unchanged). Alternative:
  per-report locks. Rejected: one operator works the order's tabs; per-report locks
  split the IN_DIAGNOSIS transition and re-introduce EIS-style row churn. Abandon
  refusals carry the any-ISSUED guard instead.
- **D3 Completion aggregation lives in the report lifecycle service**, not the state
  machine: the submit path counts unsigned rows of the order and flips COMPLETED only
  at the last row. The machine tokens stay unchanged; only the caller's decision of
  WHEN to fire 完成报告 changes.
- **D4 Strategy upsert = switch semantics** (MERGE_ALL upserts a row; SPLIT_ALL
  deletes the row): the table only ever holds merge rows, so the no-row default is
  structural, not a fallback read.
- **D5 Internal strategy read is per-registration-call, not cached.** Alternative:
  cache in the department service. Rejected: registration is low-frequency; a stale
  cache silently partitions wrong after a console edit. Fail-closed (5xx) per spec.
- **D6 Migrations**: one kernel canonical V (alter `exam_report` /
  `exam_report_document`: add `item_ids jsonb NOT NULL` — existing rows backfilled to
  cover their order's full item set read from `exam_order.exam_items`; drop the
  `order_id` UNIQUE), then the SAME structural change as a new V in each department
  ledger (us/endo/radiology) per the dual-ledger rule. Backfill from
  `exam_order.exam_items` jsonb is deterministic (every existing row covers the
  whole order).
- **D7 Report read API shape**: keep existing orderId-keyed endpoints returning the
  instance BUNDLE (list + per-row repId) where the UI consumes the whole set (enter);
  add repId-pathed variants for draft/submit/print. Existing single-report responses
  change shape — coordinated with report-partition-web via the coordination doc, no
  compatibility shims (dev-phase, user ruling 2026-12-30).

## Risks / Trade-offs

- The 6 `selectOne` sites convert to list semantics one by one; each conversion is
  mechanical but a missed site fails only in multi-row cases — covered by TDD
  multi-item fixtures in every affected suite.
- `item_ids` backfill assumes `exam_order.exam_items` is always populated; orders
  with an empty item set (defensive) backfill to an empty partition row — acceptable
  for test data (no historical-data migration ruling).
- Abandon-after-partial-sign refusal changes UX for a case that cannot occur today
  (single row signed ⇒ order already COMPLETED); surfaced in the api delta so the
  web change plans for it.

## Open Questions

(none — all material decisions user-ratified 2026-12-30, see coordination doc)
