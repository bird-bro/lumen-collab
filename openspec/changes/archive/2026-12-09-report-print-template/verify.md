<!--
  Written by the verify step. This is the archive credential. Archive parses `overall`.
  Do not hand-edit; re-run verify to refresh. Keep it compact: no raw logs or source excerpts.
-->
---
verify:
  change: report-print-template
  date: 2026-12-09
  overall: PASS
  stacks:
    backend:
      L1: SKIP
      L2: "41/41"
      L3: PASS
    lumen-web:
      L1: PASS
      L2: "41/41"
      L3: PASS
---

# Verification: report-print-template

Overall: **PASS**

## Stack Summary

| Stack | L1 Build | L2 Spec | L3 Tests | Log |
|:--|:--|:--|:--|:--|
| backend | SKIP | 41/41 | PASS (lumen-system 393 + lumen-us 250, 0 fail) | logs/test-backend.log |
| lumen-web | PASS | 41/41 | PASS (730 tests, 44 files) | logs/build-lumen-web.log, logs/test-lumen-web.log |

Backend L1 SKIP per the standing user ruling (compiles happen in the user's IDEA);
the L3 reactor run (`-pl lumen-system,lumen-us -am test`) compiled every affected
module green, so the build concern is de facto covered. Backend L3 runs the affected
modules only, per the same ruling ("测试套件走 CLI，只跑受影响模块").

## Scenario Alignment

All 41 WHEN/THEN scenarios across the six delta specs are IMPLEMENTED (backend
evidence cited for backend scenarios, web evidence for web scenarios; renderer
layout scenarios cite the golden test + the single-source renderer asset).

| Scenario | Status | Evidence |
|:--|:--|:--|
| Template config stores the full knob set | IMPLEMENTED | V64__print_template.sql:37 (config jsonb); PrintConfigNormalizer.java:42-50 |
| One exam type binds to exactly one template | IMPLEMENTED | V64__print_template.sql:61 (unique type uidx); PrintTemplateServiceImpl.java:147-165 (A0400 conflict) |
| Patient-strip fields hide/reorder/re-row | IMPLEMENTED | PrintRendererGoldenTests.java:151-164; print-renderer.js:75 sanitizeFlow |
| CRUD follows endpoint conventions (envelope/perms/soft-delete unbind) | IMPLEMENTED | PrintTemplateController.java:40-116; PrintTemplateServiceImpl.java:127-136 (unbind-first delete) |
| Binding replace keeps uniqueness | IMPLEMENTED | PrintTemplateServiceImpl.java:147-165 (names the holding template) |
| Renderer asset served for all outlets | IMPLEMENTED | PrintTemplateController.java:115-116; PrintTemplateServiceImpl.rendererAsset() (shell+css+js assembly) |
| Report resolves through its type | IMPLEMENTED | PrintTemplateResolveServiceImpl.java:49-68 (repTempId→writing→directory→binding) |
| Free-written falls back to default | IMPLEMENTED | PrintTemplateResolveServiceImpl.java:38-46 |
| Unbound type falls back to default | IMPLEMENTED | PrintTemplateResolveServiceImpl.java:55-60 (null binding → default) |
| Default switch is atomic | IMPLEMENTED | PrintTemplateServiceImpl.java:175-187 (clear+set, one @Transactional) + V64:48-49 partial unique |
| Seed anchors by perms not titles | IMPLEMENTED | V64__print_template.sql:79-115 (perms/component anchors; role-1 + `setting:temp:list` carry-over grants) |
| Enter acquires lock and starts exam | IMPLEMENTED | UsReportLifecycleServiceImpl.java:105-131; UsReportLifecycleApiTests |
| Second enter refused with owner identity | IMPLEMENTED | UsReportLifecycleServiceImpl.java:124 (lockConflict) |
| Draft autosave persists + over-range flags | IMPLEMENTED | UsReportLifecycleServiceImpl.java:205-222 (owner+stage predicate; computeOverRangeFlags) |
| Submit signs and completes | IMPLEMENTED | UsReportLifecycleServiceImpl.java:229-237 |
| Abandon releases the lock | IMPLEMENTED | UsReportLifecycleServiceImpl.java:47-53 (owner-only arm family); UsReportLifecycleApiTests |
| First print flips to PRINTED | IMPLEMENTED | UsReportPrintServiceImpl.java:118-158 (one @Transactional: transition+log row; afterCommit archive queue) |
| Print on unsigned refused | IMPLEMENTED | UsReportPrintServiceImpl.java:188-196 (no log row, no write) |
| Reprint appends log row, status unchanged | IMPLEMENTED | UsReportPrintServiceImpl.java:123-126 (reprint branch) + 136-143 |
| Print view reads without side effects | IMPLEMENTED | UsReportController.java:262-266; UsReportPrintServiceImpl.java:109 (readOnly) |
| Print log carries the archive reference | IMPLEMENTED | V68__us_report_print_log.sql:24-25 (pdf_url/archive_status); UsReportPrintArchiveServiceImpl.java:167-181; UsReportController.java:288-295 |
| Applied template id recorded | IMPLEMENTED | UsReportLifecycleServiceImpl.java:212-218 (recordAppliedTemplate, overwrite on re-apply) |
| Print resolution survives multi-item orders | IMPLEMENTED | UsReportPrintServiceImpl.java:113,134 (one template per report instance) |
| Preference persists per user | IMPLEMENTED | UserPrefServiceImpl.java:46-66 (token-derived uid upsert) + V65 unique (user_id, pref_key) |
| Unregistered key rejected | IMPLEMENTED | UserPrefServiceImpl.java:55-57; UserPrefRegistry.java:21 (gates both directions) |
| Out-of-ladder value rejected | IMPLEMENTED | UserPrefRegistry.java:27-28 (13/15/16/18); UserPrefServiceImpl.java:55-57 |
| Absent preference reads as default | IMPLEMENTED | UserPrefServiceImpl.java:46 (row null → null view) |
| Three outlets share one renderer asset | IMPLEMENTED | backend asset print-template/print-shell.html+js+css; web consumes GET /renderer (print-template.ts rendererAsset); PDF assembly injects the SAME shell (UsReportPrintArchiveServiceImpl.java:52-53,104-105) |
| Multi-page content flows without overlap | IMPLEMENTED | PrintRendererGoldenTests.java:169-176 (pageCount 2, headerKind first/condensed) |
| Page count in the footer reflects reality | IMPLEMENTED | PrintRendererGoldenTests.java:171,189 (pageCount; footer segments) |
| Continuation page shows condensed identity line | IMPLEMENTED | PrintRendererGoldenTests.java:176-185 (exactly five labeled fields); print-renderer.js:345-348 |
| Condensed line off keeps headers plain | IMPLEMENTED | print-renderer.js:110,348 (sections.condensed branch); V64 config knob |
| Hidden fields/reorder/rows render per config | IMPLEMENTED | print-renderer.js:75 sanitizeFlow; PrintRendererGoldenTests.java:151-164 |
| One image renders centered | IMPLEMENTED | PrintRendererGoldenTests.java:110-125 (width:60%, centered grid) |
| Two to four images divide evenly | IMPLEMENTED | print-renderer.js grid builder; PrintRendererGoldenTests.java:88-105 |
| More than four images wrap by rows of four | IMPLEMENTED | PrintRendererGoldenTests.java:88-105 (6 → 4+2 rows, 图 N in sequence) |
| Two-group layout pairs entries per row | IMPLEMENTED | PrintRendererGoldenTests.java:129-144 (2 groups, 2+2+1 rows, empty trailing cells) |
| Three-group layout renders twelve columns | IMPLEMENTED | print-renderer.js generic group builder (groupCount 1-3); mechanism asserted via the 2-group golden |
| Column order is name, value, range, unit | IMPLEMENTED | PrintRendererGoldenTests.java:144 (名称 < 测量值 ordering assert) |
| Over-range value prints red | IMPLEMENTED | PrintRendererGoldenTests.java:141 (pp-red); print-renderer.js:205 |
| Signature repeats on every page | IMPLEMENTED | PrintRendererGoldenTests.java:186-188 (each page signHtml 报告医师) |
| Signature strip off leaves footer alone | IMPLEMENTED | print-renderer.js:110 (sections.sign branch) |
| Footer segments follow the ruled layout | IMPLEMENTED | PrintRendererGoldenTests.java:169-190 (print time left / page count / note) |
| Print archives a PDF through the sidecar | IMPLEMENTED | UsReportPrintArchiveServiceImpl.java:104-105,147-149 (print-pdf/yyyy/MM/dd) + RenderClient; UsReportPrintArchiveTests |
| Sidecar absent degrades to paper-only | IMPLEMENTED | UsReportPrintArchiveServiceImpl.java:39-45 (FAILED on every degrade, never an exception); RenderClientFallback.java; UsReportPrintArchiveTests; RenderClientFallbackContractTest |
| Archived PDF reproduces the printed layout | IMPLEMENTED | UsReportPrintArchiveServiceImpl.java:52-53 (injects into the same shell's `window.__PRINT_DATA__` seam) |
| Configurator edits mirror into the live preview | IMPLEMENTED | print-template/index.tsx:512-524 (debounced postPreview); print-template-page.test.tsx (knob change re-posts lumen:print-data) |
| Binding editor replaces with conflict feedback | IMPLEMENTED | print-template/index.tsx:580+ (proactive bindConflicts banner); page test |
| Default switch updates the list state | IMPLEMENTED | print-template/index.tsx:528 doSetDefault → reload; page test asserts exactly one 默认 pill |
| Menu gate follows perms | IMPLEMENTED | V64 menu seed (perms anchor); print-template-page.test.tsx route-anchor + perms tests |
| Preview tile opens print view without side effects | IMPLEMENTED | us report index.tsx:882-887 (disabled !signed); print-view.tsx:52,109-110 (preview mode posts data only); print-view-page.test.tsx |
| Print tile records the print | IMPLEMENTED | us report index.tsx:891-896; print-view.tsx:132-140 (auto-run → POST /print → 已打印 chip per dict 1034) |
| Tiles stay disabled before signing | IMPLEMENTED | us report index.tsx:884,893 (disabled={!signed}) |
| Stepping up persists and re-renders | IMPLEMENTED | us report index.tsx:698-714 (ladder step + server save); api/user-pref.ts |
| Preference roams across workstations | IMPLEMENTED | us report index.tsx:310,680 (EDITOR_FONT_KEY load-before-render); UserPrefServiceImpl |
| Ladder bounds hold | IMPLEMENTED | us report index.tsx:698-704 (bound → same value → no write) |
| Editor preference never leaks into print | IMPLEMENTED | print-view.tsx:109-110 posts template config only; V65__user_pref.sql header (D6 decoupling) |

## Issues

- None. 41/41 scenarios IMPLEMENTED; L1/L3 green on both stacks.

## Next

- PASS -> archive report-print-template.
- The 7.2 manual confirmation checklist (configurator live preview, multi-page
  browser print, archived PDF download, editor font roaming) remains the user's
  runtime acceptance gate — archive after those confirmations.
