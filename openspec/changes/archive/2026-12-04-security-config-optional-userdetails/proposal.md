# Proposal: security-config-optional-userdetails

## Why

`framework/config/SecurityConfig.java` (OPS copy, `@RequiredArgsConstructor` field `userDetailsService`)
constructor-injects `UserDetailsService` and wires it into the `AuthenticationManagerBuilder`.
`scanBasePackages="org.birdbro"` pulls this config into every Servlet service, so any service
without login capability is forced to supply a bean. `lumen-us` and `lumen-patient` satisfy this
with dead placeholder classes (`UsUserDetailsService` / `PatientUserDetailsService`) whose
`loadUserByUsername` always throws `UsernameNotFoundException` and is runtime-unreachable — the
JWT path builds `Authentication` directly from token claims (`JwtAuthenticationTokenFilter`),
never through the username/password provider. Only `lumen-system` (the sole JWT issuer) injects
the real thing (`system/manage/service/impl/UserDetailsServiceImpl`).

Source ruling: `openspec/coordination/security-config-optional-userdetails.md` (audit +
facts verified 2026-12-03; no re-audit needed).

## What Changes

- `SecurityConfig.java`: replace the hard `UserDetailsService` constructor dependency with
  `ObjectProvider<UserDetailsService>`; in `configure(AuthenticationManagerBuilder)` build the
  provider wiring only when a bean exists (`getIfAvailable() != null`).
- Delete `lumen-us/src/main/java/org/birdbro/lumen/us/security/UsUserDetailsService.java` and
  `lumen-patient/src/main/java/org/birdbro/lumen/patient/security/PatientUserDetailsService.java`
  (dead placeholders; "never a credential source" semantics retire with them).
- No API contract change, no data/schema change, no new dependency.
- `lumen-system` login flow is untouched (real provider still wired the same way).

**BREAKING at the Java level only**: `SecurityConfig`'s constructor signature changes (it is a
framework `@Configuration` class — no external API surface).

## Capabilities

### New Capabilities

(none)

### Modified Capabilities

- `auth-rbac`: the framework `SecurityConfig` wiring requirement changes from "every service
  provides a `UserDetailsService`" to "the username/password provider is wired only when a real
  `UserDetailsService` bean exists (`lumen-system`)". The NoOp password-encoder pairing and the
  JWT-claims filter chain are unchanged and stay guarded (characterization scenarios).

## Impact

- `lumen-sev/framework/src/main/java/org/birdbro/framework/config/SecurityConfig.java` — direct
  modification of an OPS-copied line; violates ADDITIVE-FIRST, so the coordination adaptation
  list MUST record the deviation (upstream `SecurityConfig` updates will need a manual merge).
- `lumen-sev/lumen-us/.../security/UsUserDetailsService.java`,
  `lumen-sev/lumen-patient/.../security/PatientUserDetailsService.java` — deleted.
- naming.md consequence: the "domain-neutral auth shell where applicable" clause naturally
  converges — `lumen-us` / `lumen-patient` root packages are left with only the app class.
- Verification: system / us / patient context-loads smoke; system login-flow tests stay green;
  full reactor green. Per the backend-build ruling, runtime/context confirmations go to the
  user as a numbered checklist (IDEA run), while the reactor test run follows the session's
  build protocol.
