# Proposal

## Why

The `/us/report` 危急值 tile only toggles local styling. The operator cannot choose or persist
an actual critical value, and the page cannot show the backend closed-loop state.

## What Changes

- Replace the tile toggle with a critical-value action that opens a report dialog.
- Provide a required free-text critical description input based on the actual examination.
- Submit the selected code to the backend critical-value endpoint and patch the returned
  instance state.
- Render NONE / REPORTED / CONFIRMED / CANCELLED explicitly, including audit metadata.
- Add the 撤销 affordance for REPORTED and CONFIRMED events.
- Keep the narrow-viewport 更多操作 menu behavior aligned with the inline tile.

## Capabilities

### New Capabilities

- none

### Modified Capabilities

- `web-us-station`: change the diagnosis-page critical-value action from a local toggle to the
  backend closed-loop dialog and state rendering.

## Impact

- `lumen-web` report API client, diagnosis action bar, dialog, and tests.
- Depends on the backend `us-report-critical-value-sev` contract; no mock layer.
