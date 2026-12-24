# Tasks

## 1. Red tests — token-only boot without a credentials provider (TDD)

- [x] 1.1 `lumen-us`: add a `@SpringBootTest` context-load test asserting the context boots AND zero `UserDetailsService` beans are registered (`getBeanNamesForType` empty). Today `UsUserDetailsService` is present → test goes RED on the bean-count assertion. Verify: test fails with the placeholder bean present.
- [x] 1.2 `lumen-patient`: mirror 1.1 for `PatientUserDetailsService` (reuse `lumen-us`'s harness shape; create a minimal one if the module has no test base). Verify: test RED the same way.

## 2. Framework rework + placeholder deletion (green)

- [x] 2.1 `framework/config/SecurityConfig.java`: field `userDetailsService` → `ObjectProvider<UserDetailsService>`; in `configure(AuthenticationManagerBuilder)` wire provider + NoOp encoder only when `getIfAvailable() != null`. `authenticationManagerBean()` unchanged. Verify: module compiles; system login-flow tests pass UNMODIFIED.
- [x] 2.2 Delete `lumen-us/.../security/UsUserDetailsService.java` and `lumen-patient/.../security/PatientUserDetailsService.java`. Verify: full-repo grep `implements UserDetailsService` returns only `system/manage/service/impl/UserDetailsServiceImpl`; tests 1.1 + 1.2 turn GREEN.

## 3. Integration verification + records

- [x] 3.1 Boot smoke (user-run checklist per the backend-build ruling): `lumen-system`, `lumen-us`, `lumen-patient` contexts load; system login via real backend succeeds. Verify: numbered checklist confirmed by user.
- [x] 3.2 Full reactor green: `cd lumen-sev && export JAVA_HOME=…/jdk-11.jdk/Contents/Home && ./mvnw test -q` (run protocol per session ruling — user IDEA or approved mvnw run). Verify: exit 0, zero failures.
- [x] 3.3 Records: add the ADDITIVE-FIRST exception to the coordination doc's adaptation list (`openspec/coordination/security-config-optional-userdetails.md`), tick its Acceptance boxes, set Status → DONE. Verify: doc updated.

## Workflow follow-up

- `/opsx:verify` for the three-layer verification (writes verify.md).
- Archive per the batch rules after overall verify = PASS.
