# Execution Contract

> Auto-generated compact bridge from planning artifacts.
> Do not duplicate full proposal/spec/design/tasks content here; cite source paths and line refs.
> Review AI-marked sections before applying. guard.sh checks contract existence + freshness.

## Source Map

- Proposal: `proposal.md`
- Specs: `specs/*/spec.md`
- Design: `design.md`
- Tasks: `tasks.md`

## Intent Lock

- **Change name**: endo-station-web
- **Problem to solve**:
Stage B frontend of the `endo-workstation` coordination: the ENDO registration/worklist routes
must mount the shared station components extracted in stage A (`workstation-shell-shared-web`)
configured for the endoscopy department, against the real `/api/v1/endo` backend surface that
`endo-station-sev` delivers. Copying US pages would fork behavior that is already
component-shared.

<!-- AI: summarize the above into 1-2 sentences -->
Two thin ENDO route modules + an `/api/v1/endo` API client mount the shared station shell with
ENDO config; one additive shell seam (`reportAvailable`) suppresses the stage-B report entry.
- **In scope**: the two ENDO route modules + API client + config seam + menu wiring + tests.
- **Out of scope**: the ENDO report workbench route (stage C), 1033 bridge adjustments, ENDO
  extension fields (stage D), visual redesign of the shared components, any US page edit.

## Approved Behavior

<!-- AI: review and confirm these verification scenarios -->
- `specs/web-endo-station/spec.md`
5:### Requirement: ENDO API Client
12:#### Scenario: Client targets the ENDO surface
18:### Requirement: ENDO Route Modules
32:#### Scenario: Registration route renders the shared component with ENDO config
39:#### Scenario: Worklist route renders with ENDO config
45:### Requirement: Stage-B Report Entry Suppression
53:#### Scenario: No report entry in stage B
59:### Requirement: ENDO Menu URL Wiring
67:#### Scenario: Menu picks navigate to the ENDO station pages
- `specs/web-station-shell/spec.md`
5:### Requirement: Worklist Report Availability Seam
12:#### Scenario: Default keeps the US behavior
17:#### Scenario: Explicit disable removes the entry


## Design Constraints

- **Architecture/Decisions**:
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
- **Technical constraints**:
- Thin wrappers only — no behavior copies from US pages; everything flows through the shared
  component contracts.
- No mock layer; unit tests stub API client modules at the seam only.
- No UI prototype round: the visuals are the user-confirmed shared components re-mounted with
  ENDO configuration (user ruling 2026-12-24: 登记页同组件换配置); user confirms on the real
  mounted routes before archive.

## Task Batches

<!-- AI: review task batching; adjust goals/inputs/outputs per batch -->
5:- [ ] 1.1 `src/api/endo-orders.ts`: function-for-function mirror of `us-orders.ts` against `/api/v1/endo/**` (resolve/create/page/status-counts/slot-options/amend/cancel/rooms/slot-configs), same envelope handling and types
9:- [ ] 2.1 `station-config.tsx`: add `reportAvailable?: boolean` to `StationWorklistConfig` (doc comment: default true; stage-B ENDO passes false)
10:- [ ] 2.2 `worklist-page.tsx`: gate the ops 诊断 `ConsoleAction` on the effective flag; shell-seam tests (default true / explicit false) + US wrapper tests stay green
14:- [ ] 3.1 `pages/endo/registration/station.tsx` + `index.tsx`: ENDO registration config (permissions `endo:order:{create,update,cancel,list}`, keys `endo-registration` / `endo-registration.columns.v1` / `endo-last-room`, shared dict constants, kernel status bridge/head/live-states, no extension) mirroring the US wrapper topology incl. test-anchored exports
15:- [ ] 3.2 `pages/endo/worklist/station.tsx` + `index.tsx`: ENDO worklist config (`endo-worklist` keys, 1033 bridge via `ENDO_REPORT_STATUS_DICT_ID`, `reportRoute` → `/endoscopy/report/:orderId`, `reportAvailable: false`)
16:- [ ] 3.3 Config-boundary test: no `us:` permission literal / US persistence key inside `pages/endo/**` and `api/endo-orders.ts`
20:- [ ] 4.1 `router.tsx`: lazy children `endoscopy/registration` + `endoscopy/worklist`; `menu-paths.ts`: two `CONSOLE_ROUTE_BY_COMPONENT` entries (`endo/registration/index`, `endo/worklist/index`); extend `workstations.test.ts`
21:- [ ] 4.2 Route-wrapper tests for both pages (vi.mock at the API seam; navigation from the menu map lands on the routes)
25:- [ ] 5.1 `pnpm test` and `pnpm build` exit 0 (US suites untouched and green)

## Test Obligations

<!-- AI: identify behaviors requiring failing-test-first from scenarios above -->
- **Behaviors requiring failing-test-first**: the reportAvailable seam (2.2 — default true /
  explicit false); menu URL wiring (4.1/4.2 — component keys resolve to `/endoscopy/*`).
- **Required edge cases**: ENDO worklist renders no 诊断 action; config boundary — no `us:`
  token / US persistence key in `pages/endo/**` + `api/endo-orders.ts`; 1033 chips truthfully
  empty with zero report rows.
- **Regression-sensitive areas**: the US wrapper suites are the parity authority and must stay
  untouched-green; `workstations.test.ts` extends without rewriting existing assertions.

## Execution Mode

- **Mode**: `Batch Inline`
- **Selection rationale**: 9 tasks, one stack, small additive surface + two thin wrappers — one
  dispatched worker, batch inline.

## Verification Dimensions

| Dimension | Status | Findings |
|:--|:--|:--|
| Completeness | Pending | - |
| Correctness | Pending | - |
| Coherence | Pending | - |

**Overall**: Pending

## Review Gates

- **Mandatory review points**: 
- **Blocking categories**: 

## Escalation Rules

- **When to rewind to proposing**: new scope appears; key design assumption wrong; interfaces change materially
- **When NOT to continue**: contract intent lock no longer matches proposal scope
