# Design

## Context

`latestVersion` (`UsReportPdfArchiveServiceImpl`) selects the newest row with an
`archive_status = 'ARCHIVED'` filter — the filter is the whole defect. The version table already
stores everything the new face needs (status, url, generated time per row), so the contract change
is a query-shape change plus DTO nullability, not a pipeline change.

## Goals / Non-Goals

- Goals: the read exposes the pending/failed newest row honestly; the web dialog can tell
  "render in flight" from "nothing to download".
- Non-Goals: changing the archive pipeline, the after-commit trigger, prior-version immutability,
  or the dormant print-log archive face.

## Decisions

- **One-row answer, no composite face.** The response stays a single row's projection (the
  newest by `version` desc). An older ARCHIVED row is never merged in: the coordination ruling
  (FAILED/PENDING newest → no download) makes the old url actively harmful, and a composite
  `{newest, newestArchived}` face would let the web re-introduce the stale-download bug.
- **`pdfUrl` nullable in the DTO.** `ReportPdfVersionLatest.pdfUrl` becomes `String` null-able by
  contract (PENDING/FAILED rows carry null in the table already — no mapping change beyond
  dropping the filter). The javadoc states the face rule so the next reader does not "fix" the
  null back to a fallback.
- **No status enum on the wire.** `archiveStatus` keeps its stored string values
  (PENDING/ARCHIVED/FAILED); the web matches on the same tokens — no translation layer.

## Risks / Trade-offs

- The web is the only consumer of this endpoint today; the nullability + new status values ship
  in the same batch as the web poll (`pdf-archive-latest-pending-web`), so no consumer sees the
  old contract against the new answers.
- Older archived versions lose their last download path (a FAILED newest hides them) — accepted
  explicitly by the user ruling 2026-12-10: a stale-content file is worse than no file.

## Migration / Compatibility

No schema change, no migration. The endpoint's response shape changes (pdfUrl nullable, status
values widened); no other service or client consumes `pdf-archive/latest`.
