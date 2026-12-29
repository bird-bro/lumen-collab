# Design — endo-report-station-sev

## Context

The kernel already carries `org.birdbro.lumen.core.report` (11 entities incl.
`ReportInstance` `@TableName("us_report")`, 5 mappers, the content validator) — the partial
sink from the us-report-workflow batches. The application layer (9 services + impls, 22 DTOs,
4 support classes) remains in `lumen-us`'s `us.report` (48 files), and six report tables are
`us_`-prefixed (`us_report`, `us_capture_file`, `us_report_critical_value`,
`us_report_image`, `us_report_pdf_version`, `us_report_print_log`). The kernel V1
`exam_report` is the ORDER-side stub (order_id 1:1, DRAFTING/ISSUED); `us_report` (V62) is
the CONTENT document — the rename must not collide with it, hence `exam_report_document`.
The `exam-report` spec already describes a kernel-served report domain; the sink aligns the
implementation with it. The `V63__us_report_perms_seed` and D9's `V6`/`V78` patterns are the
precedents for the seed and the renames.

## Goals / Non-Goals

**Goals:**
- The report application domain exists once, in `core.report`; ENDO serves it like US does.
- Department-neutral report tables in both schemas via one governed rename migration.
- The 1033 one-level chain complete, dormant audit rows intact.

**Non-Goals:**
- ENDO-specific content (body map/tags, pathology/infection, 镜号, print layout) — stage D.
- Two-level review; any US behavior change; frontend extraction (`endo-report-station-web`).

## Decisions

- **D1 — Sink shape (the stage-A pattern)**: `us.report` services/DTOs/support move to
  `core.report.{service,dto}` de-`Us`-prefixed (`UsReportLifecycleService` →
  `ReportLifecycleService`, `UsOperationDiffs` → `OperationDiffs`,
  `UsReportImageNumbering` → `ReportImageNumbering`, ...); interfaces keep plain names; the
  US controllers re-import from the kernel packages with unchanged annotations. US-owned host
  plumbing stays: `PdfArchiveExecutorConfig` + PDF renderer sidecar yml (ENDO gets its own
  twins). `UsReportCompareMapper` moves to `core.report.mapper` (its SQL is department-neutral
  aggregate reads).
- **D2 — Rename targets**: `us_report` → `exam_report_document` (collision-free with the
  kernel V1 order-side `exam_report`), the other five keep their suffixes under the `exam_`
  prefix. One us migration (V80) with six `ALTER TABLE ... RENAME` statements (rows preserved);
  canonical kernel `V7__report_domain_tables.sql` distills the six CURRENT us shapes (the
  V62/V64/V67-era evolution collapsed, like V6 did for the op-log) and the endo ledger copies
  its CONTENT at the next free version V8 — the canonical dir and each department ledger are
  independent version sequences (the applied endo V7 menu seed is immutable; renumbering an
  applied migration breaks existing endo databases), so byte-identity is CONTENT identity,
  verified by the ledger test mapping endo V8 ↔ canonical V7. Entity annotations (`ReportInstance` etc.) update in the same batch — the
  single SQL source rule.
- **D3 — ENDO surface**: the controller trio mirrors `UsReportController` /
  `UsCaptureController` / `UsReportTemplateController` annotations 1:1 under `/api/v1/endo`
  with the `endo:report:*` family (`enter/draft/submit/abandon/paste/capture/history/order` +
  the full US token set). `V9__endo_report_menu_seed.sql` mirrors V63's shape (report C page
  `endo/report/index` + F buttons under the seeded 诊断列表 C page, content-only anchors,
  admin auto-grant, setval tails).
- **D4 — 1033 adjustment**: system ledger V74 aligns 内镜报告状态 to the one-level chain
  (live rows for 待诊断/诊断中/已审核/已打印/已取消 bridging the kernel tokens; the dormant
  待初审/待终审/审核中/已拒绝 rows keep their codes and stay dormant — no delete, no
  enable). The migration re-runs as a row-count no-op (the V59 discipline). The frontend
  `REPORT_STATUS_BRIDGES[1033]` counterpart ships in `endo-report-station-web` — same release
  batch, per the coordination Vocabulary clause.
- **D5 — Test strategy**: transport-independent report tests move to lumen-core (the D8
  stage-A pattern); the lumen-us report API suites stay as US parity anchors (table-name
  updates for V80 in the same batch — the 2.4 discipline); lumen-endo gains the mirrored
  report suites (parity substitution). Full reactor is the gate.

## Risks / Trade-offs

- [Six-table rename touches many us test fixtures] → one migration, one batch of test-name
  updates; the us suites are the regression gate and the endo mirrors prove the neutral path.
- [Rename vs in-flight report rows] → `ALTER TABLE ... RENAME` preserves rows by definition;
  no data rewrite; deploy order = artifact with the migration (the same core+host pairing
  rule as stage A's rollback note).
- [Content-document name (`exam_report_document`) diverges from the entity's history] → the
  entity is `ReportInstance`; a javadoc line pins the mapping; no code reads the old name.
- [1033 codes collide with dormant audit rows] → the adjustment appends new codes for the
  one-level states rather than reusing the dormant codes; the bridge maps tokens, not codes.

## Migration Plan

Deploy order: DB migration batch (us V80 rename + system V74 dict) rides the artifact that
carries the renamed annotations — core + both hosts together, never a new core with an old
host (stage A rollback rule). Rollback: the renames are invertible RENAMEs; the 1033 rows are
content-guarded adjustments; the ENDO surface is additive and drops independently.

## Open Questions

(none — scope, names, seeds, and the dict adjustment are pinned by the coordination doc, the
exam-report spec, and the V59/V63/V62 precedents)
