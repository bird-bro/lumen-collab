# us-narrow-rail-date-range-web

## Why

User ask 2026-12-01: the narrow rail's date query must also support a RANGE (查询日期段),
matching the wide band. The compact datenav only queried the single shared day.

## What Changes

- **Stack: lumen-web only** (`src/pages/us/registration/index.tsx` + its page test; no
  API contract change):
  - The datenav popover hosts the SAME 登记时间 pair as the wide band — one value, one
    handler (`createTimeRangeValue` / `onFilterRangeChange('createTimeStart', 'createTimeEnd')`),
    with the 今天/昨天/近7天/近30天 preset group, riding the popover head beside the
    per-day calendar (popover 231 → 300 to clear the 280px range floor).
  - A calendar pick resets to the single-day fallback (the explicit pair clears and the
    shared date takes over); clearing the picker restores the shared date.
  - The ‹ › 上一日/下一日 shift slides an explicit range WHOLE (both bounds ±1 day; the
    single-day fallback steps the shared date as before).
  - The datenav trigger reads the effective window: an explicit range renders the compact
    `MM-DD ~ MM-DD` form, the fallback renders `YYYY-MM-DD`; the calendar highlights the
    effective window.
- Spec sync: the web-us-station Order List compact-state clause amended in place (manual,
  no delta specs).

## Impact

- Tests: +2 (the popover pair feeds the wire + the trigger reads it; 下一日 slides the
  range whole / a calendar pick resets) — 115/115 green, build green.
