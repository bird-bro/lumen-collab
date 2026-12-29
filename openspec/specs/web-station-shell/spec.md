# web-station-shell Specification

## Purpose
Provides shared registration and work-list workstation components that department route modules
configure with their station identity, APIs, permissions, vocabularies, and optional extension
surface.

## Requirements

### Requirement: Shared Registration Station Component

The web app SHALL provide a shared registration station component under `src/components/station/`
for registration query/filter state, create/edit flow, order list, actions, column preferences,
and saved searches.

#### Scenario: US registration mounts by configuration

- **WHEN** the `/us/registration` route renders
- **THEN** it mounts the shared component with the US station configuration and API adapter
- **AND** its visible behavior, permissions, vocabularies, and persistence keys remain the current
  US behavior

### Requirement: Station-Neutral Registration Configuration

Department route modules SHALL mount the shared registration component through typed station
configuration and an existing typed API adapter. The shared component MUST NOT hard-code a
department route prefix, permission family, dictionary id, saved-search page key, or
column-persistence key.

#### Scenario: Shared shell stays station-neutral

- **WHEN** the shared registration component source is inspected
- **THEN** it contains no hard-coded US permission family, US endpoint path, US dictionary id, or
  US persistence key

### Requirement: Optional Registration Extension Slot

The shared registration component SHALL accept an optional department extension slot. The US
pregnancy/HIS extension remains supplied and persisted through the US configuration; a department
that supplies no extension slot SHALL render no extension fields and submit no extension payload.
The shared component MUST NOT define US, ENDO, pregnancy, or HIS fields.

#### Scenario: US extension renders through its own slot

- **WHEN** the US wrapper provides its pregnancy/HIS extension configuration
- **THEN** the shared shell renders the current US extension block in its current positions

#### Scenario: No extension renders no fields

- **WHEN** a future department wrapper omits the extension slot
- **THEN** the shared registration component renders no extension controls and submits no
  extension data

### Requirement: Shared Work-List Station Component

The web app SHALL provide a shared work-list station component under `src/components/station/`
that owns the diagnostic query zone, report-status chip configuration, table columns and column
settings, saved searches, and status/action affordances. The component SHALL receive its report
status dictionary and status bridge through configuration and MUST NOT hard-code the US report
dictionary id or US persistence keys.

#### Scenario: US work list mounts by configuration

- **WHEN** the `/us/worklist` route renders
- **THEN** it mounts the shared component with the US API adapter, US report-status bridge, and US
  station configuration
- **AND** its current query defaults, chips, columns, and actions remain unchanged

#### Scenario: Shared work list stays station-neutral

- **WHEN** the shared work-list component source is inspected
- **THEN** it contains no hard-coded US report dictionary id, US permission family, US endpoint
  path, or US persistence key

### Requirement: US Route Wrapper Compatibility

The US registration and work-list route modules SHALL remain thin configured wrappers. They SHALL
preserve their existing route component keys, default exports, and currently exported helper
names used by tests. Extracting the implementation SHALL NOT change route keys, route behavior, or
the public page-test import surface.

#### Scenario: Existing route tests keep importing wrappers

- **WHEN** the existing registration/work-list tests import the US route wrappers and named
  helpers
- **THEN** those imports resolve and the tests continue to validate the current US behavior

#### Scenario: Route keys remain stable

- **WHEN** the router lazy-loads `/us/registration` and `/us/worklist`
- **THEN** it loads the same route component keys and configured shared components as before

<!-- synced from: endo-station-web 2026-12-29 -->

### Requirement: Worklist Report Availability Seam

The shared worklist station config SHALL accept an optional `reportAvailable?: boolean`
(defaulting to true when absent): the ops 诊断 action renders only when the effective value is
true. The seam is purely additive — existing US wrappers pass nothing and keep the action; the
shared component keeps no department knowledge (the flag is configuration, not a literal).

#### Scenario: Default keeps the US behavior

- **WHEN** a worklist config omits `reportAvailable` (the US wrappers)
- **THEN** the 诊断 action renders exactly as before

#### Scenario: Explicit disable removes the entry

- **WHEN** a worklist config sets `reportAvailable: false` (the ENDO stage-B wrapper)
- **THEN** no row renders the 诊断 action and no code path navigates to its report route
