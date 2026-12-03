# Proposal — us-order-type-body-projection

> Coordination parent: `openspec/coordination/us-worklist-ops-columns.md` (change 1 of 2,
> backend first — the web change `us-worklist-ops-columns-web` builds these columns
> against the REAL projected rows).

## Why

The US wide tables need 检查类型/检查部位 columns before 检查项目 (user ask 2026-12-02,
the RCP diagnose-list column order), but the order read carries only the jsonb item refs
`{itemId, itemName, modality}` — no exam-type aggregation and no body part at all. The
frontend chose the **backend projection** (user ruling: 后端投影 over a client-side
catalog map): the page rows must carry the resolved display values so the UI consumes
row facts and never joins the item catalog itself (no lumen-us catalog table access —
per-service DB).

## What Changes

- `RegistrationOrderView` (lumen-us) grows TWO additive display fields:
  - `examType` — 检查类型: the catalog `exam_item.modality` token aggregated per order
    (dict-1024 values ARE the raw tokens DR/CT/MR/DSA/US/ENDO — rendered as-is by the
    UI, the RCP modality-column mirror; a US-station page reads a constant US).
  - `examBody` — 检查部位: `exam_item → exam_body.name`, display-resolved by the
    setting side (its D2 display-resolution spirit).
- lumen-system (setting domain) exposes ONE machine-facing catalog read:
  `GET /api/v1/setting/internal/exam-items/list?ids={id,id,…}` → slim
  `{id, modality, bodyName}` rows — the `InternalUserController` family precedent
  (X-Internal-Key guarded, NO JWT, outside the permission family; missing/logically
  deleted ids OMITTED). Additive: new controller + service method + summary DTO; no
  existing method touched.
- lumen-feign grows the consumer contract `SettingExamItemApi` (+ `ExamItemInternalSummary`)
  in the `org.birdbro.lumen.feign.system` host package (the setting domain IS hosted in
  lumen-system), reusing the existing `lumen.feign.system.url` target key and the
  context-wide X-Internal-Key interceptor — the `SystemUserApi` mirror.
- lumen-us `RegistrationOrderServiceImpl.page()` joins the catalog AFTER the registrar
  join (`applyRegistrarNames` precedent): ONE batched call per page over the DISTINCT
  itemId set, per-order aggregation of the DISTINCT resolved values with 「、」, an
  unresolvable page degrades to null fields — the page NEVER fails on a resolution
  failure.
- Aggregation semantics (AD-4): multi-item orders aggregate the DISTINCT resolved
  values with 「、」; zero resolvable items → null (the UI renders blank, no filler).

No existing public method or wire field changes; every addition is additive (the house
never-modify rule). BREAKING: none.

## Capabilities

### New Capabilities

(none — both deltas extend existing capabilities)

### Modified Capabilities

- `us-station` — the Registration Surface requirement family gains the order-page
  catalog projection: rows carry `examType`/`examBody` via ONE batched internal
  catalog lookup with the registrar-join degradation semantics.
- `api` — new internal exam-item catalog read requirement: the
  `/api/v1/setting/internal/exam-items/list` contract (X-Internal-Key, slim
  `{id, modality, bodyName}` projection, missing ids omitted, unified envelope).

## Impact

- **lumen-sev/lumen-system**: new `InternalExamItemController` + setting service method +
  `ExamItemInternalSummary` DTO + the internal-surface configurer extension (the
  `InternalUserApiWebConfig` precedent — a NEW setting-domain configurer, no edit of the
  manage one).
- **lumen-sev/lumen-feign**: new `SettingExamItemApi` + `ExamItemInternalSummary`
  (additive files only).
- **lumen-sev/lumen-us**: `RegistrationOrderView` +2 fields; `RegistrationOrderServiceImpl`
  +1 batched join method +1 @Autowired field (the LogController additive-DI precedent).
- **Specs**: `openspec/specs/us-station/spec.md`, `openspec/specs/api/spec.md` (deltas).
- **Consumers**: the web change `us-worklist-ops-columns-web` renders the two columns
  from these fields (frontend columns ride the projection — no catalog read, no dict read).
- **DB**: no schema change (read-time join only).
