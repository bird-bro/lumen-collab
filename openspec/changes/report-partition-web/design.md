# Design: report-partition-web

> Shared design + decisions live in `openspec/coordination/report-partition.md`.
> Builds against the REAL backend (no mock layer — user ruling 2026-11-05); starts
> only after report-partition-sev is user-verified (backend-first dispatch).

## Context

The 登记设置 page is `pages/setting/exam-slot/index.tsx` (dict-1024 modality rows,
existing drawer + CRUD shell). The US workbench writing surface is the shared
station report components (three-block paper, autosave, sign strip, print tile —
`components/station/report/`). All edits are existing-page edits → no UI prototype
step (project ruling); style tweaks ride the regression suites.

## Goals / Non-Goals

- Goals: strategy switch column; K-tab workbench; repId-scoped actions;
  pre-writing split/merge controls.
- Non-Goals: new pages; worklist wide-table changes (order status tokens unchanged
  server-side — no new column, the 17-column mirror discipline stays); endo/radiology
  page forks (they consume the shared components); mock layers.

## Decisions

- **D1 Switch, not Select, for 报告划分** — two mutually exclusive states with
  EIS-familiar mental model (EIS uses the same switch pattern on the writing page);
  the off state renders for rowless modalities (structural default), matching the
  backend switch semantics 1:1.
- **D2 Tabs over a report list page** — EIS's shadow-row list disappears entirely
  under the partition model; the workbench is where the K instances live, so tabs on
  enter keep the single-order work session (order lock) coherent. Tab labels use the
  row's item names — the same items-vocabulary syntax the worklist body-part column
  already renders.
- **D3 Split/merge controls live on the writing surface header** (EIS MergeReport
  placement verified 2026-12-30: report page header, NOT registration), full-dialog
  merge selection with 全选; hide (not disable) outside the window per HERO — a
  permanently-disabled control is noise in the common single-report case.
- **D4 api client additions follow the sev contract delta verbatim** — no response
  reshaping in the client layer; the enter bundle drives the tab set directly.

## Risks / Trade-offs

- Tab bar width with many items: the dict vocabulary column already wraps long item
  names; tabs reuse it — no new width ruling needed until a real overflow appears.
- Mirror discipline: US lands first; endo/radiology mirror pages ride the shared
  components in the same change to avoid overnight drift (mirror-today ruling).

## Open Questions

(none — all material decisions user-ratified 2026-12-30, see coordination doc)
