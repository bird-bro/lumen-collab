# Design — endo-station-web

## Context

Stage A extracted the registration/worklist pages into `src/components/station/`
(`registration-page.tsx`, `worklist-page.tsx`) parameterized by `StationRegistrationConfig` /
`StationWorklistConfig` (`station-config.tsx`) with an injected `StationApi` adapter; the US
pages are thin wrappers (`pages/us/<page>/{index,station}.tsx`) and the behavior anchors. The
station URL contract: C-page routes resolve through `CONSOLE_ROUTE_BY_COMPONENT`
(`src/routes/menu-paths.ts`), W-home through `STATION_HOME_BY_PATH` (`endo → /endoscopy`,
already present). The backend `endo-station-sev` mirrors the US station surface under
`/api/v1/endo` with `endo:order:*`.

## Goals / Non-Goals

**Goals:**
- Mount both ENDO station routes on the shared components with ENDO-only configuration.
- Land the minimal additive shell seam (report-entry suppression) needed for stage B.

**Non-Goals:**
- No shared-component redesign, no US wrapper edits, no report route, no 1033 bridge changes,
  no ENDO extension fields (stages C/D).

## Decisions

- **D1 — Wrapper topology mirrors US**: `pages/endo/<page>/index.tsx` (route default export +
  re-exports the test-anchored helpers the US wrappers expose) + `station.tsx` (the config
  object + api assembly). Copy structure, never behavior.
- **D2 — Status constants reuse**: the ENDO configs import the existing registration-status
  bridge/label constants from `@/utils/dict-items` (kernel-wide vocabulary, `US_`-prefixed
  names). A cosmetic rename of shared constants is out of scope; the config-boundary test
  forbids US *permission/persistence* literals, not shared vocabulary imports.
- **D3 — Report entry**: additive `reportAvailable?: boolean` on `StationWorklistConfig`
  (default true). The 诊断 `ConsoleAction` in the ops column renders under the effective flag;
  `reportRoute` stays required and unused in B. 1033 chips/filters render truthfully empty
  until report rows exist.
- **D4 — API client shape**: `endo-orders.ts` is a function-for-function mirror of
  `us-orders.ts` (same response envelope handling); the `station.tsx` api assembly casts to
  `StationApi` the same way the US wrapper does.
- **D5 — Menu wiring**: two `CONSOLE_ROUTE_BY_COMPONENT` entries keyed verbatim on the seeded
  component strings (`endo/registration/index`, `endo/worklist/index`) → the ruling URLs
  (`/endoscopy/*`). Router gains two lazy children beside the existing `/endoscopy` landing.
- **D6 — Tests**: route-wrapper tests mirror the US page-test anchors (vi.mock at the API
  seam); a config-boundary test asserts no `us:` token or US persistence key inside
  `pages/endo/**` + `api/endo-orders.ts`; a shell-seam test covers default-true and
  explicit-false; `workstations.test.ts` extends to the new routes.

## Risks / Trade-offs

- [Shared component conditional could regress US ops column] → the flag defaults undefined→true
  and the US wrapper tests are the regression gate.
- [localStorage key namespace collisions] → all new keys carry the `endo-` prefix; the boundary
  test pins it.
- [Backend not yet verified when frontend work starts] → dispatch ordering rule: the frontend
  worker starts only after the backend API is user-verified (PM dispatch mode).

## Migration Plan

Pure frontend additive change; rollback = revert the commits. Deploy order irrelevant beyond
"backend first".

## Open Questions

(none — routes, keys, perms, dict ids, and the suppression seam are pinned by the coordination
doc and the backend change)
