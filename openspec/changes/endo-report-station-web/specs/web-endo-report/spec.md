# web-endo-report — ENDO Report Route

## ADDED Requirements

### Requirement: ENDO Report API Client

`src/api/endo-reports.ts` SHALL mirror `src/api/us-reports.ts` against
`/api/v1/endo/reports/**`, `/api/v1/endo/captures`, and `/api/v1/endo/report-templates/**`
with the same envelope handling and types — no `/api/v1/us` path, no mock fallback.

#### Scenario: Client targets the ENDO report surface

- **WHEN** the ENDO report route calls any report/capture/template operation
- **THEN** the request goes to the corresponding `/api/v1/endo/**` path with the US client's
  shapes, and no mock layer intercepts it

### Requirement: ENDO Report Route Module

The router SHALL mount `/endoscopy/report/:orderId` as a lazy child; the route module
(`src/pages/endo/report/`) SHALL be a thin wrapper carrying the ENDO workbench config:
stationCode `endo`, `endo:report:*` tokens, the 1033 vocabulary, body headings
内镜所见 / 内镜诊断, and no extension slot. `CONSOLE_ROUTE_BY_COMPONENT` SHALL map
`endo/report/index → /endoscopy/report` (the seeded V8 component key).

#### Scenario: Report route renders the shared workbench with ENDO config

- **WHEN** a user with the ENDO report grant opens `/endoscopy/report/:orderId`
- **THEN** the shared report workbench renders with the ENDO config — actions gated by
  `endo:report:*`, body headings 内镜所见 / 内镜诊断, statuses resolved through 1033 — and
  every operation hits the real `/api/v1/endo/**` surface

### Requirement: Worklist 诊断 Flip

The ENDO worklist config SHALL drop the stage-B `reportAvailable: false` (the default true
applies) and point `reportRoute` at `/endoscopy/report/:orderId` with the enter state payload —
the ops 诊断 action appears and navigates to the real route.

#### Scenario: The worklist 诊断 action navigates to the report

- **WHEN** a user clicks 诊断 on an `/endoscopy/worklist` row
- **THEN** the app navigates to `/endoscopy/report/{orderId}` with the enter state, and the
  report page enters the lifecycle under its `endo:report:*` checks

### Requirement: 1033 One-Level Bridge

`REPORT_STATUS_BRIDGES[1033]` and the 1033 fallback labels SHALL map the complete one-level
chain (待诊断 → 诊断中 → 已审核 → 已打印 → 已取消) to the kernel status tokens, in the same
release batch as the backend system V74 dict rows. The dormant two-level audit vocabulary
stays out of the live bridge.

#### Scenario: One-level statuses resolve on ENDO surfaces

- **WHEN** the ENDO worklist chips or report surface resolve report statuses through 1033
- **THEN** every one-level token maps to its dict row / bridge entry, and no two-level audit
  token appears in the live chain
