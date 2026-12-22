---
verify:
  change: us-template-body-expand-sev
  date: 2026-12-22
  overall: PASS
  stacks:
    backend:
      L1: PASS
      L2: "16/16"
      L3: PASS
---

# Verification: us-template-body-expand-sev

## backend

| Layer | Status | Detail |
|:---|:---|:---|
| L1 build | PASS | `./mvnw compile -q` (JDK 11); exit=0; `logs/build-backend.log` |
| L2 spec | 16/16 | all scenarios IMPLEMENTED (evidence below) |
| L3 tests | PASS | `./mvnw test -q`; exit=0, zero failures — full reactor; `logs/test-backend.log` |

## Scenario alignment

| Scenario | Status | Evidence |
|:---|:---|:---|
| Public and private templates share one tree model | IMPLEMENTED | RepTempServiceImpl owner binding + scopeWrapper; AuthRepTempApiTests |
| The prose pair survives on structured rows | IMPLEMENTED | RepTempServiceImpl write paths (pair rides both forms); RepTempContentApiTests |
| Content and prose columns are exclusive | IMPLEMENTED | deprecated 2026-12-03 — superseded by the pair-survival ruling; body preserved for history |
| Tree returns both scopes independently | IMPLEMENTED | getTree(type) scope split; AuthRepTempApiTests |
| Template page under a folder | IMPLEMENTED | getPage (upId + name filter, paged) |
| Template payloads carry the content object | IMPLEMENTED | create/update content handling; RepTempContentApiTests |
| Static pins admit either family | IMPLEMENTED | RepTempController.java:57/66/76 (`hasAnyAuthority` either-family) |
| Tree and page echo the folder's body anchor | IMPLEMENTED | RepTempServiceImpl.java:123-124 (tree) / :157 (page); RepTempBodyAnchorApiTests 7/7 |
| A folder binds one enabled body part of its modality | IMPLEMENTED | guardBodyAnchor RepTempServiceImpl.java:601; bind/echo tests |
| Template and private rows refuse a body anchor | IMPLEMENTED | same guard, content-free refusals; tests |
| Clearing the anchor unbinds the folder | IMPLEMENTED | unconditional `.set(RepTemp::getBodyId, …)` :208 |
| Expand keys resolve hit folders through the body tree | IMPLEMENTED | listInternalExpandKeys :279-330; RepTempExpandKeysInternalApiTests 7/7 |
| Dangling items and missing anchors degrade to an empty list | IMPLEMENTED | selectBatchIds + @TableLogic skip; no-hit empty test |
| The internal read stays machine-facing | IMPLEMENTED | application.yml:102 + InternalPermitAllConfigTests pin |
| Expand keys resolve from the order's exam items | IMPLEMENTED | UsReportTemplateController.java:94 + UsReportTemplateServiceImpl.java:208/:228; UsReportTemplateApiTests 21/21 |
| Degraded resolution answers an empty list | IMPLEMENTED | unknown order / empty items / Feign degrade → 200+[] |

## Notes

- Verify-round-1 failures were cleared same-batch: V71's physical FK violated the setting schema's ZERO-PHYSICAL-FK contract and the rep_temp column pin (15→16) — fixed by `V72__rep_temp_body_anchor_fk_drop.sql` + pin update + the migration test flipped to zero-FK (commit "fix(setting): rep_temp body anchor drops the physical FK per the zero-FK contract"); re-run green.
- Verify-round-2's single red (`UsReportSchemaTests`, `us_capture_file.upload_id`) was FOREIGN (commit `1cfb3bf`, the `us-capture-video-recording-sev` change) and cleared by the user-authorized housekeeping commit "test(us): pin the capture-file upload_id column (video-capture follow-up)".
