# Design

## Context

`PrintPreviewDialog` fetches `pdfArchiveLatest` at two moments (open effect; right after the print
POST resolves) and stores the url in `archiveUrl` with no further refresh. The backend
(`pdf-archive-latest-pending`) now answers the newest row of any status, so a PENDING answer is
observable and the dialog can wait for the render it just triggered.

## Goals / Non-Goals

- Goals: one fetch+poll helper drives both entry moments; the button reflects the newest row's
  settle state; no stale url is ever rendered.
- Non-Goals: polling outside the dialog, touching the workbench tiles, print-log reads, the
  renderer/print chain itself.

## Decisions

- **One helper, both moments.** `fetchArchive(openId)` fetches once; `PENDING` arms the poll
  (1s × 15), `ARCHIVED` sets the url, `FAILED`/cap leaves it null. The open effect and `runPrint`
  both call it — the compound-print path needs zero special-casing because the POST's immediate
  re-read lands PENDING by construction.
- **Poll lifecycle rides the open effect's cleanup.** The open effect already resets
  `archiveUrl(null)` on reopen; the poll timer clears in the same cleanup, so closing the dialog
  or flipping orderId stops the loop. No state survives the dialog.
- **No extra UI state.** The button stays `archiveUrl && (COMPLETED || PRINTED)` — PENDING/FAILED/
  timeout all keep `archiveUrl` null. No spinner, no in-flight label: the render settles in
  seconds; the button simply appears (没有数据不要显示).
- **Type face mirrors the wire.** `ReportPdfVersionLatest.pdfUrl: string | null`; the dialog
  guards on the settled face, not on truthy-url alone (a PENDING row's null url must be
  distinguishable from "not fetched yet" in tests).

## Risks / Trade-offs

- A wedged sidecar burns 15 quiet requests per dialog open — accepted (design default approved
  2026-12-10); the cap bounds it, and reopening the dialog re-checks honestly.
- The poll is dialog-local: a user who closes and reopens mid-render re-arms it — harmless, the
  read is idempotent and cheap.

## Migration / Compatibility

Ships with the backend change in the same batch-archive; no consumer of the old one-shot
behavior remains.
