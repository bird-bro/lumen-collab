# Proposal: us-report-route-remount

## Why

When an operator switches to another order from the diagnosis rail, the workbench remains mounted for the parameter-only route change; the previous report can stay visible while the next enter request is in flight or fails.

## What Changes

- Key the `/us/report/:orderId` workbench by `orderId`, so each order switch remounts the page and discards its prior order-scoped state.
- Add a route-level regression test for the order-ID remount boundary.

## Affected Stacks

- single-stack: frontend

## Depends-On

- none - standalone

## Scope

- In scope: report-workbench route remount behavior; affected router tests.
- Out of scope: backend report lifecycle, draft autosave semantics, queue-rail interaction design.

## Success Criteria

- Changing `/us/report/:orderId` to a different order creates a fresh workbench mount.
- The previous exam's report content is never shown as the next report's content.
- Existing queue-card navigation, lock handling, and report actions remain unchanged.

## Risks

- A remount intentionally clears transient workbench state; the rail carry still re-seeds queue filters and the backend remains authoritative for locks and content.
