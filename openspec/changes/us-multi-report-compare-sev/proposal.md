# Proposal

## Why

The report rail's 多人对比 is still a placeholder because the current history endpoint only
supports a current patient or same-name patient scope. Doctors also need to locate and compare
arbitrary signed US reports across patients and orders.

## What Changes

- Add a paged cross-patient candidate search for signed US reports (`COMPLETED`/`PRINTED`).
- Add a compare detail read that permits both signed report states and returns content and images.
- Keep both reads lock-free and side-effect-free.
- Reuse the existing `us:report:history` read permission.
- Do not change the existing history endpoint or its `COMPLETED`-only contract.

## Capabilities

### New Capabilities

- none

### Modified Capabilities

- `exam-report`: add the multi-report compare read capability alongside the existing
  cross-order history read.

## Impact

- `lumen-sev/lumen-us` report controller/service and its report-domain read path.
- No data-model change is intended; the query joins the existing order/report aggregates.
- The frontend consumes the new endpoints in `us-multi-report-compare-web`.
