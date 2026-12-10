# Design

## Context

`report-print-template` (archived 2026-12-09) shipped the print pipeline: template model
+ binding, one renderer asset for three outlets, a headless-Chromium renderer sidecar,
and the print action (log row + COMPLETED → PRINTED + after-commit PDF archive). The
2026-12-09 user rulings move the archive trigger to the sign event, add version
retention (the change-history chain for the cloud-report scenario), and compound
sign-into-print for the dominant "just click 打印" operator habit. The floating preview
dialog (replacing the fullscreen print route) landed in-session the same day.

## Goals / Non-Goals

- **Goals**: archived PDF exists from the sign moment (print-independent); version chain
  = report change history; one-click 完成-and-print; latest-version archive read for the
  web download entry.
- **Non-Goals**: patient QR/cloud-report viewing surface (later FILM-aligned proposal);
  archive-history management UI; dedicated repair endpoint (repair = 重开 + complete);
  radiology adoption (kernel entity is department-ready, wiring stays us-domain); any
  change to the renderer asset, pagination model, or sidecar contract.

## Decisions

### D1 — Version rows are a core entity in the department schema (the print-log shape)

`ReportPdfVersion` entity + mapper live in `lumen-core` report family
(`org.birdbro.lumen.core.report`), `@TableName("us_report_pdf_version")` landing in each
department's schema — the exact `us_report_print_log` pattern (D5 of report-print-template).
Columns: `id`, `report_id` (instance id), `version` (1-based per instance), `pdf_url`
(null until ARCHIVED), `archive_status` (PENDING/ARCHIVED/FAILED — reuse the print log's
constants), `trigger_source` (SUBMIT / COMPOUND_PRINT), `generated_by`, `generated_time`
+ the OPS `EntityBase` audit fields. Flyway: one additive migration in the us schema.
Version number = `COALESCE(MAX(version), 0) + 1` for the instance, computed in the sign
transaction (the report lock is held — no concurrent sign exists on the same instance).

### D2 — The archive hook rides the submit transaction, not the print transaction

`UsReportLifecycleServiceImpl.submit` inserts the version row (PENDING) inside the sign
transaction and registers the existing after-commit `archive(orderId, logId)` hook
(design D5 of report-print-template — the pipeline is runtime-optional, never inside the
tx). The archive orchestration class refocuses from print-time to sign-time: renamed
`UsReportPdfArchiveService` / `UsReportPdfArchiveServiceImpl` (same doArchive machinery:
printView → shell Feign → images-as-data-URIs → payload seam → sidecar → storePdf →
settle), its `archive(orderId, versionId)` now settles a version row. The print service
loses its archive queue and its archive-service dependency.

### D3 — Compound print = reuse the submit path, not a new machine edge

`UsReportPrintServiceImpl.print` widens its guard to accept IN_DIAGNOSIS (lock owner
only): it calls the lifecycle `submit(orderId)` first (same transaction joins —
signOnSubmit CAS, machine COMPLETED, release, SUBMIT op log), then the existing
COMPLETED → PRINTED flip + `markPrinted` + log row. No new state-machine edge (COMPLETED
stays a real signed state with its stamp); the version row inserted by submit carries
`trigger_source = COMPOUND_PRINT` via a submit variant parameter. Non-owner IN_DIAGNOSIS
prints refuse with the lock-conflict error (the submit CAS does it). REGISTERED / IN_EXAM
/ no-instance inputs keep the existing refusal (signed-instance guard widened, not
removed).

### D4 — Print log archive columns go dormant, not dropped

`report_print_log` keeps its columns; new rows leave `archive_status` / `pdf_url` null.
The pre-deploy rows (print-era archives) stay readable as history. `latestLog` keeps
returning print-history fields; the archive face moves to the new read. No destructive
migration (additive-first).

### D5 — Latest-version read is a new endpoint, not a print-log overload

`GET /api/v1/us/reports/{orderId}/pdf-archive/latest` → `ReportPdfVersionLatest`
(`version`, `archiveStatus`, `pdfUrl`, `generatedTime`) or null — newest ARCHIVED row by
version desc. The controller rides the report perms family (same as print routes). The
web dialog swaps its `latestPrintLog` archive read for this endpoint (print log remains
for print-history surfaces only).

## Risks / Trade-offs

- **FAILED archive = no cloud PDF until re-sign** (ruling: repair = 重开 + complete; no
  repair endpoint this phase). Mitigation for observability: the FAILED settle logs the
  degrade reason (existing warn log shape).
- **Version rows accumulate** on repeated recall/complete cycles — bounded by human
  editing frequency; no pruning this phase (storage cost is one PDF per sign, ~100KB).
- **Compound print couples sign + print in one click** — a print-dialog cancel still
  signs (the browser dialog blocks `window.print()` but the POST already ran; today's
  print flow has the same shape). Accepted: signing is the operator's intent when
  clicking 打印 from 诊断中 (the ruling's whole point).

## Migration Plan

One additive Flyway migration (us schema: `us_report_pdf_version`). No data backfill:
pre-deploy signed reports have no version rows until their next sign event (their
print-era archives, if any, remain readable via the dormant log columns; the latest
version read answers null for them — 没有数据不要显示).

## Open Questions

None — all rulings settled 2026-12-09 (trigger = sign event; compound print; new
version table; cloud-report surface deferred).
