<!--
  Written by the verify step. This is the archive credential. Archive parses `overall`.
  Do not hand-edit; re-run verify to refresh. Keep it compact: no raw logs or source excerpts.
-->
---
verify:
  change: security-config-optional-userdetails
  date: 2026-12-04
  overall: PASS
  stacks:
    backend:
      L1: PASS
      L2: "4/4"
      L3: PASS
---

# Verification: security-config-optional-userdetails

Overall: **PASS**

## Stack Summary

| Stack | L1 Build | L2 Spec | L3 Tests | Log |
|:--|:--|:--|:--|:--|
| backend | PASS | 4/4 | PASS | logs/test-backend.log |

L1 evidence: the affected-suite run (`-pl lumen-system,lumen-us,lumen-patient -am test`,
exit 0) compiles every touched module (framework/common/lumen-core/lumen-feign + the three
services); the user additionally confirmed IDEA compile + boot of all three services
(2026-12-04). The standalone `./mvnw compile` was intentionally not re-run per the
backend-build ruling (builds belong to IDEA in-session).

L3 evidence: final-tree affected suite exit 0 (framework/common/lumen-core/lumen-feign +
lumen-system/lumen-us/lumen-patient); the two new wiring tests GREEN
(surefire reports 2026-12-04 09:13); system login-flow tests passed UNMODIFIED.
radiology/endo/integration: zero edits, zero tests — out of scope.

## Scenario Alignment

| Scenario | Status | Evidence |
|:--|:--|:--|
| Token-only service boots without a credentials provider | IMPLEMENTED | `SecurityConfig.java:33` (`ObjectProvider` field) + `:138` (`getIfAvailable`); `UsSecurityOptionalWiringTests.java:28-31` + `PatientSecurityOptionalWiringTests.java:28-31` GREEN (0 `UserDetailsService` beans); placeholders deleted |
| Login-capable service keeps full provider wiring | IMPLEMENTED | `SecurityConfig.java:140-141` (provider + NoOp wired when present); system `UserDetailsServiceImpl` untouched; system suite (login/lockout) green unmodified |
| (characterization) Login provider pairs a no-op password encoder | IMPLEMENTED | `SecurityConfig.java:131-137` (incident c214bd1 comment verbatim) + `:141` (NoOp pairing inside the `if`); system login tests green |
| (characterization) Token-only services authenticate solely from JWT claims | IMPLEMENTED | `JwtAuthenticationTokenFilter` untouched (no diff under `framework/security/`); us/patient HTTP suites green under the real security chain |

## Issues

- Non-blocking: `openspec validate` WARNING — ADDED requirement "Optional Username-Password
  Provider Wiring" description >500 characters (advisory only; `--strict` unaffected paths
  pass). No action required for archive.

## Next

- PASS -> archive security-config-optional-userdetails.
