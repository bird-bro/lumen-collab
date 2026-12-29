# web-report-shell Specification

<!-- synced from: endo-report-station-web 2026-12-29 -->

## Purpose
The shared, parameterized report workbench: the writing surface (configurable body headings),
capture float window, staging pool + image paste/reorder panel, history side rail, compare
drawer, critical-value dialog, template panel, and print preview/direct-print — consumed by
department report route modules through a typed `ReportWorkbenchConfig` (permissions, report
status vocabulary, headings, labels, typed API adapter, optional extension slot) with zero
department knowledge inside the components.

## Requirements

### Requirement: Shared Report Workbench Components

The web app SHALL provide the report workbench as shared components under
`src/components/station/report/`, parameterized by a typed report-workbench config: the
writing surface (three-段 report body with configurable body headings — 超声所见/超声诊断 for
US, 内镜所见/内镜诊断 for ENDO), capture float window, staging pool + image paste/reorder
panel, history side rail, compare drawer, critical-value dialog, template panel, and print
preview/direct print. The shared components consume an injected typed API adapter and carry no
department knowledge: no `us:report:*` permission literals, no `/api/v1/us` paths, no US dict
ids, no US persistence keys.

#### Scenario: US report behavior preserved through the shell

- **WHEN** the US report route renders through the shared components with the US config
- **THEN** every existing US report page scenario passes unchanged at the wrapper level (the
  relocated page tests are the parity authority)

#### Scenario: Shared components stay department-neutral

- **WHEN** the shared report component sources are inspected
- **THEN** they contain no `us:report:` token, `/api/v1/us` path, or US-only dict id — all
  department identity arrives through the config

### Requirement: US Route Wrapper Compatibility

The US report route module SHALL remain a thin configured wrapper preserving its route import,
default export, and the named exports/tests rely on. Extracting SHALL NOT change route keys,
behavior, or the public page-test import surface.

#### Scenario: Existing report tests keep importing wrappers

- **WHEN** the existing US report tests import the route wrapper and its named helpers
- **THEN** those imports resolve and the tests continue to validate the current US behavior
