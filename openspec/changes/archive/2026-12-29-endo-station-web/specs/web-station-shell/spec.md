# web-station-shell — Shared Station Components

## ADDED Requirements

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
