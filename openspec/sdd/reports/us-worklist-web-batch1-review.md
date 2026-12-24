# Batch 1 Review — us-worklist-web (backend V58 menu seed)

Reviewer: code-reviewer agent, 2026-12-01. Working-tree review (nothing committed).
Scope: `lumen-sev/lumen-us/src/main/resources/db/migration/V58__us_worklist_menu_seed.sql`
(NEW), `UsWorklistMenuSeedTests.java` (NEW), `UsMenuSeedTests.java` (EDIT), vs the
us-station delta scenario + batch1 brief + V3 precedent.

## Verdict

Spec compliance: Compliant. APPROVED — no blockers, no importants, 2 minors.

## Part 1: Spec compliance — verified point by point

- C page 诊断列表: component `us/worklist/index`, path `worklist`, perms `us:order:list`,
  sort 2, icon NULL (V58:46); NO F section (V3's section 2 absent). All match the delta.
- Section order mirrors V3 minus F: C insert (43) → W carry-over (57) → admin auto-grant
  (77) → setval tails (87-90). Guards: every INSERT carries EXISTS/NOT-EXISTS; W anchored
  by CONTENT ONLY (up_id 0 + type W + title 超声工作站 + deleted=0); ids never assumed.
- Explicit `system.` qualification on every system table (no us tables in this migration);
  setval tails byte-identical to V3's.
- Comment discipline: 43 comment lines, grep-verified 0 contain `;`, no trailing inline
  comments either. Version V58: src ledger tail confirmed V56/V57 → V58 next.
- Deviation (component-keyed C-page guard) — reasoning HOLDS, and is in fact required:
  V3's `NOT EXISTS (... type='C' AND perms='us:order:list')` would match the already-seeded
  registration page and silently no-op the whole V58 insert. Component is the page's unique
  contract key, set on every C-page insert (the guard's non-null rule). Documented in the
  file header (V58:24-29) and pre-adjudicated in the brief.
- UsMenuSeedTests tightening: exactly the three adjudicated hunks (diff-verified), nothing
  relaxed or deleted. All three re-anchor perms→component with original intent preserved
  (expected values stay 1, content-anchored); F-perm arms, W-ancestor assertion, the two
  re-execution/broken-chain tests untouched. V58-foreground comments present at each site.

## Part 2: Quality

- Statement shapes 1:1 vs V3 (verified line by line); deviations limited to the adjudicated
  component key + the `perms IN ('us:order:list')` carry-over list the brief prescribed.
- Test assertions key on CONTENT (W anchor, component/title/path), never ids; sort asserted
  via Number cast (type-robust). F-children scalar subquery used only after the page count
  is asserted = safe.
- Admin-grant W arm carries no `deleted=0` filter — inherited verbatim from V3 (shape
  fidelity). Soft-deleted W would receive a stale grant; inherited, not introduced, no
  action this batch (fixing would break the 1:1 shape rule).

## Part 3: Tests

- TDD evidence verified against the logs (not just the report):
  - RED 11:25: `Tests run: 3, Failures: 2, Errors: 1` — page missing + admin grant missing
    (expected 1 was 0) + UncheckedIOException (V58 not on classpath). Matches report.
  - GREEN 11:26: Flyway "Migrating schema us to version 58 - us worklist menu seed" /
    "now at version v58", 0 errors. (Quiet mode hides the summary; 3/0 entailed by RED +
    final aggregate.) V58 confirmed applied to the shared test DB.
  - module1 11:27: 117 run, 2F+1E, all in UsMenuSeedTests, failure modes exactly as
    narrated — including `buttonFamilyRidesThePage`, whose `DuplicateKeyException` is
    Spring's translation of PG SQLSTATE 21000 "more than one row returned by a subquery"
    (root cause matches the report's wording).
  - module2 11:28: surefire-reports on disk aggregate 15 classes / 117 tests / 0 failures /
    0 errors; the only `[ERROR]` lines are the JDK 11 illegal-reflective-access banner.
    Exit 0 consistent.
- Real DB state: tests run on the shared team test server via `UsIntegrationTestBase`
  (real PostgreSQL, Flyway-applied ledger, plain-JDBC re-execution); no mocks anywhere in
  the seed-test path (the base's @MockBean Feign seams are unrelated to menu rows).

## Issues

1. MINOR — `UsWorklistMenuSeedTests.java:44`: `PAGE_COMPONENT` is declared but never used;
   the queries/assertions inline the literal `'us/worklist/index'`. Use the constant or
   drop it (polish; compiles and passes as-is).
2. MINOR — process note for the coordinator, not this batch's code: the working tree holds
   untracked `.bak` files (`lumen-sev/.env-test.local.remote.bak` + three
   `application-dev.yml.remote.bak`); the env-file copy is NOT gitignored, so a blanket
   `git add -A` would stage credentials. Path-scoped commits (the standing ruling) must
   exclude them.

Accepted trade-off (no action): `migrationStatements`/`openMigrationConnection` are
verbatim copies of UsMenuSeedTests' helpers (~35 lines) — required by the brief's no-touch
constraint on existing files; consolidate into the base in a future batch if one opens
those files anyway.
