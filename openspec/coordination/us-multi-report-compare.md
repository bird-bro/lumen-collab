# Coordination: US Multi-Report Compare

> Cross-stack parent for enabling the report rail's 多人对比 source. The existing compare
> modal remains the rendering/write-back surface; this feature adds a cross-patient,
> signed-report candidate picker and its compare detail read.

## Why

The report side rail currently has a 多人对比 placeholder. Doctors need to compare arbitrary
signed US reports across patients and orders, not only the current patient's history or
same-name reports.

## Shared Design

- Candidate search: `GET /api/v1/us/reports/compare/candidates`
  - Query: `keyword`, `examItemName`, `bookingStart`, `bookingEnd`, `pageNum`, `pageSize`
  - Scope: `COMPLETED` or `PRINTED` reports only
  - Sort: `signedAt desc`, then `id desc`
  - Response: paged candidate rows carrying the compare-list identity/meta fields plus `status`
- Compare detail: `GET /api/v1/us/reports/compare/{reportId}`
  - Scope: `COMPLETED` or `PRINTED` reports only
  - Response: the existing history-detail shape (`reportId`, `orderId`, `content`, `images`)
  - Reads are lock-free and side-effect-free
- Permission: both endpoints use `us:report:history` (same read-only compare permission as
  same-name cross-patient history).
- Web: the rail opens a search/check panel. The current order's report is filtered from
  candidate rows and remains pinned as the compare modal's current panel. Multi picks are
  independent of history/same-name picks and reset when the workbench switches orders.

## Decisions

- 2026-12-17: Do not copy EIS's transposed drawer. Lumen's existing panel-form compare modal
  is the authoritative rendering and write-back surface.
- 2026-12-17: Add compare-specific endpoints instead of widening the history endpoint, so the
  existing history contract stays stable and multi-compare can include `PRINTED`.
- 2026-12-17: No artificial pick-count limit; the compare modal already supports hiding
  panels with a min-one guard.

## Change Registry

| Stack | Change | Status | Verify |
|:--|:--|:--|:--|
| backend | `us-multi-report-compare-sev` | verified | `openspec/changes/us-multi-report-compare-sev/verify.md` |
| frontend | `us-multi-report-compare-web` | verifying | `openspec/changes/us-multi-report-compare-web/verify.md` |

## Gate

Verify each stack independently. Batch-archive only after both registered changes pass.
