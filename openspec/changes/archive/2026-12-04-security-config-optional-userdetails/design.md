# Design — security-config-optional-userdetails

## Context

`framework/config/SecurityConfig.java` (OPS copy) extends `WebSecurityConfigurerAdapter` with
`@RequiredArgsConstructor`; field `userDetailsService` (`:32`) is consumed in
`configure(AuthenticationManagerBuilder)` (`:132-139`) as
`auth.userDetailsService(...).passwordEncoder(NoOpPasswordEncoder.getInstance())`, and
`authenticationManagerBean()` (`:65-69`) exposes the manager as a bean. Every Servlet service
scans `org.birdbro`, so each must supply a `UserDetailsService`; `lumen-us` / `lumen-patient`
do it with dead, always-throwing placeholders. Verified facts and rulings live in
`openspec/coordination/security-config-optional-userdetails.md` (2026-12-03 audit).

The edit touches an OPS-copied line directly — an ADDITIVE-FIRST exception that MUST land in
the coordination adaptation list.

## Goals / Non-Goals

**Goals:**

- `SecurityConfig` boots any service with or without a real `UserDetailsService` (zero-or-one).
- Delete both placeholder classes; full-repo `implements UserDetailsService` reduces to the
  system login component.
- Zero behavior change: system login flow, token filter chain, `AuthenticationManager` bean
  exposure all keep working as observed.

**Non-Goals:**

- No framework auth redesign, no Spring Security version/upgrade movement.
- No login capability introduced into `lumen-us` / `lumen-patient`.
- No changes to `TokenService`, JWT issuance, or `JwtAuthenticationTokenFilter`.
- No naming.md rewrite: the "domain-neutral auth shell **where applicable**" qualifier already
  covers a root package with only the app class; the wording converges by itself.

## Decisions

1. **`ObjectProvider<UserDetailsService>` over alternatives.** With `@RequiredArgsConstructor`,
   swapping the field type keeps the Lombok-generated constructor pattern; `getIfAvailable()`
   is the canonical zero-or-one lookup. `@Autowired(required = false)` would abandon the
   final-field constructor style; `Optional<UserDetailsService>` works but `ObjectProvider`
   is the Spring idiom and defers resolution to configure time. *Alternative considered:*
   a framework-provided default no-op bean — rejected, it re-creates the dead-placeholder
   semantics the change removes.
2. **Conditional wiring inside `configure(AuthenticationManagerBuilder)`.** `uds == null` →
   build nothing (skip provider AND encoder); the NoOp pairing stays inside the `if` — pairing
   an encoder with no provider is dead wiring. System path compiles to the identical call chain.
3. **`authenticationManagerBean()` stays unconditional.** Token-only services get an
   effectively empty manager; the audit confirmed nothing on those services consumes it, and
   keeping the bean avoids touching the `@Bean` surface.
4. **Regression guards ride the delta spec's characterization scenarios** (NoOp pairing =
   incident c214bd1 guard; claims-only auth on token-only services). The existing system
   login-flow tests are the primary green gate and must pass UNMODIFIED.

## Risks / Trade-offs

- [Direct OPS-line edit breaks future upstream syncs] → adaptation-list entry records the
  deviation; upstream `SecurityConfig` updates merge manually. This is the accepted cost of
  the ruling (coordination doc §Why a Ruling).
- [A hidden consumer of a fully-wired `AuthenticationManager` in us/patient] → audit states
  none; three-service boot smoke is the backstop.
- [`ObjectProvider` resolves per-configure-call] → resolution happens once at startup inside
  `configure(...)`; no runtime lookup on the request path.

## Migration Plan

Single deploy; no DB/schema/Flyway involvement. Rollback = revert the commit. Deployment order
irrelevant across services (each service boots independently; system behavior identical).

## Open Questions

None — rulings and facts are settled in the coordination doc.
