# Execution Contract

> Auto-generated compact bridge from planning artifacts.
> Do not duplicate full proposal/spec/design/tasks content here; cite source paths and line refs.
> Review AI-marked sections before applying. guard.sh checks contract existence + freshness.

## Source Map

- Proposal: `proposal.md`
- Specs: `specs/*/spec.md`
- Design: `design.md`
- Tasks: `tasks.md`

## Intent Lock

- **Change name**: us-template-body-expand-sev
- **Problem to solve**:
The US report workbench's template tree gives doctors no head start: EIS expands,
per opened report, the public template directories matching the exam order's
检查部位 (computed at report-detail time). Lumen adopts the same UX but anchors
folders by ID (a nullable `rep_temp.body_id`) instead of EIS's fragile read-time
name matching.

Anchor public US template folders to one 检查部位 (`rep_temp.body_id`) and answer,
per opened order, which public folders the report workbench's tree should expand
(internal expand-keys read + US expand-keys endpoint; ID-anchored, backend-computed).
- **In scope**: V71 `body_id` column; folder-only create/update validation; console
  tree/page `bodyId`/`bodyName` echo; internal expand-keys endpoint + permit-all
  pin; `SettingRepTempApi.expandKeys` + fallback; US expand-keys endpoint.
- **Out of scope**: report page tree behavior + console directory drawer UI
  (`us-template-body-expand-web`); personal-scope anchoring; HIS item
  auto-enrollment (future baseline); print templates.

## Approved Behavior

<!-- AI: review and confirm these verification scenarios -->
- `specs/exam-report/spec.md`
5:### Requirement: Template Expand Keys for the Writing Surface
16:#### Scenario: Expand keys resolve from the order's exam items
23:#### Scenario: Degraded resolution answers an empty list
- `specs/exam-setting/spec.md`
5:### Requirement: Report Template Columns
28:#### Scenario: Public and private templates share one tree model
36:#### Scenario: The prose pair survives on structured rows
45:#### Scenario: Content and prose columns are exclusive
57:### Requirement: Report Template Endpoints
77:#### Scenario: Tree returns both scopes independently
84:#### Scenario: Template page under a folder
90:#### Scenario: Template payloads carry the content object
96:#### Scenario: Static pins admit either family
103:#### Scenario: Tree and page echo the folder's body anchor
112:### Requirement: Template Folder Body Anchor
121:#### Scenario: A folder binds one enabled body part of its modality
128:#### Scenario: Template and private rows refuse a body anchor
134:#### Scenario: Clearing the anchor unbinds the folder
140:### Requirement: Template Expand Keys (Internal)
153:#### Scenario: Expand keys resolve hit folders through the body tree
160:#### Scenario: Dangling items and missing anchors degrade to an empty list
166:#### Scenario: The internal read stays machine-facing


## Design Constraints

- **Architecture/Decisions** (design.md D1–D6):
- D1 single nullable `body_id` on public folder rows (flag=0, type=1), not a
  binding table; template/private rows refuse.
- D2 backend computes the expansion (ONE owner of the hit semantics).
- D3 sibling endpoint; existing tree/content/personal contracts untouched.
- D4 hit = folder.body_id ∈ (item body ids ∪ exam_body.up_id ancestors); expanded
  = hits ∪ folder-ancestor chain ∪ immediate child folders; dangling items
  skipped; no-hit → empty; Feign fallback → empty (never errors).
- D5 expand-keys joins the internal machine-read permit-all family + pin test.
- D6 V71+V72: nullable `body_id` column; the physical FK is dropped by V72 (the
  setting schema's ZERO-PHYSICAL-FK contract, references service-enforced); no index.
- **Technical constraints**: no existing public method signatures modified
  (additive fields/overloads only); affected test classes updated in the same
  batch; English artifacts/comments; never re-anchor by name.

## Task Batches

<!-- AI: review task batching; adjust goals/inputs/outputs per batch -->
5:- [ ] 1.1 Flyway `V71__rep_temp_body_anchor.sql`: nullable `body_id integer REFERENCES exam_body (id)` on `system.rep_temp` — verify `RepTempBodyAnchorMigrationTests` asserts the column + FK and re-runs as a no-op
6:- [ ] 1.2 `RepTemp.bodyId` + create/update request fields with validation (folder rows only; enabled `exam_body` of the row's modality; type=2 and flag=1 refuse) — verify `RepTempBodyAnchorApiTests` covers bind / clear / refusals and stays green
10:- [ ] 2.1 Tree/page node payloads carry `bodyId` + display-resolved `bodyName` — verify the tree/page API tests assert the echo and null for unbound and template rows
14:- [ ] 3.1 Expand-keys computation + `GET /api/v1/setting/internal/rep-temps/expand-keys` (modality + comma itemIds → hit folders by body-or-ancestor + folder ancestors + immediate child folders) — verify `RepTempExpandKeysInternalApiTests` covers hit-by-own-body, hit-by-ancestor-body, child-folder inclusion, dangling-item skip, no-hit empty
15:- [ ] 3.2 Register the path in the internal machine-read permit-all family + extend the `InternalPermitAllConfigTests` pin — verify the pin test passes
16:- [ ] 3.3 `SettingRepTempApi.expandKeys` + degrade-to-empty fallback — verify the Feign consumer test answers empty on fallback
20:- [ ] 4.1 `GET /api/v1/us/report-templates/expand-keys?orderId=&modality=` — resolve the order's `exam_items` item ids → internal keys — verify the `UsReportTemplateApiTests` extension covers resolved keys, unknown order → empty, Feign degrade → empty

## Test Obligations

<!-- AI: identify behaviors requiring failing-test-first from scenarios above -->
- **Behaviors requiring failing-test-first**: folder body anchor validation
  (bind/clear/refusals — `RepTempBodyAnchorApiTests`); expand-keys resolution
  (hit-by-own-body, hit-by-ancestor-body, child-folder inclusion —
  `RepTempExpandKeysInternalApiTests`); US expand-keys (resolved keys, unknown
  order → empty, Feign degrade → empty — `UsReportTemplateApiTests`); permit-all
  pin (`InternalPermitAllConfigTests`).
- **Required edge cases**: dangling/deleted itemIds; unbound folders; no-hit
  order; body from another modality refused; disabled body refused.
- **Regression-sensitive areas**: existing tree/page/content contracts unchanged
  (shape + scenarios); rep_temp prose pair + content v3 behavior untouched;
  internal permit-all families (no accidental widening).

## Execution Mode

- **Mode**: `SDD`
- **Selection rationale**: 7 tasks across three modules (lumen-system →
  lumen-feign → lumen-us) with a cross-module dependency chain — beyond Batch
  Inline.

## Verification Dimensions

| Dimension | Status | Findings |
|:--|:--|:--|
| Completeness | Pending | - |
| Correctness | Pending | - |
| Coherence | Pending | - |

**Overall**: Pending

## Review Gates

- **Mandatory review points**: 
- **Blocking categories**: 

## Escalation Rules

- **When to rewind to proposing**: new scope appears; key design assumption wrong; interfaces change materially
- **When NOT to continue**: contract intent lock no longer matches proposal scope
