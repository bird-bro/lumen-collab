<!--
  Written by the verify step. This is the archive credential. Archive parses `overall`.
  Do not hand-edit; re-run verify to refresh. Keep it compact: no raw logs or source excerpts.
-->
---
verify:
  change: us-order-query-extend-2
  date: 2026-12-01
  overall: PASS
  stacks:
    backend:
      L1: PASS
      L2: "12/12"
      L3: PASS
    lumen-web:
      L1: PASS
      L2: "14/14"
      L3: PASS
---

# Verification: us-order-query-extend-2

Overall: **PASS**

## Stack Summary

| Stack | L1 Build | L2 Spec | L3 Tests | Log |
|:--|:--|:--|:--|:--|
| backend | PASS | 12/12 | PASS | logs/build-backend.log · logs/test-backend-r2.log (exit 0) |
| lumen-web | PASS | 14/14 | PASS | logs/build-lumen-web.log · logs/test-lumen-web-r2.log |

## Scenario Alignment

### us-station (backend, 12/12)

| Scenario | Status | Evidence |
|:--|:--|:--|
| Status multi-select composes | IMPLEMENTED | RegistrationOrderServiceImpl.java:563-565 (withStatus gate over the shared builder) |
| Snapshot conditions hit the jsonb document (source IN) | IMPLEMENTED | :608-609 `.in` over `patient_snapshot->>'patientSource'` |
| Exam-item name matches fuzzily | IMPLEMENTED | builder EXISTS over exam_items (carried hunk, unchanged) |
| 检查室 condition filters by the order's room (IN) | IMPLEMENTED | :621 `.in(CollUtil.isNotEmpty, "room_id", ...)` |
| Apply-time range bounds the registration moment | IMPLEMENTED | :628-631 COALESCE(booking_time, create_time) — untouched |
| A pre-registered order appears on its booked day | IMPLEMENTED | same anchor; the booked-day test carried green through r1/r2 |
| 登记时间 range bounds the creation moment | IMPLEMENTED | :634-638 create_time bounds |
| 报告医生/报告时间 are truthful empty placeholders | IMPLEMENTED | :647 honest `1 = 0` when any report param present (blocking-category check passed) |
| 申请时间 range casts the free-text origin at date level | IMPLEMENTED | :556-567 constants (constructed-date zero-throw + round-trip) + :658-669 three bind shapes; calendar-invalid/year-0000 fixtures pinned (b6a25d8, bbdaf64) |
| 申请医生/申请科室 match fuzzily | IMPLEMENTED | :672-679 EXISTS-LIKE over us_registration_ext |
| Status counts respect the filters | IMPLEMENTED | :509-515 the meter rides the SAME appendWideConditions |
| The rail quick-search OR-matches the identity handles | IMPLEMENTED | builder keyword block :551-555; the wire now carries keyword (77c8ad8 — the pre-existing dead filter fixed) |

### web-us-station (frontend, 14/14)

| Scenario | Status | Evidence |
|:--|:--|:--|
| List renders with state and identity | IMPLEMENTED | carried; suite regression evidence |
| The card anatomy carries the v2 layout | IMPLEMENTED | carried |
| The card keeps one icon and one bold discipline | IMPLEMENTED | carried |
| The wide table carries the 9-column rework | IMPLEMENTED | carried |
| The wide query zone (always-visible row, superseded) | IMPLEMENTED | index.tsx:1940-2040 the 14-field fixed order; :1957/:1982 multi-selects; :571+1997-2030 the three no-default pickers; the fixed-order DOM assertion in us-registration-page.test.tsx |
| Column settings drag-sort, hide, reset | IMPLEMENTED | carried |
| Status chips carry the meter and multi-select | IMPLEMENTED | carried + the 18px chip scale (schipStyle → token.fontSize) |
| The rail quick-search narrows the list and the meter | IMPLEMENTED | us-orders.ts:329 keyword now serialized (the wire-shape unit pin) |
| Wide conditions compose through the query row | IMPLEMENTED | us-orders.ts:318-319 array joins + nine new keys; meter parity at both call sites |
| 我的查询 persists and auto-applies the default | IMPLEMENTED | index.tsx:271 SAVED_FILTER_KEYS (+3 text keys) · :306 applySavedQuery normalization (mount + explicit branches both pinned) |
| The wide state keeps the icon discipline | IMPLEMENTED | carried; the toggle item removed with the toggle |
| The wide table scrolls horizontally | IMPLEMENTED | carried |
| The wide columns follow the EIS layout | IMPLEMENTED | carried |
| Editing from the wide state never flips the mode | IMPLEMENTED | carried |

## Issues / Notes

- **L3 full-suite flakes (documented, not a regression)**: both frontend full runs flaked on
  load-dependent tests (r1: exam-body + number-rule delete Popconfirms "Found multiple tooltip";
  r2: exam-item Popconfirm + the birthdate backfill `''` — a ghost-node cross-test residue victim).
  FOUR victims across THREE files, every one isolated-green (31/31, 113/113) on identical code;
  signature = the named 2026-11-30 vitest-popconfirm-fullrun-flake family + jsdom overlay residue.
  Isolated runs are the family protocol's disposition; the batch-9 honest-record precedent applies.
- **Cross-change repair during verify (outside this change's diff)**: the interleaved `edc5881`
  rename (登记号 → 检查号) missed `AuthDictItemsLookupTests` — one-line assertion alignment
  committed as `238c1dc fix(system)` BEFORE the r2 rerun (attributed + fixed per the small-change
  bypass; NOT a us-order-query-extend-2 regression — our 114 lumen-us tests were green throughout).
- Commits verified: `866fd86` → `b6a25d8` → `bbdaf64` (backend), `9360d00` → `77c8ad8` (frontend),
  plus `238c1dc` (coordination repair). Backend suite exit 0 after the repair.
