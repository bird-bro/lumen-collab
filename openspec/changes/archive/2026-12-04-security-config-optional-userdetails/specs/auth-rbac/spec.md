# Spec Delta — auth-rbac

## ADDED Requirements

### Requirement: Optional Username-Password Provider Wiring

The copied framework security configuration SHALL treat the `UserDetailsService`
(username/password credentials provider) as an OPTIONAL dependency: a service context that
exposes a real provider (`lumen-system`, the sole JWT issuer) SHALL have it wired into the
authentication manager builder exactly as before; a context that declares none (`lumen-us`,
`lumen-patient` — token-only services) SHALL boot with the provider wiring skipped. No service
SHALL be forced to declare a `UserDetailsService` bean merely to satisfy the shared security
configuration, and no placeholder credentials source SHALL exist anywhere in the codebase.

#### Scenario: Token-only service boots without a credentials provider

- **WHEN** `lumen-us` or `lumen-patient` starts in a context that declares no
  `UserDetailsService` bean
- **THEN** the application context loads successfully and registers no placeholder
  credentials provider
- **AND** JWT-secured request handling is unchanged — the token filter builds
  `Authentication` from token claims and no username/password path exists on the service

#### Scenario: Login-capable service keeps full provider wiring

- **WHEN** `lumen-system` starts
- **THEN** its real `UserDetailsService` (the login-flow component) is wired into the
  authentication manager builder with the no-op password-encoder pairing
- **AND** `POST /api/v1/system/login` behavior is unchanged

### Requirement: Security Wiring Regression Baseline (characterization)

Observed 2026-12-03 behavior of the copied framework security configuration that SHALL keep
passing unchanged through the optional-wiring rework. These scenarios are regression guards,
not new behavior.

#### Scenario (characterization): Login provider pairs a no-op password encoder

- **WHEN** the login flow validates a stored bare MD5 hash against a submitted password
- **THEN** the comparison runs through the explicit no-op password encoder (no `{xxx}`
  prefix required) wired alongside the credentials provider
- **AND** dropping the encoder pairing is a regression (incident c214bd1, 2026-10-21:
  encoder deletion broke login)

#### Scenario (characterization): Token-only services authenticate solely from JWT claims

- **WHEN** a request bearing a valid JWT reaches `lumen-us` or `lumen-patient`
- **THEN** the `Authentication` is built from the token's claims by the token filter, with
  no username/password provider involved
- **AND** no request path on those services consumes the authentication manager
