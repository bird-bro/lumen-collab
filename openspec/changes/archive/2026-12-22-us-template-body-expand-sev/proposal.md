# Proposal: us-template-body-expand-sev

## Why

The US report workbench's template tree gives doctors no head start: EIS expands,
per opened report, the public template directories matching the exam order's
检查部位 (computed at report-detail time). Lumen adopts the same UX but anchors
folders by ID (a nullable `rep_temp.body_id`) instead of EIS's fragile read-time
name matching.

## What Changes

- lumen-system exam-setting template domain:
  - Flyway V71: nullable `body_id` on `system.rep_temp` referencing `exam_body`
    (public folder rows only).
  - Create/update requests accept the optional `bodyId` with validation
    (folder rows only; enabled body of the row's modality; template/private rows
    refuse); clearing unbinds.
  - Console tree/page payloads carry `bodyId` + display-resolved `bodyName`.
  - New internal machine read
    `GET /api/v1/setting/internal/rep-temps/expand-keys?modality=&itemIds=`
    answering the public folder ids to expand (hit folders by body-or-ancestor
    body, plus folder ancestors and immediate child folders).
- lumen-feign: `SettingRepTempApi.expandKeys` + degrade-to-empty fallback.
- lumen-us: `GET /api/v1/us/report-templates/expand-keys?orderId=&modality=`
  resolving the order's `exam_items` item ids → internal keys.

## Capabilities

### New Capabilities

(none — no new capability boundary; both deltas land in existing capabilities)

### Modified Capabilities

- `exam-setting`: `rep_temp` gains the `body_id` anchor column; folder-only
  create/update validation; tree/page `bodyId`/`bodyName` echo; the internal
  expand-keys read joins the rep-temps internal family.
- `exam-report`: the US writing-surface contract gains the read-only expand-keys
  endpoint for the report page.

## Impact

- Modules: lumen-system (migration/entity/DTOs/service/controllers/tests),
  lumen-feign (client + fallback), lumen-us (report controller/service/tests).
- No existing endpoint's request/response shape changes — sibling endpoints and
  additive payload fields only; affected test classes update in the same batch.
- Frontend counterpart: `us-template-body-expand-web` builds against the REAL
  backend after user verification of this contract.
