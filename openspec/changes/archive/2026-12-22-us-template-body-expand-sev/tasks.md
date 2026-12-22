# Tasks

## 1. Schema and entity anchor (lumen-system)

- [x] 1.1 Flyway `V71__rep_temp_body_anchor.sql`: nullable `body_id integer REFERENCES exam_body (id)` on `system.rep_temp` — verify `RepTempBodyAnchorMigrationTests` asserts the column + FK and re-runs as a no-op
- [x] 1.2 `RepTemp.bodyId` + create/update request fields with validation (folder rows only; enabled `exam_body` of the row's modality; type=2 and flag=1 refuse) — verify `RepTempBodyAnchorApiTests` covers bind / clear / refusals and stays green

## 2. Console read echo (lumen-system)

- [x] 2.1 Tree/page node payloads carry `bodyId` + display-resolved `bodyName` — verify the tree/page API tests assert the echo and null for unbound and template rows

## 3. Internal expand keys (lumen-system + lumen-feign)

- [x] 3.1 Expand-keys computation + `GET /api/v1/setting/internal/rep-temps/expand-keys` (modality + comma itemIds → hit folders by body-or-ancestor + folder ancestors + immediate child folders) — verify `RepTempExpandKeysInternalApiTests` covers hit-by-own-body, hit-by-ancestor-body, child-folder inclusion, dangling-item skip, no-hit empty
- [x] 3.2 Register the path in the internal machine-read permit-all family + extend the `InternalPermitAllConfigTests` pin — verify the pin test passes
- [x] 3.3 `SettingRepTempApi.expandKeys` + degrade-to-empty fallback — verify the Feign consumer test answers empty on fallback

## 4. US expand keys endpoint (lumen-us)

- [x] 4.1 `GET /api/v1/us/report-templates/expand-keys?orderId=&modality=` — resolve the order's `exam_items` item ids → internal keys — verify the `UsReportTemplateApiTests` extension covers resolved keys, unknown order → empty, Feign degrade → empty

## Workflow follow-up

- Archive after both registered changes verify PASS — batch archive with `us-template-body-expand-web` (coordination doc `openspec/coordination/us-template-body-expand.md`).
