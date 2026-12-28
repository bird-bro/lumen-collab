# Proposal: endo-station-web

## Why

Stage B frontend of the `endo-workstation` coordination: the ENDO registration/worklist routes
must mount the shared station components extracted in stage A (`workstation-shell-shared-web`)
configured for the endoscopy department, against the real `/api/v1/endo` backend surface that
`endo-station-sev` delivers. Copying US pages would fork behavior that is already
component-shared.

## What Changes

- Add the typed API client `src/api/endo-orders.ts` mirroring `src/api/us-orders.ts` against
  `/api/v1/endo/**` (resolve/create/page/status-counts/slot-options/amend/cancel/rooms/
  slot-configs) — no mock layer; the dev proxy hits the real ENDO host (port 8084 behind the
  unified entry).
- Add `src/pages/endo/registration/` (`index.tsx` route wrapper + `station.tsx` config) and
  `src/pages/endo/worklist/` (`index.tsx` + `station.tsx`), thin configured wrappers of the
  shared components, mirroring the US page pair's structure and public-export conventions.
- ENDO registration config: stationCode `endo`, modality `ENDO`, saved-search pageKey
  `endo-registration`, column-persistence key `endo-registration.columns.v1`, last-room key
  `endo-last-room`, permissions `endo:order:{create,update,cancel,list}`, the shared
  gender/id-type/patient-source dict constants, the kernel registration-status bridge/head/
  live-states (the existing `@/utils/dict-items` constants), NO extension slot.
- ENDO worklist config: pageKey `endo-worklist`, column key `endo-worklist.columns.v1`,
  permissions `endo:order:{list,update}`, report status vocabulary via
  `ENDO_REPORT_STATUS_DICT_ID` (1033) + its existing bridge, `reportRoute` pointing at the
  future `/endoscopy/report/:orderId`, and `reportAvailable: false` until stage C.
- Shared-shell additive seam: `StationWorklistConfig.reportAvailable?: boolean` (default true)
  — the worklist's ops 诊断 action renders only when set; US wrappers stay untouched
  (undefined = true).
- Menu URL wiring: `CONSOLE_ROUTE_BY_COMPONENT` gains
  `'endo/registration/index' → '/endoscopy/registration'` and
  `'endo/worklist/index' → '/endoscopy/worklist'` (the component-key mapping is the station
  URL contract; the seed's relative path column mirrors V3/V58).
- Router: children `endoscopy/registration` and `endoscopy/worklist` under the authenticated
  layout; the `/endoscopy` landing stays (W-home map already routes `endo → /endoscopy`).
- Tests: route-wrapper parity tests mirroring the US page-test anchors, a config-boundary test
  (no `us:` literals / US persistence keys inside the ENDO configs), workstations route test
  update, and the shell seam test (default true / explicit false).

## Capabilities

### New Capabilities

- `web-endo-station`: the ENDO registration + worklist route modules — their configuration,
  API client, menu URL wiring, and the stage-B report-entry suppression.

### Modified Capabilities

- `web-station-shell`: adds the optional `reportAvailable` worklist config seam (default true;
  purely additive — US behavior preserved).

## Impact

- **Code**: new `src/api/endo-orders.ts`, `src/pages/endo/**`; small additive edits to
  `src/components/station/worklist-page.tsx` (one conditional), `src/components/station/
  station-config.tsx` (one optional field), `src/routes/menu-paths.ts` (two map entries),
  `src/router.tsx` (two lazy children). No US page/config edits.
- **API**: consumes the new `/api/v1/endo/**` surface only; no other transport changes.
- **Data**: new saved-search/column localStorage keys under the `endo-` namespace; no shared
  key changes.
- **Tests**: new ENDO wrapper/config tests; US tests untouched and must stay green.

## Affected Stacks

- single-stack: lumen-web

## Depends-On

- coordination `endo-workstation` (stage B); backend `endo-station-sev` — implementation
  dispatches only after the backend API is verified (backend-first, PM dispatch mode)

## Scope

- In scope: the two ENDO route modules + API client + config seam + menu wiring + tests.
- Out of scope: the ENDO report workbench route (stage C), 1033 bridge adjustments, ENDO
  extension fields (stage D), visual redesign of the shared components, any US page edit.

## Success Criteria

- Both ENDO routes render the shared components with the ENDO config against the real backend;
  the worklist shows no 诊断 entry in stage B.
- Shared components still contain no US literals; US routes/tests unchanged and green.
- `cd lumen-web && pnpm test` and `cd lumen-web && pnpm build` exit 0.

## Constraints

- Thin wrappers only — no behavior copies from US pages; everything flows through the shared
  component contracts.
- No mock layer; unit tests stub API client modules at the seam only.
- No UI prototype round: the visuals are the user-confirmed shared components re-mounted with
  ENDO configuration (user ruling 2026-12-24: 登记页同组件换配置); user confirms on the real
  mounted routes before archive.
