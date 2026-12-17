# Design

## Context

`HistorySideRail.tsx` owns the rail and 历史/同名 drawers, independent checked sets, and
`ReportCompareDrawer` mounting. The compare modal already owns per-open detail loading,
panel hide/restore, and write-back gating. See proposal.md.

## Goals / Non-Goals

**Goals:**
- Add a real multi-report picker without changing the compare modal's display/write-back model.
- Support paged cross-patient search and picks that survive page changes.
- Keep 历史/同名 behavior untouched.

**Non-Goals:**
- No new compare rendering form.
- No radiology/endoscope expansion.
- No mock layer; the panel uses the real backend APIs.

## Decisions

1. **Rail drawer, not EIS's large dialog.** The existing rail uses 540px drawers and the compare
   modal owns the detailed reading surface. A compact search/check panel keeps the rail grammar
   and avoids duplicating EIS's transposed table.

2. **Compare drawer gets an optional detail-reader prop.** Default remains
   `readReportHistoryDetail`, so history/same-name behavior is unchanged. Multi compare passes
   `readReportCompareDetail`. Alternative: switch the drawer globally — rejected because it
   would quietly change history's status contract.

3. **Checked rows survive pagination.** Keep a selected-row map keyed by `reportId`; the button
   count uses that map, not the current page. Stale report IDs are naturally absent from the map
   after an order reset; the backend refuses stale/unsigned details with the existing error shape.

4. **Reset by current order, not patient.** Multi compare is order-scoped: switching orders resets
   picks; switching patients alone does not imply a new current report.

5. **Manual 查询 button.** Unlike same-name's range-only query, multi compare has text filters.
   A click gives one explicit query boundary and avoids paged requests on every keystroke.

## Risks / Trade-offs

- [540px panel is narrower than EIS] → rows compress to identity + exam/time meta; the full
  comparison remains in the modal.
- [N detail calls on compare] → the picked set is ordinarily small; the existing modal already
  parallelizes per-open reads.

## Migration Plan

No migration. The backend lands first; the web feature activates only after wiring. Rollback is
frontend revert.

## Open Questions

None.
