<!--
  Written by the verify step. This is the archive credential. Archive parses `overall`.
  Do not hand-edit; re-run verify to refresh. Keep it compact: no raw logs or source excerpts.
-->
---
verify:
  change: us-order-query-extend
  date: 2026-11-27
  overall: PASS
  stacks:
    backend:
      L1: PASS
      L2: "8/8"
      L3: PASS
    lumen-web:
      L1: SKIP
      L2: "-"
      L3: SKIP
---

# Verification: us-order-query-extend

Overall: **PASS**

## Stack Summary

| Stack | L1 Build | L2 Spec | L3 Tests | Log |
|:--|:--|:--|:--|:--|
| backend | PASS | 8/8 | PASS | logs/build-backend.log · logs/test-backend.log |
| lumen-web | SKIP | - | SKIP | not an affected stack (frontend consumption = us-registration-wide-web) |

L1: `./mvnw compile -q` exit=0. L3: `./mvnw test -q` (full reactor) exit=0 — `lumen-us` alone
is 97 tests / 0 failures / 0 errors per surefire XML (UsRegistrationApiTests 36, incl. the two
new query scenarios); the `logs/test-backend.log` is quiet under `-q`, the exit code is the record.

## Scenario Alignment

| Scenario | Status | Evidence |
|:--|:--|:--|
| Status multi-select composes with the wide conditions | IMPLEMENTED | RegistrationOrderServiceImpl.java:487 (IN) |
| Snapshot conditions hit the jsonb document | IMPLEMENTED | RegistrationOrderServiceImpl.java:501-509 |
| Exam-item name matches fuzzily across the jsonb array | IMPLEMENTED | RegistrationOrderServiceImpl.java:510-513 (EXISTS per-element) |
| 检查室 condition filters by the order's room (NEW) | IMPLEMENTED | RegistrationOrderServiceImpl.java:516 (.eq room_id; null = no filter) + RegistrationOrderPageQuery.java:55 + UsRegistrationApiTests.java:917 |
| Apply-time range bounds the registration moment (anchor, re-scoped) | IMPLEMENTED | RegistrationOrderServiceImpl.java:524-526 (COALESCE positional binds; params unchanged) + RegistrationOrderPageQuery.java:72,76 |
| A pre-registered order appears on its booked day (NEW) | IMPLEMENTED | the anchor predicate above + UsRegistrationApiTests.java:954 (D2 range MATCH / D1-only excluded / meter parity) |
| Status counts respect the filters | IMPLEMENTED | RegistrationOrderServiceImpl.java:451-476 (statusCounts rides the SAME appendWideConditions — parity structural) |
| The rail quick-search OR-matches the identity handles | IMPLEMENTED | RegistrationOrderServiceImpl.java:493-497 (keyword OR-composed, AND-composed with the rest) |

## Issues

(none)

## Next

- PASS -> archive us-order-query-extend (batch-archive with us-registration-wide-web per the
  coordination gate: both verify.md overall = PASS first).
