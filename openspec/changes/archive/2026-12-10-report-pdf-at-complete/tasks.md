# Tasks

## 1. Kernel: version entity + migration (backend)

- [x] 1.1 `lumen-core` report family: `ReportPdfVersion` entity (`@TableName("us_report_pdf_version")`, OPS Lombok combo, `@author birdbro`) + `ReportPdfVersionMapper`; archive-status constants reuse the print log's (PENDING/ARCHIVED/FAILED) and trigger-source constants (SUBMIT / COMPOUND_PRINT)
- [x] 1.2 Flyway additive migration in `lumen-us` `db/migration`: `us_report_pdf_version` (id, report_id, version, pdf_url, archive_status, trigger_source, generated_by, generated_time + EntityBase audit fields; index on report_id)

## 2. Archive orchestration refocus (backend)

- [x] 2.1 Rename `UsReportPrintArchiveService(Impl)` → `UsReportPdfArchiveService(Impl)`; `archive(orderId, versionId)` settles a version row (ARCHIVED + url / FAILED); machinery unchanged (printView → shell Feign → data-URI images → payload seam → sidecar → storePdf → settle); FAILED keeps pdf_url null
- [x] 2.2 `submit` (lifecycle impl): insert version row (version = max+1 per instance, trigger SUBMIT, status PENDING, operator) inside the sign transaction; register the after-commit archive hook (never in-tx); submit variant carries the trigger source so compound print reuses it
- [x] 2.3 `UsReportPrintServiceImpl.print`: remove the archive queue + archive-service dependency (print log row loses archive status/url writes)

## 3. Compound print + latest-version read (backend)

- [x] 3.1 `print` guard widening: accept IN_DIAGNOSIS (lock owner) → lifecycle `submit(orderId)` in the same tx (trigger COMPOUND_PRINT) → existing COMPLETED → PRINTED flip + `markPrinted` + log row; REGISTERED / IN_EXAM / no-instance refusal unchanged; non-owner IN_DIAGNOSIS refuses via the submit CAS (lock-conflict error)
- [x] 3.2 `GET /us/reports/{orderId}/pdf-archive/latest` controller route (report perms family) → `ReportPdfVersionLatest` view (version, archiveStatus, pdfUrl, generatedTime) or null; newest ARCHIVED by version desc
- [x] 3.3 TDD (tests first, red → green): submit queues version N after commit (GoldenTests-style suite); sidecar-absent sign still lands + row FAILED; compound print from 诊断中 ends PRINTED with version 1 + log row; non-owner compound print refuses; signed print creates no version; re-sign after recall appends N+1 keeping N; latest read answers newest ARCHIVED / null; print-log rows carry null archive fields

## 4. Web: compound tile + archive read swap (frontend)

- [x] 4.1 `pages/us/report/index.tsx`: 打印 tile gate `signed` → `signed || editable` with the compound title (完成并打印), aria/title text; tile classes follow the 2026-12-09 `.off` visual rule
- [x] 4.2 `print-preview-dialog.tsx`: archive read swaps `latestPrintLog` → `pdfArchiveLatest` (`@/api/us-report` new typed client from the contract); 下载 PDF rides the version url; print log read removed from the dialog
- [x] 4.3 TDD (tests first): dialog auto-print on 诊断中 patch chip via onPrinted PRINTED; 下载 PDF rides pdf-archive/latest url and hides when null; workbench tile enablement matrix (打印 in 诊断中, 预览 signed-only); existing print-preview-dialog + us-report-page suites stay green

## 5. Verify

- [x] 5.1 `/opsx:verify`: L1 build (backend `./mvnw compile -q` main-only via user-IDEA loop for tests; web `pnpm build`), L2 WHEN/THEN sweep over the three spec deltas, L3 affected suites
- [ ] 5.2 Confirm the matrix end-to-end on the real backend: 完成-only report has version 1 without any print; 诊断中 one-click 打印 ends 已打印 with version 1; recall → edit → complete appends version 2 with version 1 intact
