# Tasks — endo-report-station-sev

## 1. Report-domain sink

- [x] 1.1 Move `us.report` services (9) + impls + DTOs (22) + support (4) + `UsReportCompareMapper` into `org.birdbro.lumen.core.report.{service,service.impl,dto,mapper,support}` with de-`Us`-prefixed kernel names (design D1 mapping); `lumen-us` controllers re-import with annotations unchanged; `PdfArchiveExecutorConfig` + sidecar yml stay host-side
- [x] 1.2 Transport-independent report tests move to `lumen-core` (the stage-A pattern); us report API suites stay in `lumen-us` as parity anchors
- [x] 1.3 House scan: no report business service remains in `us.report` (controllers + config only); `lumen-core` stays controller-free

## 2. Neutral report tables

- [x] 2.1 Canonical kernel `V7__report_domain_tables.sql`: the six tables distilled to the CURRENT us shapes (V62/V64/V67 evolution collapsed — derive from the live us table definitions); entity `@TableName` updates (`us_report` → `exam_report_document` + the five siblings)
- [x] 2.2 lumen-us `V80__report_tables_neutral_rename.sql`: six data-preserving `ALTER TABLE ... RENAME`; same-batch us test-name fixes (the D9 discipline)
- [x] 2.3 endo ledger V8 copy of canonical V7 (content-identical; the applied V7 menu seed is immutable — version sequences diverge per ledger) + ledger test (fresh-`endo` table set incl. the six neutral names, no `us_` table anywhere)
- [x] 2.4 Schema test pinning the canonical V7 shapes (the `OperationLogSchemaTests` pattern)

## 3. ENDO report surface

- [x] 3.1 Controller trio mirroring the US annotations 1:1 under `/api/v1/endo` (reports/captures/report-templates) with `endo:report:*` method checks, thin kernel delegates; host config twins (PDF sidecar target, capture ceilings, pdf-archive executor wiring); Feign array unchanged unless a report port requires a client
- [x] 3.2 HTTP parity tests mirroring the us report suites (lifecycle lock/transitions/refusals, capture pool incl. `orderId + uploadId` idempotency, image paste/order/cascade, history read, compare, critical value, print + pdf archive, record doctor, personal template tree/apply) + permission denial on every endpoint

## 4. Menu and perms seed

- [x] 4.1 `V9__endo_report_menu_seed.sql` (the V63 twin): F buttons for the `endo:report:*` action family under the seeded 诊断 worklist C page — NO report C page (the US V63 shape; PM ruling 2026-12-29 removed the over-seeded C page), grant carry-over, admin auto-grant, setval tails, content-only anchors, explicit `system.` qualification
- [x] 4.2 Seed tests: fresh apply / re-run no-op / role-1 chain complete / anchors break loudly

## 5. 1033 one-level vocabulary

- [x] 5.1 lumen-system `V74__endo_report_status_one_level.sql`: live one-level rows for the complete chain (待诊断/诊断中/已审核/已打印/已取消), dormant audit rows untouched (no delete/enable), content-guarded idempotent statements (the V59 discipline)
- [x] 5.2 Dict tests: one-level chain complete on 1033; dormant rows still disabled; re-run no-op

## 6. Gate

- [x] 6.1 House scan: no `us:report` literal / `us_` report table name inside `lumen-endo` or `lumen-core` (entity annotations are the single SQL source)
- [x] 6.2 `export JAVA_HOME=$(/usr/libexec/java_home -v 11) && cd lumen-sev && ./mvnw test -q` exits 0 across the reactor
- [x] 6.3 `openspec validate endo-report-station-sev` passes; spec WHEN/THEN covered by the tests above
