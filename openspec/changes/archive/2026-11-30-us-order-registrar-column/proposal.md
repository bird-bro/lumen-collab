# Proposal: us-order-registrar-column

## Why

The registration wide-list rework (us-registration-wide-list 2026-11-30 ruling, the user's
visual review) aligns the column layout with the EIS ultrasound list, which carries the
登记医生 column. lumen's page rows already carry `createBy` (the registrar's uid) but never
the NAME — the 检查医生 column needs the display name joined at read time. The EIS mapping:
检查医生 ← EIS 登记医生 (`checkinDoc`); 检查时间 already exists (the anchor column); 报告医生/
报告时间 (EIS 诊断医生/诊断时间) have NO v1 data source (the report workflow proposal is
pending) and ride as frontend placeholder columns rendering "—" — NOT this change.

## What Changes

- **`RegistrationOrderView` + `registrarName`**: the page read batch-resolves the rows'
  `create_by` uids to display names through the system service's internal user directory —
  ONE lookup per page (the `applyRoomNames` precedent: one directory read resolves the whole
  page; never one call per row). An unresolvable uid yields a null name (the frontend renders
  the em dash), never a failed page.
- **`SystemUserApi.listInternalByIds`** (lumen-feign, add-only): ids → {id, name} summaries,
  with the fallback returning an empty list (the room-API fallback pattern).
- **The system service internal endpoint**: `GET /internal/users?ids=` behind the internal
  surface (the `InternalRoomController` precedent), served by the user directory query.

## Capabilities

### New Capabilities

(none)

### Modified Capabilities

- `us-station`: 「Registration Surface」 — the page-view-rows clause extended with
  `registrarName` (the batched uid→name join) + the new scenario; the 8 carried scenarios
  untouched (mechanical superset).

## Impact

- **Code**: `lumen-feign` (+`SystemUserApi` + DTO + fallback, add-only), `lumen-system`
  (the internal user endpoint — read-only), `lumen-us` (VO field + the batched join in the
  page read). No schema change (`create_by` exists on every row via EntityBase).
- **API**: the page response rows gain `registrarName` (additive JSON field).
- **Tests**: the page-read test family asserts the join (one batched call per page; null on
  an unresolvable uid) via the same stub seam as the room-name join.
