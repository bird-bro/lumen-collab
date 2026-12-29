# Proposal: endo-report-station-sev

## Why

Stage C of the `endo-workstation` coordination: the ENDO report workbench needs the shared
report domain. The kernel already carries the report entities, mappers, and content validator
(`org.birdbro.lumen.core.report` — the partial sink from the us-report-workflow batches), but
the application services, DTOs, and support classes still live in `lumen-us`'s `us.report`
package (48 files), and six report tables still carry `us_`-prefixed physical names that a
department-neutral ENDO schema cannot share. Copying any of it would fork the report rules the
same way stage A prevented for registration.

## What Changes

- Complete the report-domain sink: move the `us.report` application domain into
  `org.birdbro.lumen.core.report` — the 9 services (lifecycle, template, image, history,
  compare, critical value, print, pdf-archive, capture) + their impls, the DTO set, and the
  support classes (`UsReportImageNumbering`, `UsReportPrintData`, `UsReportRefusals`,
  `UsReportViews`), de-`Us`-prefixed per kernel naming. `lumen-us` keeps its 3 controllers
  (thin, unchanged paths/perms) and host plumbing (`PdfArchiveExecutorConfig`, PDF renderer
  sidecar config).
- Department-neutral report tables (the 2026-12-24 ruling's report-table clause): rename the
  six `us_`-prefixed report tables — `us_report` → `exam_report_document` (the content
  document; the kernel V1 `exam_report` order-side stub keeps its name), `us_capture_file` →
  `exam_capture_file`, `us_report_critical_value` → `exam_report_critical_value`,
  `us_report_image` → `exam_report_image`, `us_report_pdf_version` → `exam_report_pdf_version`,
  `us_report_print_log` → `exam_report_print_log`. Entity `@TableName` updates (the kernel
  entities are the single SQL source, the D9 pattern), canonical kernel DDL **V7** (the six
  tables distilled to the current us shapes, like V6), lumen-us ledger **V80** (one migration,
  six data-preserving `ALTER TABLE ... RENAME`), endo ledger **V8** copy (content-identical to canonical V7 at the endo ledger's next free version — the applied endo V7 menu seed is immutable, version numbers diverge per ledger).
- ENDO report surface: controllers mirroring the US trio under `/api/v1/endo/reports/**` +
  `/api/v1/endo/captures` + report templates, gated behind the `endo:report:*` permission
  family (the `us:report:*` family substituted 1:1), the host config twins (PDF renderer
  sidecar, capture transport ceilings), and `V9__endo_report_menu_seed.sql` (the
  `V63__us_report_perms_seed` twin: report F buttons under the seeded 诊断列表 C page, report
  C page + action perms, content-only anchors, admin auto-grant).
- 1033 one-level vocabulary (the coordination Vocabulary clause): a system-ledger migration
  (**V74**) adjusts the 内镜报告状态 dict to the one-level chain 待诊断 → 诊断中 → 已审核 →
  已打印 → 已取消, keeping the dormant two-level audit rows dormant (休眠行 preserved, no
  deletion); the frontend `REPORT_STATUS_BRIDGES[1033]` update rides `endo-station-web`'s
  successor `endo-report-station-web` in the same batch.
- Tests: transport-independent report tests move to `lumen-core`; the lumen-us report API
  suites stay as US parity anchors (table-name fixes for V80 in the same batch); lumen-endo
  gains the mirrored report API/permission/seed suites.

## Capabilities

### New Capabilities

- `endo-report`: the ENDO report station surface — the mirrored `/api/v1/endo` report/
  capture/template endpoints, the `endo:report:*` permission family, the report menu seed, and
  the 1033 one-level chain.

### Modified Capabilities

- `exam-report`: the two scenarios pinning `us_capture_file` / `us_report_image` update to the
  department-neutral table names (the sink and renames are otherwise behavior-preserving —
  the spec already describes the kernel report domain).

## Impact

- **Code**: `lumen-sev/lumen-core/src/main/java/org/birdbro/lumen/core/report/**` grows by the
  moved services/DTOs/support; `lumen-sev/lumen-us/.../us/report/**` thins to controllers +
  config; `lumen-sev/lumen-endo` gains the report controllers/config/seed; canonical kernel DDL
  V7; us V80; system V74; endo ledger V7+V8. No `framework`/`common`/`lumen-feign` changes.
- **API**: additive `/api/v1/endo/reports|captures|report-templates/**` + `endo:report:*`. All
  `/api/v1/us/**` paths, shapes, perms, and error contracts unchanged.
- **Data**: six tables renamed in the us schema (rows preserved); endo schema gains them via
  canonical V7; 1033 dict rows adjusted (dormant rows preserved). No column changes.
- **Tests**: report transport-independent suites move to core; us suites fix table names;
  endo gains mirrored suites; full reactor gate.
- **Ops/docs**: none beyond the migration ledger (PDF sidecar config twin documented in the
  endo yml).

## Affected Stacks

- single-stack: lumen-sev

## Depends-On

- coordination `endo-workstation` (stage C; stages A+B archived 2026-12-25/29)
- coordinates with `endo-report-station-web` (frontend workbench extraction + 1033 bridge +
  `/endoscopy/report` route) — the 1033 dict rows and the frontend bridge MUST land together

## Scope

- In scope: the report-domain sink completion, the six-table neutral renames (canonical V7 +
  us V80 + endo V7), the ENDO report HTTP surface + perms + seed, the 1033 one-level dict
  adjustment, and parity tests.
- Out of scope: ENDO-specific report content — body map/tags, pathology/infection fields,
  endoscope identity (镜号), print layout (stage D per coordination); two-level review; the
  frontend workbench extraction (`endo-report-station-web`); US behavior changes.

## Success Criteria

- `org.birdbro.lumen.us.report` retains only controllers + host config; the report application
  domain exists once, in `core.report`.
- All six report tables are department-neutral in both us (renamed, rows preserved) and endo
  (canonical V7) schemas; entity annotations are the single SQL source.
- The ENDO report surface mirrors the US contract 1:1 under the `/api/v1/endo` +
  `endo:report:*` substitution; the V8 seed grants the full admin chain.
- The 1033 dict carries the complete one-level chain with dormant audit rows intact.
- `cd lumen-sev && ./mvnw test -q` exits 0 across the reactor.

## Constraints

- `lumen-core` stays controller-free; the sink moves transport-independent logic only.
- The report-table renames ride their own migration (V80) — never piggyback on another batch
  (coordination rollback rule); `ALTER TABLE ... RENAME` preserves rows.
- US-facing behavior byte-preserved: the US controllers are not edited beyond whatever import
  moves require; the us-station + exam-report specs stay the US parity authorities.
- The 1033 dict adjustment and the frontend bridge update ship in the same release batch —
  the coordination Vocabulary clause makes them inseparable.
