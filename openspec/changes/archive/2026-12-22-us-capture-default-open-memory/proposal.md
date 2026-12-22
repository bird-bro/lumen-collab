# Proposal: us-capture-default-open-memory

## Why

Doctors enter a diagnosis-in-progress report to capture images immediately, but the capture float window currently stays closed. The restore/maximize choice is also lost on every page entry, so the doctor repeats the same layout adjustment.

## What Changes

- On report-page entry, the capture float window defaults open only when the report instance is `IN_DIAGNOSIS`; signed/completed reports stay closed.
- The float window remembers the browser's last maximize/restore choice in localStorage and applies it when opened.
- Manual open/minimize/close controls remain unchanged; the default is entry-only.

## Affected Stacks

- single-stack: frontend

## Depends-On

- none - standalone

## Scope

- In scope: `/us/report/:orderId` capture-open entry behavior and float-window layout memory; affected page tests.
- Out of scope: backend contracts, capture upload/paste rules, recording, pre-capture from the queue.

## Success Criteria

- A `COMPLETED` or `PRINTED` report does not open the capture float window on entry.
- An `IN_DIAGNOSIS` report opens it once on entry without manual clicking.
- Maximizing the window persists the choice; restoring persists the opposite choice; a later entry follows that stored choice.

## Constraints

- Keep the real `/api/v1/us/**` contract unchanged.
- Persist only in the browser (localStorage), not user/server preferences.

## Risks

- Auto-open may occlude small viewports → the existing drag/minimize controls remain available and completed reports do not auto-open.
