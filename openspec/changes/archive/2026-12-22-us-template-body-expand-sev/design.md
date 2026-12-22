# Design

## Context

- EIS parity feature: EIS computes, per opened report, the public template
  directories to expand by matching the report's 部位名 + modality against
  `rep_kbs_public.name` (name convention, read-time). Lumen replaces the name
  matching with an ID anchor (`rep_temp.body_id` → `exam_body`) per the
  dict-lookup-by-id-anchor ruling — silent rename failures and `LIMIT 1`
  ambiguity do not exist here.
- The anchor set is the order's `exam_items[].itemId` → `exam_item.body_id`
  (∪ `exam_body.up_id` ancestors — a folder bound to a parent body part covers
  descendant parts, EIS walk-up parity). `exam_item.body_id` is NOT NULL, so
  every local item carries its anchor.
- The US service holds orders; lumen-system holds `rep_temp`/`exam_item`/
  `exam_body` — the expansion crosses the service boundary through an internal
  machine read, same family as `/api/v1/setting/internal/rep-temps/tree`.

## Goals / Non-Goals

**Goals:** one deterministic backend answer — "which public folder ids should the
tree open for this order"; honest empty degrade; zero changes to existing
endpoint request/response shapes.

**Non-Goals:** personal-scope anchoring; name-based fallback matching; a
folder↔body binding table; HIS item auto-enrollment (recorded baseline for a
future change, project memory `his-exam-item-auto-enroll`); print templates.

## Decisions

- **D1 Single nullable `body_id` column on public folder rows** over a folder↔body
  binding table — one folder serves one 检查部位; a table is replaceable additively
  if multi-body folders ever earn their keep. Folder-only (flag=0) and public-only
  (type=1): template rows and private rows refuse the field.
- **D2 Backend computes the expansion** over client-side computation — the
  alternative plumbs body ids (incl. `exam_body` ancestors) through the order
  payload and the template nodes and re-implements the hit rules per consumer;
  the internal call keeps ONE owner of the semantics. The client only applies
  keys.
- **D3 Sibling endpoint, not a response-shape change** — `expand-keys` returns a
  bare id list; the existing tree/content/personal contracts stay untouched (no
  MODIFIED delta on their scenarios, no breaking change for the page).
- **D4 Hit rule** — anchor set = distinct non-null `exam_item.body_id` of the
  order's items ∪ their `exam_body.up_id` ancestor chain; hit folders = public
  folders (flag=0, type=1, modality match, not deleted) with `body_id` in the
  anchor set; expanded = hit folders ∪ their `up_id` folder-ancestor chain ∪ the
  hit folders' immediate child folders (EIS parity: templates one glance deeper).
  Dangling item ids are skipped; no hits → empty list; the Feign fallback answers
  empty — degrade never errors.
- **D5 Internal read joins the machine-read permit-all family** with the
  `InternalPermitAllConfigTests` pin extended — the panel silently empties
  otherwise (permit-all lifeline rule).
- **D6 Migrations V71+V72** — V71 adds the nullable column; the setting schema's
  ZERO-PHYSICAL-FK contract (references are service-enforced,
  SettingSchemaSeedTests) outranks the V1/V17/V18 FK precedent, so V72 drops the
  constraint; no index — the table is small and the query runs per report open.

## Risks / Trade-offs

- [Admins bind nothing → the tree falls back everywhere] → the fallback (top-level
  one level, user ruling 2026-12-21) is deliberately useful on its own; the
  feature activates as anchors appear, no cliff.
- [`exam_body` hard delete would orphan anchors] → bodies delete logically
  (enable flag); the FK plus the modality+enabled validation keep anchors
  resolvable.
- [Two calls per public tree load (tree + keys)] → both are small reads; the keys
  call is skipped for the personal scope entirely.

## Migration Plan

- V71 is additive (nullable column) — deploy-order safe with the web change; the
  web change ships after the sev contract is user-verified.

## Open Questions

- None.
