# Proposal

## Why

The preview dialog's 下载 PDF reads `GET /pdf-archive/latest` once and pins the URL. The archive
render is async (after-commit), so the read lands inside the PENDING window and answers the newest
ARCHIVED row — the PREVIOUS version's file. A 完成+打印 after a re-sign hands the operator a stale
PDF deterministically. The DB settles correctly; the read semantics hide the pending row.

## What Changes

- **BREAKING** (response semantics of an existing endpoint): `GET /api/v1/us/reports/{orderId}/pdf-archive/latest`
  answers the newest version row of ANY archive status (PENDING / ARCHIVED / FAILED, newest by
  `version` desc). `pdfUrl` becomes nullable and comes from the newest row only — a PENDING or
  FAILED newest row answers `pdfUrl: null`; an older ARCHIVED version is never substituted.
  The null carrier stays for a report with no version rows (never signed).
- `UsReportPdfArchiveServiceImpl.latestVersion` drops the `ARCHIVED` status filter; the returned
  face (`version`, `archiveStatus`, `pdfUrl`, `generatedTime`) still comes from one row.
- Cross-stack counterpart: `pdf-archive-latest-pending-web` (the dialog sees PENDING and polls;
  coordination doc `openspec/coordination/pdf-archive-latest-pending.md`).

## Capabilities

### New Capabilities

(none)

### Modified Capabilities

- `exam-report`: the "Versioned PDF Archive" requirement's latest-read face changes from
  "newest ARCHIVED version" to "newest version row of any archive status, pdfUrl only when
  ARCHIVED"; the download-fallback semantics (FAILED newest hides the entry, never falls back to
  an older archived version) are a user ruling recorded 2026-12-10.

## Impact

- `lumen-us`: `UsReportPdfArchiveServiceImpl` (one query change), `ReportPdfVersionLatest` DTO
  (pdfUrl nullable contract face), `UsReportPrintArchiveTests` (latest-read scenarios).
- API contract: `pdfUrl` nullable + `archiveStatus` gains PENDING/FAILED values — the only
  consumer is the web preview dialog (updated in the same batch by the web change).
