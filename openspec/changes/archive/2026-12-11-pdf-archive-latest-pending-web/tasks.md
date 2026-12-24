# Tasks

## 1. Frontend (lumen-web)

- [x] 1.1 TDD red: `print-preview-dialog.test.tsx` — PENDING newest hides 下载 PDF and polls;
      ARCHIVED settle shows the button with the fresh url; FAILED keeps it hidden despite an
      older ARCHIVED version; poll cap keeps it hidden; the print-flow re-read waits out the
      PENDING window (no stale url ever rendered).
- [x] 1.2 `src/api/us-report.ts`: `ReportPdfVersionLatest.pdfUrl: string | null`; doc comment
      states the newest-row face (PENDING/FAILED carry null url).
- [x] 1.3 `print-preview-dialog.tsx`: replace the two one-shot `pdfArchiveLatest` reads with the
      fetch+poll helper (1s × 15, PENDING arms / ARCHIVED sets / FAILED+cap leaves null); poll
      timer clears in the open effect's cleanup.
- [x] 1.4 Green: `pnpm test` (affected suites) + `pnpm build`; existing print-preview-dialog and
      us-report-page suites stay green.
