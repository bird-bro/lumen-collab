# Proposal

## Why

The side rail's 多人对比 icon is still a placeholder. Doctors need a cross-patient picker for
signed reports that feeds the existing compare modal.

## What Changes

- Activate the rail's 多人对比 entry with a search/check panel.
- Search the compare candidate API by keyword, exam item, and booking window, with pagination.
- Feed checked candidates to the existing `ReportCompareDrawer`; the current report stays pinned.
- Keep multi-report picks independent from history/same-name picks and reset them on order switch.
- Use the compare detail API for picked reports.

## Capabilities

### New Capabilities

- none

### Modified Capabilities

- `web-us-station`: replace the 多人对比 placeholder requirement with the real multi-report
  candidate panel behavior.

## Impact

- `lumen-web/src/api/us-report.ts`
- `lumen-web/src/pages/us/report/HistorySideRail.tsx`
- Existing compare modal/write-back behavior remains unchanged except for its picked-report source.
