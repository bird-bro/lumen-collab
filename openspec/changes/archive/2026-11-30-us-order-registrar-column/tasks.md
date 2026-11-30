# Tasks — us-order-registrar-column

## 1. Feign + system endpoint (add-only, TDD)

- [x] 1.1 Red: a lumen-system test hits `GET /api/v1/system/internal/users/list?ids=` through the internal-key seam and asserts the {id, name} summaries (missing/deleted ids omitted); the Feign fallback contract test (the SystemRoomApiFallbackContractTest family) pins the empty-list degradation
- [x] 1.2 Green: `UserInternalSummary` DTO + `SystemUserApi` + `SystemUserApiFallback` (feign/system, add-only); `InternalUserController` + the read query in the manage domain (the room-controller pattern: X-Internal-Key family, unified envelope); the internal-key configurer gains the users path (additive entry)
- [x] 1.3 The api-spec delta section (internal user reads) rides the change's spec.md per the api spec organization

## 2. The join (TDD)

- [x] 2.1 Red: the US page test family — rows carry `registrarName` (ONE batched call per page asserted on the mocked seam); an unresolvable uid yields null (never a failed page); the meter call unaffected
- [x] 2.2 Green: `RegistrationOrderView` + `registrarName`; `applyRegistrarNames` after `applyRoomNames` (design D3); the mock seam family gains SystemUserApi

## 3. Verify

- [x] 3.1 `openspec verify` L1/L2/L3 — the lumen-us + lumen-system suites green (JDK 11 reactor); verify.md overall PASS
