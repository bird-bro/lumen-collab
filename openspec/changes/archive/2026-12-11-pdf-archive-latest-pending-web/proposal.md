# Proposal

## Why

The preview dialog's 下载 PDF reads `GET /pdf-archive/latest` once (dialog open; right after the
print POST) and never again. The archive render is async, so both reads land inside the PENDING
window: the dialog pins the PREVIOUS version's url and downloads a stale PDF after a re-sign.
The backend contract change (`pdf-archive-latest-pending`, coordination doc
`openspec/coordination/pdf-archive-latest-pending.md`) now exposes the pending row honestly —
the dialog must consume it.

## What Changes

- The preview dialog treats a PENDING newest row as "render in flight": 下载 PDF stays hidden
  and the dialog polls the same read (1s interval, 15 polls cap) until the newest row settles —
  ARCHIVED shows the button with the fresh url; FAILED or timeout keeps it hidden (no fallback
  to an older version's url — user ruling 2026-12-10).
- The one-shot `pdfArchiveLatest` re-read inside the print flow is replaced by the same
  PENDING-aware fetch+poll helper, so the 完成+打印 path waits for the archive it just started.
- API client face: `ReportPdfVersionLatest.pdfUrl` becomes nullable; `archiveStatus` matches the
  stored tokens (PENDING/ARCHIVED/FAILED).

## Capabilities

### New Capabilities

(none)

### Modified Capabilities

- `web-us-station`: the "Report Print Tile and Print View" requirement's 下载 PDF entry rule
  changes from "hides while nothing is archived" to "hidden while the newest row is PENDING or
  FAILED — polls until the render settles, never shows an older version's url".

## Impact

- `lumen-web`: `src/api/us-report.ts` (type face), `src/pages/us/report/print-preview-dialog.tsx`
  (fetch+poll helper replacing the two one-shot reads), `src/test/print-preview-dialog.test.tsx`
  (poll scenarios).
- Depends on the backend change `pdf-archive-latest-pending` shipping the new read semantics; the
  two changes batch-archive together (coordination gate).
