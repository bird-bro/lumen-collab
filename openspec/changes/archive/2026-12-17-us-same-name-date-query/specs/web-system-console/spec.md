# Spec Delta: web-system-console

## ADDED Requirements

### Requirement: Uniform Date Query Controls

The log query's date range control SHALL carry the house preset family (今天 / 昨天 /
近7天 / 近30天 — 近N天 is the N days INCLUDING today — served by the shared frontend
preset source used by every other date query control, user ruling 2026-12-17) and SHALL
fire the query immediately when the range completes or clears (pick-and-go, user ruling
2026-12-17): a completed range re-queries with beginDate/endDate, a cleared range
re-queries without them — the date control needs no separate 查询 click. The 类别/账号
filters keep the explicit 查询 button.

#### Scenario: Completing the date range fires the query

- **WHEN** the operator picks a preset or completes a manual range
- **THEN** the log query carries the full-day bounds (yyyy-MM-dd) with no 查询 click

#### Scenario: Clearing the date range re-queries without bounds

- **WHEN** the operator clears the date range
- **THEN** the log query re-runs carrying neither beginDate nor endDate
