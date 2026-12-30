# Proposal: report-partition-web

## Why

The report partition backend (`report-partition-sev`, contract in
`openspec/coordination/report-partition.md`) changes the surfaces the console and the
report workbench consume: a new per-modality strategy config column, and an order's
K report instances instead of one. This change builds the frontend against the REAL
backend API once the sev change is user-verified (no mock layer — user ruling
2026-11-05).

## What Changes

- 放号设置 page (`pages/setting/exam-slot/`, menu renamed 登记设置 by the sev menus
  migration): per-modality table gains a 报告划分 column — a two-state switch where
  off = 拆分 (no row, default) and on = 合并 (MERGE_ALL row), wired to the new
  `/api/v1/setting/**` strategy endpoints.
- US report workbench: entering an order renders K report tabs (one per instance from
  the enter bundle) — writing, draft autosave, submit, print and abandon address one
  repId; the order-level lock/conflict and aggregated completion messages surface as
  today (COMPLETED arrives only at the last tab's submit).
- Manual split/merge controls inside the pre-writing window on the workbench
  (EIS MergeReport.vue analog: switch + sibling-row selection), calling the kernel
  split/merge endpoints.
- Radiology / endo workbenches mirror the US implementation through the shared
  station components (department isolation: no cross-department code, shared
  component extraction only).

## Capabilities

### New Capabilities

(none)

### Modified Capabilities

- `web-system-console`: 放号设置 page gains the 报告划分 strategy column (switch
  semantics, upsert per modality).
- `web-us-station`: report workbench multi-instance lifecycle (K tabs, repId-scoped
  writes, pre-writing split/merge controls); existing-page edits — no UI prototype
  step (project ruling).

## Impact

- `lumen-web` only: `pages/setting/exam-slot/`, US workbench pages + shared station
  report components; endo/radiology mirrors. No backend edits (cross-domain ban).
- Depends on report-partition-sev API contract (enter bundle, repId paths,
  split/merge endpoints, strategy endpoints) — verify the backend first.
