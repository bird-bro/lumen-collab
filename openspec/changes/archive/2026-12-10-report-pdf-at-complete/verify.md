---
verify:
  change: report-pdf-at-complete
  date: 2026-12-10
  overall: PASS
  stacks:
    backend:
      L1: PASS
      L2: "29/29"
      L3: PASS
    lumen-web:
      L1: PASS
      L2: "5/5 (web delta; the exam-report/pipeline scenarios are backend-owned)"
      L3: PASS
---

# Verification: report-pdf-at-complete

Re-verification 2026-12-10: the prior FAIL was caused entirely by the PARALLEL
session's in-flight `print-template-unbound-fallback` WIP (3 backend print-template
suites + 1 web hex-scan). That change is now verified green itself, and its carried
debt is closed (isDefault compile debt, V70 D4 dormancy migration, accession
collision, schema-test sync — see print-template-unbound-fallback/verify.md). This
change's surface re-rides the SAME fresh full-suite runs.

## Stacks

| Stack | Layer | Status | Detail |
|:---|:---|:---|:---|
| backend (lumen-sev) | L1 build | **PASS** | reactor compile rides `./mvnw test -q` full reactor; exit=0 (JDK 11); logs/test-backend.log |
| backend (lumen-sev) | L2 spec | **29/29** | all scenarios IMPLEMENTED (evidence carried from the prior audit + re-checked after the WIP rework, see below) |
| backend (lumen-sev) | L3 tests | **PASS** | `./mvnw test -q` full reactor exit=0 — incl. this change's lumen-us suites (lifecycle/print/print-archive/print-schema) and the setting print-template suites; logs/test-backend.log |
| lumen-web | L1 build | **PASS** | `pnpm build`; exit=0; logs/build-lumen-web.log |
| lumen-web | L3 tests | **PASS** | `pnpm test` 44 files / 730 tests all green (hex-scan stays green after the prior token fix); logs/test-lumen-web.log |

## Scenario alignment (carried from the prior audit; evidence re-verified post-rework)

### exam-report delta — 20/20

| Scenario | Status | Evidence |
|:---|:---|:---|
| Submit queues the PDF archive after commit | IMPLEMENTED | UsReportLifecycleServiceImpl.java:251,284,290-291 |
| Submit signs even when the sidecar is absent | IMPLEMENTED | UsReportPdfArchiveServiceImpl.java:93-99 (catch → settleFailed; sign tx separate) |
| Compound print from 诊断中 signs, prints and archives in one click | IMPLEMENTED | UsReportPrintServiceImpl.java:138-139,150 |
| Entering the report page acquires the lock and starts the exam | IMPLEMENTED | UsReportLifecycleServiceImpl (unchanged; lifecycle suites green) |
| A second enter on a locked report is refused with owner identity | IMPLEMENTED | same |
| Draft autosave persists content and returns over-range flags | IMPLEMENTED | same |
| Submit signs the report and completes the order | IMPLEMENTED | same |
| Abandon releases the lock back to the queue | IMPLEMENTED | same |
| First print flips a signed report to PRINTED | IMPLEMENTED | UsReportPrintServiceImpl.java:150-151 + log builder (no version insert) |
| Print on an unsigned report is refused | IMPLEMENTED | UsReportPrintServiceImpl.java:133 (A0440; 诊断中 = compound verb) |
| Compound print by a non-owner is refused | IMPLEMENTED | UsReportLifecycleServiceImpl.java:255 (CAS → lockConflict A0440) |
| Reprint appends a log row without changing status | IMPLEMENTED | UsReportPrintServiceImpl.java:149-165 |
| Print view reads without side effects | IMPLEMENTED | UsReportPrintServiceImpl.java:121 (signedInstance guard); PrintApiTests green |
| Print log carries the archive reference | IMPLEMENTED | log view reads the DORMANT vestigial face (V70: archive_status NULL; UsReportPrintServiceImpl.java:192 `.archiveStatus(log.getArchiveStatus())`); PrintSchemaTests dormant contract green |
| Applied template id is recorded for print resolution | IMPLEMENTED | repTempId path; PrintApiTests green |
| Print resolution survives multi-item orders | IMPLEMENTED | unchanged resolution chain; green |
| Re-completion appends a new version and keeps history | IMPLEMENTED | UsReportLifecycleServiceImpl.java:278 (max+1; no rewrite path) |
| Latest archive read answers the newest archived version | IMPLEMENTED | UsReportPdfArchiveServiceImpl.java:118 (ARCHIVED filter, newest) |
| Nothing archived answers null | IMPLEMENTED | same service null guards; PrintArchiveTests degrade suites green |
| Version rows are per instance and ordered | IMPLEMENTED | consecutive 1-based; PrintArchiveTests green |

### report-print-pipeline delta — 4/4

| Scenario | Status | Evidence |
|:---|:---|:---|
| Print archives a PDF through the sidecar | IMPLEMENTED | UsReportPdfArchiveServiceImpl.java:93-95,139,156,183 (sign-triggered; print never re-renders) |
| Sidecar absent degrades to paper-only | IMPLEMENTED | :99 settleFailed; sign never rolls back (DB-proofed by PrintArchiveTests) |
| Archived PDF reproduces the printed layout | IMPLEMENTED | :139 getRendererShell — the SAME single-source asset print view/paper consume; sidecar `preferCSSPageSize` |
| Plain print of a signed report reuses the archive | IMPLEMENTED | print() contains no archive call; PrintApiTests green |

### web-us-station delta — 5/5

| Scenario | Status | Evidence |
|:---|:---|:---|
| Preview tile opens the print view without side effects | IMPLEMENTED | print-preview-dialog.tsx:104 (GET only; POST only from runPrint) |
| 打印 in 诊断中 compounds sign and print in one click | IMPLEMENTED | index.tsx:893 (gate signed\|\|editable) + :899 (autoPrint carry) + dialog:169-173 |
| Print tile records the print | IMPLEMENTED | print-preview-dialog.tsx:158 (pdfArchiveLatest refresh) + runPrint POST |
| Tiles stay disabled before signing | IMPLEMENTED | index.tsx:835,846,884,893 (`.off` bindings; 打印 compound unlock) |
| 下载 PDF rides the latest archived version | IMPLEMENTED | print-preview-dialog.tsx:104,158 (pdf-archive/latest; hides on null) |

## Issues (non-blocking)

- **Task 5.2 (manual real-data smoke) stays with the user**: 完成-only report shows
  version 1 without any print; 诊断中 one-click 打印 ends 已打印 with version 1;
  recall → edit → complete appends version 2 with version 1 intact. One 重开 → 完成
  on the real backend settles it — it rides the same UI-confirmation pass as the
  renderer tweaks (续页无背景色 / 标题字号跟随配置).
- Sidecar smoke previously recorded PASS (`/health` ok + /render returns %PDF; the
  puppeteer-core `executablePath` fix in docker/pdf-renderer/server.js is in tree).
