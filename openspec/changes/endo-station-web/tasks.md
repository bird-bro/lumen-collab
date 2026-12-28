# Tasks — endo-station-web

## 1. API client

- [x] 1.1 `src/api/endo-orders.ts`: function-for-function mirror of `us-orders.ts` against `/api/v1/endo/**` (resolve/create/page/status-counts/slot-options/amend/cancel/rooms/slot-configs), same envelope handling and types

## 2. Shell seam

- [x] 2.1 `station-config.tsx`: add `reportAvailable?: boolean` to `StationWorklistConfig` (doc comment: default true; stage-B ENDO passes false)
- [x] 2.2 `worklist-page.tsx`: gate the ops 诊断 `ConsoleAction` on the effective flag; shell-seam tests (default true / explicit false) + US wrapper tests stay green

## 3. ENDO pages

- [x] 3.1 `pages/endo/registration/station.tsx` + `index.tsx`: ENDO registration config (permissions `endo:order:{create,update,cancel,list}`, keys `endo-registration` / `endo-registration.columns.v1` / `endo-last-room`, shared dict constants, kernel status bridge/head/live-states, no extension) mirroring the US wrapper topology incl. test-anchored exports
- [x] 3.2 `pages/endo/worklist/station.tsx` + `index.tsx`: ENDO worklist config (`endo-worklist` keys, 1033 bridge via `ENDO_REPORT_STATUS_DICT_ID`, `reportRoute` → `/endoscopy/report/:orderId`, `reportAvailable: false`)
- [x] 3.3 Config-boundary test: no `us:` permission literal / US persistence key inside `pages/endo/**` and `api/endo-orders.ts`

## 4. Router + menu wiring

- [x] 4.1 `router.tsx`: lazy children `endoscopy/registration` + `endoscopy/worklist`; `menu-paths.ts`: two `CONSOLE_ROUTE_BY_COMPONENT` entries (`endo/registration/index`, `endo/worklist/index`); extend `workstations.test.ts`
- [x] 4.2 Route-wrapper tests for both pages (vi.mock at the API seam; navigation from the menu map lands on the routes)
- [x] 4.3 vite dev-proxy `/api/v1/endo` → 8084 direct-service rule (PM integration fix 2026-12-28, the patient/us rule twin with `VITE_ENDO_ENTRY_URL` override — missed in the original task list; required for real-backend verification on this no-nginx machine)

## 5. Gate

- [x] 5.1 `pnpm test` and `pnpm build` exit 0 (US suites untouched and green)
