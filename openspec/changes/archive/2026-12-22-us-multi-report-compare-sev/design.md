# Design

## Context

The US report domain already has a lock-free history compare read (`UsReportHistoryService`)
that only answers the current patient or same-name patients and only admits `COMPLETED`. The
compare modal consumes `ReportHistoryItem` rows plus a per-report detail read. See proposal.md
for the motivation.

## Goals / Non-Goals

**Goals:**
- Page arbitrary signed reports across patients/orders for the 多人对比 picker.
- Read one signed report's content/images without changing lifecycle state.
- Keep the existing history endpoints' behavior untouched.

**Non-Goals:**
- No write endpoint, no lock acquisition, no candidate-side content batch payload.
- No cross-modality API redesign; the US surface owns this endpoint family.
- No schema/model migration unless a measured query plan requires one.

## Decisions

1. **Separate compare service and endpoints.** `UsReportCompareService` and
   `/us/reports/compare/**` keep multi-compare semantics out of the history contract. Alternative:
   widening `/history` with a keyword mode — rejected because it would blur the existing
   A0400 scope rule and unexpectedly change the history picker's contract.

2. **Signed means `COMPLETED` or `PRINTED`.** Both states freeze the signed document. This
   differs deliberately from the existing history list, which remains `COMPLETED` only. The
   compare detail endpoint enforces this same signed-state set.

3. **One paged join query.** Candidate search joins `us_report` to `exam_order` server-side and
   uses MyBatis-Plus paging. Alternative: page orders then load reports — rejected because
   order/report cardinality and filtering would make pagination and sorting awkward.

4. **Reuse snapshot semantics.** Patient identity and exam item come from `exam_order`
   snapshots, exactly like history; the doctor's display name batch-resolves through the
   existing system-user Feign seam and degrades to null.

5. **One report per page row.** The unique `us_report.order_id` anchor means each order appears
   at most once, so no candidate dedupe is needed.

## Risks / Trade-offs

- [Unfiltered global browse can scan signed reports] → the endpoint is paged and ordered by
  signed time; add an index only if a real query plan requires it, not preemptively.
- [Cross-patient read is broad] → it stays behind `us:report:history`, the same permission that
  already admits same-name other-patient reads.
- [Large content payloads if many reports are picked] → the detail read remains per picked
  report and the modal's hide/min-one behavior controls the rendered set.

## Migration Plan

No data migration. Deploy the read-only API first; the web change remains inert until it wires
the new endpoints. Rollback is revert/deploy; no stored state changes.

## Open Questions

None.
