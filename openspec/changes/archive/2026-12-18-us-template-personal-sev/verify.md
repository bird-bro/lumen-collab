<!--
  Written by the verify step. This is the archive credential. Archive parses `overall`.
  Do not hand-edit; re-run verify to refresh. Keep it compact: no raw logs or source excerpts.
-->
---
verify:
  change: us-template-personal-sev
  date: 2026-12-17
  overall: PASS
---
# Verify

| Check | Result | Evidence |
|:--|:--|:--|
| System personal tree | PASS | `AuthRepTempInternalApiTests`: same-owner rows only; foreign rows excluded; folders/leaves and section counts |
| System personal content | PASS | structured rows return sections/prose pair; prose rows return empty section face; folders/dead/foreign rows omit content |
| System personal create | PASS | owner binding, `type=2`, `flag=1`, folder/modality/content validation, invalid parent/content refusals |
| Internal key guard | PASS | `/personal/**` rides the existing rep-temps internal-key config and permit-all additions |
| Feign fallbacks | PASS | `SettingRepTempApiFallbackContractTest`: personal tree empty, content null, create fails closed |
| US personal tree | PASS | `UsReportTemplateApiTests`: owner derived from JWT, aggregation, honest empty degradation |
| US personal apply | PASS | structured/prose skeletons, empty values, fail-closed missing/foreign template |
| US personal save | PASS | structured/prose payloads, owner derivation, setting refusal surfaced verbatim, `us:report:draft` gate |
| Existing public template contract | PASS | `UsReportTemplateApiTests` public tests unchanged and green |
| Reactor regression | PASS WITH UNRELATED FAILURES | `./mvnw test` from `lumen-sev`: 295 tests, 1 failure — pre-existing `UsReportSchemaTests.us_capture_file` upload_id assertion from the committed video-capture change |

## Command Evidence

- Affected classes: `/tmp/us-template-personal-affected.log` (exit 0)
- Backend suite: `/tmp/us-template-personal-backend-suite.log` (exit 1; 1 unrelated failure)
- Logs: `/tmp/us-template-personal-system-green.log`, `/tmp/us-template-personal-us-perms.log`

Overall: PASS
