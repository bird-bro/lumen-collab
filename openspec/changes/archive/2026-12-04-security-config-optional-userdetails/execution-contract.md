# Execution Contract

> Auto-generated compact bridge from planning artifacts.
> Do not duplicate full proposal/spec/design/tasks content here; cite source paths and line refs.
> Review AI-marked sections before applying. guard.sh checks contract existence + freshness.

## Source Map

- Proposal: `proposal.md`
- Specs: `specs/*/spec.md`
- Design: `design.md`
- Tasks: `tasks.md`

## Intent Lock

- **Change name**: security-config-optional-userdetails
- **Problem to solve**: The OPS-copied `SecurityConfig` hard-injects `UserDetailsService`, forcing every service to provide a bean; `lumen-us`/`lumen-patient` satisfy it with dead always-throwing placeholder classes that the JWT-claims path never reaches. Make the injection optional (`ObjectProvider`) and delete both placeholders, with zero behavior change to system login or the token filter chain.
- **In scope**: `framework/config/SecurityConfig.java` rework; deletion of `UsUserDetailsService.java` + `PatientUserDetailsService.java`; red→green boot tests in lumen-us/lumen-patient; smoke + reactor verification; coordination adaptation-list record.
- **Out of scope**: framework auth redesign; login capability for us/patient; `TokenService`/JWT issuance/`JwtAuthenticationTokenFilter` changes; naming.md rewrite (qualifier already covers the converged shape); DB/schema/Flyway.

## Approved Behavior

<!-- AI: review and confirm these verification scenarios -->
- `specs/auth-rbac/spec.md`
  - `Optional Username-Password Provider Wiring`: token-only service boots with zero `UserDetailsService` beans (delta scenario 1, test tasks 1.1/1.2); `lumen-system` keeps full provider wiring + login behavior unchanged (delta scenario 2, covered by existing unmodified login tests).
  - `Security Wiring Regression Baseline (characterization)`: NoOp encoder pairing survives (incident c214bd1 guard); token-only services authenticate solely from JWT claims. These are regression guards — must keep passing, verified via existing suites + smoke.

## Design Constraints

- **Architecture/Decisions**: `ObjectProvider<UserDetailsService>` (canonical zero-or-one; no default no-op bean); conditional wiring inside `configure(AuthenticationManagerBuilder)` with NoOp pairing INSIDE the `if`; `authenticationManagerBean()` stays unconditional. Full rationale: `design.md` Decisions 1-4.
- **Technical constraints**: no API contract change, no data/schema change, no new dependency; direct OPS-line edit is an ADDITIVE-FIRST exception that MUST be recorded in the coordination doc's adaptation list (`proposal.md` Impact); system login-flow tests must pass UNMODIFIED.

## Task Batches

- **Batch 1 — Red tests** (tasks 1.1-1.2): context-load tests in `lumen-us` + `lumen-patient` asserting zero `UserDetailsService` beans; RED today on the bean-count assertion. Output: two failing tests.
- **Batch 2 — Green** (tasks 2.1-2.2): `SecurityConfig` → `ObjectProvider` + conditional wiring; delete both placeholders. Edits are mutually independent; verification couples them (grep = only system真身; batch-1 tests GREEN; system login tests unmodified-green).
- **Batch 3 — Integration + records** (tasks 3.1-3.3): user-run boot smoke checklist (system/us/patient + real login), full reactor green, coordination doc adaptation entry + acceptance ticks + Status → DONE.

## Test Obligations

- **Behaviors requiring failing-test-first**: token-only boot without any `UserDetailsService` bean — `lumen-us` (1.1) and `lumen-patient` (1.2) context-load tests written RED before the framework rework.
- **Required edge cases**: provider absent → skip BOTH provider and encoder wiring (no dead encoder pairing); provider present → call chain identical to today.
- **Regression-sensitive areas**: system login flow (tests unmodified); NoOp encoder pairing (incident c214bd1); JWT-claims-only `Authentication` on token-only services.

## Execution Mode

- **Mode**: `Batch Inline`
- **Selection rationale**: 3 batches / 7 tracked tasks, single stack (lumen-sev reactor), implementation edits have no cross-module ordering (SecurityConfig rework and placeholder deletions are independent; only verification couples them), risk surface fully ruled in the coordination doc — SDD orchestration disproportionate for a ≤4-file change.

## Verification Dimensions

| Dimension | Status | Findings |
|:--|:--|:--|
| Completeness | Pending | - |
| Correctness | Pending | - |
| Coherence | Pending | - |

**Overall**: Pending

## Review Gates

- **Mandatory review points**: DP-3 user approval of this contract (no implementation before it); user-confirmed boot-smoke checklist (task 3.1).
- **Blocking categories**: OPS-line edit landing without the adaptation-list record (task 3.3 cannot be skipped); system login tests modified to force green.

## Escalation Rules

- **When to rewind to proposing**: new scope appears; key design assumption wrong; interfaces change materially
- **When NOT to continue**: contract intent lock no longer matches proposal scope
