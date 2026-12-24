# Batch 1 Report — us-worklist-web (backend V58 menu seed)

Status: DONE. Tasks 1.1-1.2 complete, TDD strict, no commit (coordinator commits per batch).

## Changed files (3, all lumen-sev scope)
- NEW `lumen-sev/lumen-us/src/main/resources/db/migration/V58__us_worklist_menu_seed.sql`
- NEW `lumen-sev/lumen-us/src/test/java/org/birdbro/lumen/us/UsWorklistMenuSeedTests.java`
- EDIT `lumen-sev/lumen-us/src/test/java/org/birdbro/lumen/us/UsMenuSeedTests.java`
  (pre-adjudicated assertion tightening only - see below)

## Migration (task 1.1)
V58 seeds the 诊断列表 C page under the EXISTING US workstation W node, statement shapes
copied 1:1 from V3__us_menu_seed.sql:
- C page: title 诊断列表, path worklist, component us/worklist/index, perms us:order:list
  (shared family, no new perm), icon NULL, sort 2. NO F children (scenario ruling).
- Section order mirrors V3 minus the F-button section: (1) C page insert, (2) grant
  carry-over (V3 section-3 shape), (3) admin auto-grant role 1 (V3 section-4 shape),
  (4) setval tails on system.menu_info + system.role_menu.
- Discipline kept: explicit `system.` qualification (us tables never qualified), W anchor
  is CONTENT ONLY (up_id 0 + type W + title 超声工作站, ids never assumed), every INSERT
  carries a NOT-EXISTS guard, comment lines carry NO semicolons (grep-verified 0 hits),
  version V58 follows the us ledger live tail V57 (out-of-order would be rejected).
- Deliberate deviation, documented in the file header: this migration's OWN C-page guard
  keys on `component = 'us/worklist/index'`, NOT perms - the perms-keyed V3 guard shape
  would see the registration page and silently no-op the whole seed. Component is a
  NON-NULL contract column for this page (the guard discipline's non-null rule).
- Carry-over uses `m.perms IN ('us:order:list')` per the brief: the JOIN brings
  registration-page holders out too - expected behavior, noted in the file comments.
- Admin grant arms: W ancestor + the NEW page anchored by component (exact-node semantic;
  the registration page's existing grant is left untouched).

## TDD evidence
- RED (new class only, before the migration existed):
  `Tests run: 3, Failures: 2, Errors: 1` - worklist page missing (expected 1 but was 0),
  admin grant missing (expected 1 but was 0), re-execution error (V58 not on classpath).
  Log: /tmp/us-worklist-batch1-red.log
- GREEN (new class only, after the migration): `Tests run: 3, Failures: 0, Errors: 0`.
  Flyway applied V58 to the shared test DB during this context boot.
  Log: /tmp/us-worklist-batch1-green.log
- Full module fallout run: `Tests run: 117, Failures: 2, Errors: 1` - all three in
  UsMenuSeedTests (the pre-adjudicated blast radius), everything else green.
  Log: /tmp/us-worklist-batch1-module1.log
- Final full module: EXIT=0, `Tests run: 117, Failures: 0, Errors: 0, Skipped: 0`
  (15 test classes). Log: /tmp/us-worklist-batch1-module2.log
  Command: `export JAVA_HOME=.../jdk-11.jdk/Contents/Home && ./mvnw -pl lumen-us -am test -q`

## New test class (task 1.2) - UsWorklistMenuSeedTests extends UsIntegrationTestBase
- `worklistPageJoinsTheUsWorkstationTree`: W anchor exactly once; exactly one C page under
  it with component us/worklist/index (title/path/perms/sort asserted); zero F children.
- `adminRoleHoldsTheWorklistPageAndTheAncestor`: role 1 holds the worklist page + W.
- `reExecutionIsARowCountNoOp` (own @Test): re-executes every split V58 statement via
  plain JDBC, before/after yardstick equality (page rows, us-family menu rows, admin
  page grants, us-family admin grants) - the UsMenuSeedTests technique.
- All assertions key on CONTENT (component/title/path), never ids.

## Existing-test tightening points (pre-adjudicated category only; nothing relaxed/removed)
V58 puts the shared perm us:order:list on a second C page; three UsMenuSeedTests queries
keyed on that perm alone:
1. `registrationPageJoinsTheUsWorkstationTree` (the brief's named case): page filter
   `perms = 'us:order:list'` -> `component = 'us/registration/index'`; original intent
   (登记 page exactly once, content-anchored) preserved; V58 background commented.
2. `buttonFamilyRidesThePage` (failed with SQL error "more than one row returned by a
   subquery used as an expression"): the F-button parent scalar subquery re-anchored to
   `component = 'us/registration/index'` - the F buttons hang under the 登记 page.
3. `adminRoleHoldsEverySeededNode` (expected 1 but was 2): the us:order:list count gained
   `AND m.component = 'us/registration/index'`; the three F-perm counts and the W-ancestor
   assertion unchanged.
Untouched and still green: `buttonHoldersAlwaysHoldTheWorkstationAncestor` (V58 carry-over
keeps the invariant at 0 broken) and UsMenuSeedTests' own `reExecutionIsARowCountNoOp`
(V3's guards degrade to no-ops once the worklist page exists; the zero-row INSERT...SELECT
never evaluates its target-list scalar subquery).

## Notes
- Shared test DB reachable throughout; no environment failures. V58 is applied to the
  shared test database (one-way, per the never-rewrite-applied-migrations ruling).
- lumen-web untouched (batches 2-3 scope). No other stack or spec files touched.
