# web-endo-station Specification

<!-- synced from: endo-station-web 2026-12-29 -->

## Purpose
The ENDO department's registration and work-list route modules: thin configured wrappers of
the shared station components against the real `/api/v1/endo` backend — the ENDO API client,
ENDO permission/persistence configuration, the station URL wiring for the seeded menu keys,
and the stage-B report-entry suppression via the shared shell's `reportAvailable` seam.

## Requirements

### Requirement: ENDO API Client

`src/api/endo-orders.ts` SHALL mirror `src/api/us-orders.ts` against `/api/v1/endo/**`:
patient resolve, order create/page/status-counts/slot-options/amend/cancel, station rooms, and
slot-config administration, typed from the shared station config contracts. It SHALL contain no
`/api/v1/us` path and no mock fallback — the vite proxy forwards to the real ENDO host.

#### Scenario: Client targets the ENDO surface

- **WHEN** the ENDO pages call any order/room/slot operation
- **THEN** the request goes to the corresponding `/api/v1/endo/**` path with the same
  request/response shapes as the US client, and no mock layer intercepts it

### Requirement: ENDO Route Modules

The router SHALL mount `/endoscopy/registration` and `/endoscopy/worklist` as lazy children of
the authenticated layout, each a thin wrapper (`src/pages/endo/<page>/index.tsx` importing its
`station.tsx` config) around the shared registration/worklist station components — mirroring
the US wrapper structure and public-export conventions. The wrappers SHALL carry the ENDO
configuration: stationCode `endo`, modality `ENDO`, `endo:order:*` permission tokens,
`endo-registration`/`endo-worklist` saved-search page keys, `endo-registration.columns.v1`/
`endo-worklist.columns.v1` column keys, `endo-last-room` room key, the shared gender/id-type/
patient-source dict constants, the kernel registration-status bridge, and for the worklist the
`ENDO_REPORT_STATUS_DICT_ID` (1033) vocabulary with `reportRoute` aimed at the future
`/endoscopy/report/:orderId`. No ENDO wrapper SHALL embed US permission strings, US persistence
keys, or an extension slot (stage B has no ENDO extension table).

#### Scenario: Registration route renders the shared component with ENDO config

- **WHEN** an authenticated user with the ENDO menu grant opens `/endoscopy/registration`
- **THEN** the shared registration station component renders with the ENDO config — create/
  amend/cancel gated by `endo:order:*`, queries and page state persisted under the
  `endo-registration` keys — and creating an order hits the real `/api/v1/endo/orders`

#### Scenario: Worklist route renders with ENDO config

- **WHEN** the user opens `/endoscopy/worklist`
- **THEN** the shared worklist component renders with the ENDO config, status chips resolve
  through the 1033 bridge, and order rows come from `/api/v1/endo/orders`

### Requirement: Stage-B Report Entry Suppression

Until the ENDO report station lands (stage C), the ENDO worklist SHALL NOT expose the ops
诊断 action: the wrapper passes `reportAvailable: false`, and the shared worklist renders the
action only when the config does not explicitly disable it. The report-status column and
filters remain (they truthfully show nothing while no ENDO report rows exist — the no-data-no-
display rule).

#### Scenario: No report entry in stage B

- **WHEN** the ENDO worklist renders any row's operations cell
- **THEN** the 诊断 action is absent, and US worklists (config without `reportAvailable`)
  still render it unchanged

### Requirement: ENDO Menu URL Wiring

The station URL registry SHALL resolve the seeded component keys to the coordination-ruled
routes: `endo/registration/index → /endoscopy/registration` and
`endo/worklist/index → /endoscopy/worklist` (the `CONSOLE_ROUTE_BY_COMPONENT` mapping is the
station URL contract; the seed's path column stays relative per the V3/V58 discipline). The W
home mapping `endo → /endoscopy` already exists and SHALL be preserved.

#### Scenario: Menu picks navigate to the ENDO station pages

- **WHEN** a user clicks the seeded 登记 / 诊断列表 C pages under the `内镜工作站` W node
- **THEN** the app navigates to `/endoscopy/registration` and `/endoscopy/worklist`
  respectively
