<!--
  Written by the verify step. This is the archive credential. Archive parses `overall`.
  Do not hand-edit; re-run verify to refresh. Keep it compact: no raw logs or source excerpts.
-->
---
verify:
  change: rep-temp-content-v3
  date: 2026-12-03
  overall: PASS
  stacks:
    backend:
      L1: PASS
      L2: "11/11"
      L3: PASS
    lumen-web:
      L1: PASS
      L2: "19/19"
      L3: PASS
---

# Verification: rep-temp-content-v3

Overall: **PASS**

## Stack Summary

| Stack | L1 Build | L2 Spec | L3 Tests | Log |
|:--|:--|:--|:--|:--|
| backend | PASS (reactor compile) | 11/11 | PASS — 798 tests / 0 failures | logs/test-backend.log |
| lumen-web | PASS — `pnpm build` exit 0 | 19/19 | PASS — 663 tests / 0 failures (40 files) | logs/build-lumen-web.log, logs/test-lumen-web.log |

3 deprecated scenarios (struck-through in the deltas, bodies preserved for history) are
excluded from the implemented/total counts: Content-and-prose-columns-exclusive (exam-setting),
Card-title-echo and 插入占位-splices (web-system-console).

## Scenario Alignment

### exam-setting (9 live scenarios + 1 deprecated)

| Scenario | Status | Evidence |
|:--|:--|:--|
| Public and private templates share one tree model | IMPLEMENTED | RepTempServiceImpl.java:141-157 (owner binding), :361-366 (scopeWrapper); AuthRepTempScopePermTests green in reactor |
| The prose pair survives on structured rows | IMPLEMENTED | RepTempContentApiTests `structuredCreateKeepsContentVerbatimAndTheProsePair` / `structuredUpdateRewritesThePairAndRoundTripsThroughWrapperMapping`; RepTempServiceImpl.java:152-159,168-190 |
| ~~Content and prose columns are exclusive~~ | DEPRECATED | superseded by the ruling above; body preserved in delta |
| Structured template stores the section model | IMPLEMENTED | guardContent version pin 3 (RepTempServiceImpl.java:292-305) + `structuredCreateKeepsContentVerbatimAndTheProsePair` |
| Invalid content rejected | IMPLEMENTED | `invalidContentIsRejectedNamingTheField` (create) / `updatePathRejectsInvalidContentNamingTheField` (update); retired v2 keys rejected via entity @JsonAnySetter capture |
| Blank or absent measure code writes through | IMPLEMENTED | `emptyMeasuresSectionRoundTripsAsArray` + RepTempNormalRangeApiTests (code-optional, unchanged) |
| Full-replace null content converts structured to prose | IMPLEMENTED | `nullContentUpdateConvertsStructuredToProseKeepingThePair` (pair survives, sections dropped) |
| Single-sided range normal is accepted | IMPLEMENTED | RepTempNormalRangeApiTests (reactor green) |
| A v2 row converts to v3 with the impression restored | IMPLEMENTED | V63__rep_temp_content_v3.sql + RepTempContentV3MigrationTests (`runMigrationStatements`, `missingContentImpressionNeverWipesAFilledColumn` — the COALESCE semantics) |
| Migration replay is a no-op | IMPLEMENTED | RepTempContentV3MigrationTests (replay byte-identical + `simpleAndDirectoryRowsAreUntouched`) |

### exam-report (2 scenarios)

| Scenario | Status | Evidence |
|:--|:--|:--|
| Template list aggregates from the setting domain | IMPLEMENTED | UsReportTemplateServiceImpl tree aggregation; UsReportTemplateApiTests green in reactor |
| Applying a template yields the section skeleton | IMPLEMENTED | UsReportTemplateServiceImpl `toSkeleton` backfills findingsText/impression from the pair; UsReportTemplateApiTests + SettingRepTempApiFallbackContractTest (`mirrorBindsTheProsePairAndDropsRetiredSectionKeys`) |

### web-system-console (19 live scenarios + 2 deprecated)

| Scenario | Status | Evidence |
|:--|:--|:--|
| Tab toggle switches scope without cross-leak | IMPLEMENTED | rep-temp-page.test.tsx:214,225 |
| Directory node creates a child directory | IMPLEMENTED | rep-temp-page.test.tsx:252,308 |
| Tree renders directories only | IMPLEMENTED | rep-temp-page.test.tsx:365 |
| 公共 option hidden without the public list perm | IMPLEMENTED | rep-temp-page.test.tsx:1236 |
| 公共 scope actions consult the public family | IMPLEMENTED | rep-temp-page.test.tsx:1252 |
| 个人 scope actions keep the base family | IMPLEMENTED | rep-temp-page.test.tsx:1276 |
| ~~Card title echoes the typed 节名~~ | DEPRECATED | superseded by 节名-edits-in-place; body preserved |
| 节名 edits in place inside the card head | IMPLEMENTED | rep-temp-page.test.tsx:504 |
| 区间 normal serializes the v2 range variant | IMPLEMENTED | rep-temp-page.test.tsx:823 |
| 文本 normal serializes the v2 text variant | IMPLEMENTED | rep-temp-page.test.tsx:863 |
| Empty normal serializes null | IMPLEMENTED | rep-temp-page.test.tsx:898 |
| Inverted range is blocked client-side | IMPLEMENTED | rep-temp-page.test.tsx:925 |
| Backfill reads the stored kind | IMPLEMENTED | rep-temp-page.test.tsx:947 |
| 操作 header carries the refresh affordance | IMPLEMENTED | rep-temp-page.test.tsx:1201 |
| Sectioned drawer edits the shared pair | IMPLEMENTED | rep-temp-page.test.tsx:531 (pair BELOW cards, 节区→表现→意见) + index.tsx:1210,1241 |
| Conversion keeps the pair and starts an empty skeleton | IMPLEMENTED | rep-temp-page.test.tsx:687,711 + index.tsx:729 (zero-mapping) |
| Structured row rejects v2-shaped content on save | IMPLEMENTED | rep-temp-page.test.tsx:601 (v3 shape pin: retired keys absent) |
| Live preview renders the print shape | IMPLEMENTED | rep-temp-page.test.tsx:1043 + index.tsx:1278 |
| Placeholder tokens highlight in the right table | IMPLEMENTED | rep-temp-page.test.tsx:1163 + index.tsx:891 |
| ~~插入占位 splices at the caret~~ | DEPRECATED | retired 2026-11-20; body preserved |
| Save normalizes leading whitespace per line | IMPLEMENTED | rep-temp-page.test.tsx:1173 |

## Issues

无阻塞项。备注：backend L1 复用 reactor 编译证据（`./mvnw test` 含全模块 compile）；编辑器行号以并行会话 dict-batch-map 归档后的提交树为准（76 行合并改动已入 HEAD）。
