<!--
  Written by the verify step. This is the archive credential. Archive parses `overall`.
  Do not hand-edit; re-run verify to refresh. Keep it compact: no raw logs or source excerpts.
-->
---
verify:
  change: us-order-registrar-column
  date: 2026-11-30
  overall: PASS
  stacks:
    backend:
      L1: PASS
      L2: "3/3"
      L3: PASS
    lumen-web:
      L1: SKIP
      L2: "-"
      L3: SKIP
---

# Verification: us-order-registrar-column

Overall: **PASS**

## Stack Summary

| Stack | L1 Build | L2 Spec | L3 Tests | Log |
|:--|:--|:--|:--|:--|
| backend | PASS | 3/3 | PASS | logs/build-backend.log · logs/test-backend.log |
| lumen-web | SKIP | - | SKIP | consumed by us-registration-wide-web batch 7 |

L1: `./mvnw compile -q` exit=0. L3: `./mvnw test -q` (full reactor) exit=0 — the two
affected modules alone carry 436 tests / 0 failures per surefire (lumen-system incl. the
new AuthUserInternalApiTests 2/2; lumen-us incl. the fallback contract 1/1 + the page-join
assertions inside UsRegistrationApiTests). The log is quiet under `-q`; the exit code is
the record.

## Scenario Alignment

| Scenario | Status | Evidence |
|:--|:--|:--|
| Registration Surface — the page rows carry the registrar's display name (NEW) | IMPLEMENTED | RegistrationOrderServiceImpl.java `applyRegistrarNames` (ONE batched `listInternalByIds` per page's DISTINCT create_by set after applyRoomNames; CollUtil empty guards; degraded bands leave null) + RegistrationOrderView.java `registrarName` + UsRegistrationApiTests `pageRowsCarryTheRegistrarDisplayName` (times(1) batching + the null-degradation page) |
| api — Internal User Directory Read: existing uids only | IMPLEMENTED | InternalUserController (`/api/v1/system/internal/users/list`, X-Internal-Key family via the NEW InternalUserApiWebConfig — the room configurer byte-identical) + UserInfoService.listInternalByIds (live-rows-only select, omitted missing ids) + AuthUserInternalApiTests (2/2: id/name round-trip + the 401 keyless guard) |
| api — the fallback degrades honestly | IMPLEMENTED | SystemUserApiFallback (honest empty list) + SystemUserApiFallbackContractTest 1/1 + the US page's empty-answer band (the page NEVER fails) |

## Issues

(none — the validate WARNING on the api requirement's prose length is cosmetic; the
behavior is fully scenario-covered.)

## Next

- PASS -> archive us-order-registrar-column (batch-archive with us-registration-wide-web
  per the coordination gate once its reworked verify.md lands).
