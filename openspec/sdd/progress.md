# SDD Progress Ledger

## Change: us-template-body-expand-sev
## Execution Mode: SDD
## Started: 2026-12-21
## Base: 830b7a7 (branch: dev-US)

### Batch 1: body anchor column + validation + console echo (tasks 1.1–2.1)
- Status: Complete + Approved (commit 86f4fa3)
- Review: Approved — V71 FK/replay guard, content-free A0400 guard before any write, full-replace unbind semantics, echo + isMissingNode assertions verified; 7 API methods map the delta scenarios 1:1; file set exactly the brief's 7 files
- Follow-up registered: `SettingIntegrationTestBase` sweep deletes exam_body (~line 340) BEFORE rep_temp (~349) — a stranded anchored row after a hard JVM kill would FK-fail later sweeps; fix rides batch 2 (move the rep_temp delete above exam_body)
- Notes: tree omits bodyId/bodyName keys on template rows (isMissingNode asserted); page rows serialize keys-as-null (flag=1-only today) — the web batch must treat absent == null; soft-deleted bound body → bodyName null (no-data-no-display)

### Batch 2: internal expand-keys + permit pin + Feign + sweep fix (tasks 3.1–3.3)
- Status: Complete + Approved (commit 288febb)
- Review: Approved — both walks cycle-guarded, degrade content-free everywhere, additive-only interfaces, permit yml +2 lines with the pin asserting the exact new path, sweep fix a byte-identical re-order; fallback contract test pins the degraded empty-list form for batch 3
- Follow-up from batch 1 resolved: `SettingIntegrationTestBase` now deletes rep_temp before exam_body
- Notes (Minors, no action): per-item fresh walked set re-reads shared bodies (bounded, real order sizes); empty `?itemIds=` rides Spring's empty-string→empty-list conversion (implementer flagged for verify)

### Batch 3: US expand-keys endpoint (task 4.1)
- Status: Complete + Approved (commit 95325df) — all 7/7 tasks done, pending user IDEA test run
- Review: Approved — both delta scenarios end-to-end; degrade faces (unknown order / empty items / fallback / failed envelope / transport throw) all answer 200+empty with `verify(never())` pins on the two no-Feign faces; perm gate exactly the sibling reads'; path ambiguity ruled clear; batch-2 Feign signature matched
- Blank-modality judgment endorsed by review: degrade-not-refuse (expand-keys' empty answer cannot mislead, unlike the tree's A0400 scope guard) — do NOT add the 4-line guard at verify
- Notes (Minors, HERO-dropped): interface javadoc recaps the D4 hit rule; unreachable orderId null ternary

### Test run (user-delegated, in-session — "测试类你去执行吧")
- Run 1: BUILD FAILURE — 2 test-code defects, implementation untouched: `RepTempBodyAnchorApiTests` read the tree BEFORE creating the unbound fixture (stale tree → MissingNode); the migration replay's `;` splitter did not strip `--` comments and V71's header carries two semicolons. lumen-us was not reached (its on-disk reports were stale 12-17 files)
- Fix 27203e5 (tests only). V71 left byte-identical: already applied to the test DB, an edit would break the Flyway checksum. Known harmless inaccuracy: V71's own comment claims its comment lines carry no semicolons
- Run 2: BUILD SUCCESS — 46/46 fresh (system: 7 + 7 + 2 + 1; us: 8 + 21), exit 0

### Web batch: Batch Inline in-context (tasks 1.1–4.1)
- Status: Complete — 4/4 tasks; vitest RED→GREEN per task (client 4/4, helper 5/5, panel 6/6, page 89/89, console 49/49); pnpm build green
- Self-review correction en route: the no-hit fallback originally expanded top-level + child folders — corrected to TOP-LEVEL ONLY per the ruling wording (顶层各展开一层); design.md + contract D1 updated and the contract hash refreshed
- Notes: the template tree is now controlled `expandedKeys` (defaultExpandAll removed — the latent mount-time no-op); the personal scope never anchors; the console 个人-scope-hiding case doubles as a regression guard
- Cascade follow-up (user ruling 2026-12-22): the drawer's flat body list was unreadable against the grouped 部位字典 — the 检查部位 select now rides a 部位分组 cascade (the exam-item drawer's pattern; delta scenario + design D3 updated, contract hash refreshed); console tests 49/49, build green

---

## Change: number-rule-modality-scope
## Execution Mode: SDD
## Started: 2026-11-20
## Base: 74d8123 (branch: dev-US)

### Batch 1: lumen-system scoped rule model + issuer resolution (tasks 1.1-1.3)
- Status: Complete + Approved (coordinator commit this batch)
- Review: Approved - zero Critical/Important; all three deviations from the literal brief load-bearing and documented in-code (mapper scoped query named `selectScopedActiveForUpdate` - MyBatis keys statements by method name, same-name overload silently ignored by MP; duplicate-active message prefix drop; single-arg SQL narrowing to `modality IS NULL`)
- Notes: review 3 Minors fixed inline (seed COUNT=3 -> per-family >=1 shared-server robustness; toggle-informational pin test; modality trim-to-null RED->GREEN); TDD 4 RED rounds -> 32/32 green (Issuer 11 / Api 16 / Seed 5) + reactor compile green

### Batch 2: contracts + kernel + US plumbing (tasks 2.1-2.3)
- Status: Complete + Approved (coordinator commit this batch)
- Review: Approved - F1 ruled in-batch root fix (ACCEPTED): pre-existing MP 3.5.3.1 collection-jsonb limitation (List<LinkedHashMap>) first exposed by the typed element access; new ExamItemRefListJsonbTypeHandler on the complete two-field set, write path untouched, HIS tests as regression RED; independently verified the latency claim (4 consumers, none pre-batch accessed elements)
- Notes: 51 tests green (core 22 / US 29) across 4 RED rounds; review 2 Minors fixed (assertion message wording; Arrays.asList fixed-size javadoc note); US passthrough zero-code-change proven by reference assignment + e2e

### Batch 3: web console page + registration form (tasks 3.1-3.2)
- Status: Complete + Approved (commit fabc64c)
- Review: Approved - all 8 targeted checks traced (''/NULL sentinel both directions pinned; A0714 verbatim via messageApi.error + drawer open on failure; edit body echo backed by the sev-side double guard; US payload row-derived, no hardcoded US; TEMP PROBE removal = debug garbage; zero foreign changes)
- Notes: 27/27 across the two touched files + pnpm build green (4 RED concrete failures); 2 review Minors: edit-save wire echo unpinned (backend double-guard, no action) + delta prose dict-name->value-token wording fixed before archive sync; user waived the sev real-machine gate 2026-11-23

### Batch 4: verify (tasks 4.1-4.2)
- Status: Complete - verify.md overall PASS (archive-ready)
- L1: backend reactor compile exit 0; web tsc+vite exit 0
- L2: 33/33 IMPLEMENTED (independent auditor, cross-domain evidence isolation held, full-chain cross-check coherent)
- L3: backend full reactor 449/0/0 exit 0; web full suite 462/462 exit 0 (quiet-machine rerun; two loaded-machine runs had 1 nondeterministic antd Popconfirm pollution failure each, both files isolated-green, recorded honestly in verify.md issues note)

---

## Change: init-backend-skeleton
## Execution Mode: SDD
## Started: 2026-10-29
## Base: e7d182e (branch: dev)

### Batch 1: Aggregator + lumen-bom (tasks 1.1-1.4)
- Status: Complete + Approved (commit 00cca62; review fixes commit follows)
- Commits: e7d182e..00cca62
- Review: Approved - deviations 1/2 accepted with reproduction evidence; Important-1 (dcm4che repo propagation) fixed in aggregator; Important-2 (reactor-only builds) documented
- Notes: implementer measured 1454 shared depMgmt keys, 0 version mismatch; okhttp 3.14.4-vs-3.14.9 drift avoided by adopting OPS's import order
- Notes: toolchain = lumen-sev/mvnw (wrapper 3.3.4 → Maven 3.9.9) + JDK 11 (/Library/Java/JavaVirtualMachines/jdk-11.jdk); settings.xml sanitized (aliyun mirror only, no credentials)

### Batch 2: OPS framework/common verbatim copy (tasks 2.1-2.3)
- Status: Complete + Approved (commit ab2baa7; review fixes commit follows)
- Commits: 6bd2cf6..ab2baa7
- Review: Approved - byte-faithfulness gate re-verified independently (36=36, 54=54, only recorded adaptations); Important-1 (D5 (a) scope) reconciled; Minor items deferred to B5 (settings URL modernization, dispose.properties mojake noted)
- Notes: deleted classes unreferenced in copied modules; OPS-wide consumers only in uncopied business modules

### Batch 3: lumen-auth shell (tasks 3.1-3.2)
- Status: Complete + Approved after fix (commits 6634be5 + fix eb34dd2)
- Commits: 94ca262..eb34dd2
- Review: Needs fixes -> fixed - Critical: Nacos config neutralization didn't reach bootstrap phase (12 live :8848 attempts); fixed via bootstrap.yml test-profile document, evidence 8848 grep 21->0, red reason unchanged (xss.excludes), surefire 2.95s->0.98s
- Notes: port 8081, scanBasePackages="org.birdbro"; D3 amendment recorded in coordination doc; Batch 4 red-test intelligence: token.* + xss.* properties will be the red

### Batch 4: Zero-infrastructure verification (tasks 4.1-4.3)
- Status: Complete + Approved (commit 2eecd07; review-fix commit follows)
- Commits: eb34dd2..2eecd07
- Review: Approved - gate 4 passed: context loads, zero Nacos/Redis/DB contact, L1+L3 exit 0; all 3 concerns accepted (stub quarantined / @MapperScan recorded as entry-class contract / dummy-URL datasource with explicit initial-size: 0)
- Notes: task 4.1 sequencing note recorded (observed red is the strongest available); framework/common byte-untouched

### Batch 5: Documentation and spec hygiene (tasks 5.1-5.5)
- Status: Complete (commit 8a42961) - final review in progress
- Commits: 2eecd07..8a42961
- Review: Pending (final cross-batch review)
- Notes: 4 drift items found and fixed (registry row, adaptation counts in sev CLAUDE + tasks 2.2, sev AGENTS.md resync, naming.md wording)

---

### Verify remediation (tweak round, tasks 6.1-6.4)
- Status: Complete
- Scope: 13 PARTIAL + 2 deferred-✗ scenarios resolved at the wording level; command portability (MAJOR-1), Redis default-on semantics + opt-out (MAJOR-2 rebuttal + real gap), MetaObjectConfig fill scope (data), SUCCESS("0000") note, coordination ApiEnvelope claim, offline-package risk registered; one more "three adaptations" straggler caught in design Risks.
- Gates: L1 exit 0, L3 exit 0, strict valid; root-invoked dir-build re-proven exit 0

## Summary
- Total tasks: 21 (17 impl + 4 remediation)
- Completed: 21
- Blocked: 0
- Final review: PASS (dimensions filled in contract)

---

# Frontend Change: init-web-skeleton
## Execution Mode: SDD
## Started: 2026-11-02
## Base: 33e39b5 (branch: dev)

### Batch 1-2: Scaffold + pinned toolchain + module layout (tasks 1.1-2.2)
- Status: Complete + Approved (commits 661aca6 + minor-fix 9ab1d0b)
- Commits: 33e39b5..9ab1d0b
- Review: Approved - pin table 10/10 exact (resolved==pinned), lock free of React19/AntD6/Vite8/TS7, alias positive+negative controls reproduced; 4 minors (2 fixed: *.local gitignore, tsconfig.node.json gated into build; 2 noted: pages/.gitkeep form superseded by B5, wildcard-alias equivalence - single `@/*` in both configs proven functionally identical to the five named aliases, reviewer ran positive+negative controls)
- Notes: @types trio exact-pinned; no "type":"module" so __dirname alias is valid

### Batch 3-4: API seam + unified-entry proxy (tasks 3.1-4.3)
- Status: Complete + Approved (commit 3cfacbe)
- Commits: 9ab1d0b..3cfacbe
- Review: Approved - endpoint-free seam re-proven; proxy both rungs physically reproduced (Rung B: request arrived at controlled :9999 listener); TS2322 control judged declaration-level (vacuous in variant A) - queued for first envelope-owning change
- Notes: 5173 occupied by unrelated vite - review ran 5174/strictPort

### Batch 5: Shell, theming, department routing (tasks 5.1-5.5)
- Status: Complete + Approved (commit d00617a)
- Commits: 3cfacbe..d00617a
- Review: Approved - teal HSL(185,81,29%) independently recomputed; laziness proven IN THE EMITTED BUNDLE; placeholders request-free; implementer's "pre-existing" antd-chunk claim DISPROVEN (base build 142.78kB clean, warning new in B5, benign) -> correction addendum in report
- Notes: chunkFileNames traceability + mutation-control-queued recorded in coordination doc (B6)

### Batch 6: Debt and spec hygiene (tasks 6.1-6.4)
- Status: Complete (commit 65b163a)
- Commits: d00617a..65b163a
- Review: folded into final review (Approved)
- Notes: debt entries verified live; registry flipped; B5 addendum appended

---

## Summary (frontend)
- Total tasks: 22
- Completed: 22
- Blocked: 0
- Final review: PASS (Ready for /opsx:verify)

---

# Change: auth-rbac-foundation
## Execution Mode: SDD
## Started: 2026-11-02
## Base: 00c04e1 (branch: dev)

### Preflight rulings (user, 2026-11-02)
- Unauthenticated rejection = envelope code `"203"` (copied AuthenticationEntryPointImpl
  semantic) - auth-rbac delta + tasks 3.1 + proposal re-worded; artifacts_hash refreshed
  (602c782b), strict validate exit 0
- Test-server credentials: user fills `lumen-sev/.env-test.local` themselves (gitignored;
  AUTH_TEST_* names fixed in that file)
- Test-server PG <= 14 -> Flyway 7.14.0 (Boot-managed), no version pin needed
- New-code wiring decisions under design D6's "apply 时核对" mandate:
  WebSecurityCustomizer permits `/api/v1/auth/login`; UserHeaderBridgeFilter derives
  USER-HEADER from the security context (MetaObjectConfig fills create_by); UserDetailsServiceImpl
  ships in lumen-auth; seed admin `admin`/`admin123` + must-change-password flag

### Batch 1: Test-server integration base (tasks 1.1-1.3)
- Status: In progress
- Status: Complete + Approved (commits bb2815e + green-proof fix 9da15e9; minor cleanups in follow-up)
- Review: Approved at HEAD - bb2815e carried three latent context-load blockers (Boot flyway
  check-location, Flyway 7 schemas/default-schema, RANDOM_PORT port assert) fixed by 9da15e9;
  Important-1 (report green evidence) resolved by coordinator addendum; 4 minors (2 fixed,
  docs committed at boundary, 2 test-only nits accepted)
- Notes: green run on real server PG 14.11; Flyway resolves 7.7.3 (Boot 2.5.15 managed, NOT
  7.14.0) - PG14 is WARN-only (decompile-verified), watch-item carried to Batch 5 coordination
  doc; test server credentials supplied by user in-chat and written to gitignored .env-test.local

### Batch 2: Flyway migrations + data layer (tasks 2.1-2.3)
- Status: In progress
- Status: Complete + Approved (commit c94d004; review 0 Critical/Important, 7 minors)
- Review: Approved - DDL/seed compared 1:1 vs brief, setval block verified load-bearing,
  suite independently re-run 14/14 green MVN_EXIT=0
- Notes: global gitignore *.sql (machine-level) was silently hiding migrations -> directory-
  scoped db/migration/.gitignore negation; docs/deployment/pg-init.sql was a prior casualty -
  coordinator committed it (d00fd96) with repo-level negation. Minor watch-items handed to
  Batch 3: password hash must not leak (DTO mapping), deleted=0 on permission joins;
  future explicit-id seed migrations repeat the setval tail; Flyway 7.7.3 x PG14.11 still
  WARN-only (0 ERROR lines in migrated run)

### Batch 3: Login loop (tasks 3.1-3.3)
- Status: In progress
- Status: Complete + Approved (commit fe03c96; review 10/10 PASS, 0 Critical/Important, 7 minors)
- Review: Approved - suite independently re-run 20/20; TokenService UUID-vs-JWT trap caught
  by pair-3 red/green BEFORE commit (createToken return value is the JWT; loginUser.token
  holds the Redis-key UUID); 203-not-404 red shape explained (chain precedes dispatch)
- Notes: minor handoffs to Batch 4 - A0111 service check required + DB partial-unique index
  kept (minor-6); shared BCryptPasswordEncoder bean optional polish (minor-2); to later
  work: me() enable re-check/token revoke (minor-3), servlet-level CORS if cross-origin
  SPA calls login (minor-4), A0400 validation test (minor-5)

### Batch 4: Admin CRUD (tasks 4.1-4.4)
- Status: In progress
- Status: Complete + Approved (commit b72d4de; review 10/10 PASS, 0 Critical/Important, 5 minors)
- Review: Approved - 34/34 independently re-confirmed; role-delete cascade verified as the
  only sound choice (Batch-3 perms SQL has no role join - inert bindings would keep granting);
  envelope discovery recorded (void->"204" branch; R.ofFail drops its data arg; mutations
  return data:true)
- Notes: RECORD AT ARCHIVE/VERIFY (minor-3): "authenticated administrator" enforced as
  authentication-only - authority gating deferred to DataScope/radiology change per task
  scope. Later-batch candidates: level re-derivation on unit re-parent, @NotBlank on update
  DTOs, unit-delete child guard, cycle detection, user list pagination, A0400 validation test

### Batch 5: Documentation & spec hygiene (tasks 5.1-5.3)
- Status: In progress
- Status: Complete (no reviewer dispatched - docs/config only; coordinator verified all five
  annotations + config comment against the diff; mutation control evidence TS2322 exit 2 ->
  clean exit 0; strict validate exit 0)
- Notes: coordination doc carries five new records (bigint flag CLOSED stay-Integer,
  Flyway/PG14.11 watch-item with design-gated pin path, Endpoint Documentation archive-time
  alignment, mutation control RE-RUN PASSED, authority-gating deferral); verify.config.yaml
  backend test comment states the new lumen-auth semantics (command unchanged)

## Summary (auth-rbac-foundation)
- Total tasks: 16
- Completed: 16
- Blocked: 0
- Final review: IN PROGRESS
- Final review: PASS_WITH_ISSUES (final reviewer, 2026-11-02) - three dimensions:
  Completeness PASS_WITH_ISSUES (pg-init role-isolation undemonstrable -> coordination record
  landed), Correctness PASS_WITH_ISSUES (api ID-Serialization drift -> MODIFIED delta added),
  Coherence PASS (zero scope leaks, framework/common diff EMPTY, all deferrals durable);
  pre-pivot residue scrubbed (proposal Testcontainers bullet, design Risk bullet,
  lumen-sev/CLAUDE.md Database + IDs lines); contract Verification Dimensions filled,
  Overall PASS_WITH_ISSUES - no code blockers, remaining items are deployment-time
  demonstrations queued for archive/verify
- Status: Complete; 16/16 tasks; awaiting /opsx:verify then archive decision

---

# Change: rename-auth-to-system
## Execution Mode: SDD
## Started: 2026-11-03
## Base: bc1eae8 (branch: dev)

### Preflight (2026-11-03)
- DP-3 approved; contract hash 680cce0b; guard proposing->applying PASS;
  workflow_mode: full
- Blocking item resolved: parallel-session residue (15 files: entity builder combo,
  hutool/BeanUtil adoption, explicit flyway schemas - all test-green, rulings recorded
  in CLAUDE.md) snapshotted as its own commit 9839652 BEFORE the module rename, per
  user approval (clean-tree git mv)

- Minors folded into Batch 2: (1) AUTH_SCHEMA constant/label/javadoc in bootstrap,
  (2) pre-existing class/filename mismatch AuthUnitCrudTests/AuthDepartmentTests,
  (3) frozen V3 comment stale - checksum discipline forbids edit, noted for
  spec-hygiene (no action)

### Batch 2: Endpoints + wiring + test closure (tasks 3.1-3.4, 4.1-4.5)
- Status: Complete + Approved (commit 33167c3, 24 files +1556/-26; one API-error-free run;
  146 tool uses)
- Review: Approved - 0 Critical / 0 Important / 5 Minor; suite independently re-run 50/0/0
  (real public.log_info/log_sign rows polled); sign-out test proves adaptations (7)+(8)
  end-to-end (200 envelope + type=12 row); @Log 19/19 write endpoints; handoffs 1-4 verified
- RequestContextConfig root cause deepened by review: copied SwaggerConfig @EnableWebMvc
  disables WebMvcAutoConfiguration, silently removing Boot 2.4+'s auto-configured
  RequestContextFilter - the new file restores exactly that bean (added to adaptation (8))
- Minor queue: (1) non-browser UA NPEs async pool at AsyncFactory.java:77 - sign/@Log rows
  silently dropped for scripted clients (copied-machinery defect, future recorded
  adaptation); (2) /logs pageSize uncapped; (3) login try-width double-record edge
  (theoretical); (4) DetailQuery value-vs-label kept as copied
- Parallel-session residue untouched (18 worktree paths intact; relicense f451962 noted)

### Batch 3: Test closure + swagger smoke + docs (tasks 4.1-4.2, 5.1)
- Status: Complete (Batch Inline - coordinator executed)
- Smoke: POST /api/v1/system/login 200+JWT; /v3/api-docs 23 paths all system; old path
  returns the "203" envelope (security chain precedes dispatch - contract's "404" wording
  noted imprecise, intent met); port cleaned
- Guard applying->verifying PASS; phase: verifying

---

# Change: dict-city-reference
## Execution Mode: SDD
## Started: 2026-11-04
## Base: 847790c (branch: dev)

### Preflight (2026-11-04)
- DP-3 approved; contract hash 326cebce; guard proposing->applying PASS;
  workflow_mode: SDD
- Data asset committed with the change: data/rows.sql (3751-row lineage export from
  followup.public.dict_city, 2026-11-03 snapshot; required a dir-local !*.sql negation
  mirroring the db/migration precedent - global gitignore excludes *.sql)

### Batch 1: All tasks (1.1-3.1)
- Status: Complete + Approved (commit 032221c, 17 files; review 0C/0I/3m, coordinator-
  persisted copy); verify.md PASS 3/3; ARCHIVED (2026-11-04-dict-city-reference)
- Review: Approved - seed integrity SEED_IDENTICAL (V4 tuples byte-identical to
  data/rows.sql after terminator normalization, independently diffed); read-only proven
  (2 GETs only, no write path); deviations verified sound (Long id/upId for TreeUtils
  same-key-type; DDL stays integer); independent re-run 65/0/0
- Minor queue carried: lineage-data oddities verbatim (id 820103 pinyin mojibake,
  id 712925 zip/city_code swap - V5+ revision candidates); BaseMapper inherited write
  methods (no HTTP path - spec holds)

### Batch 2: Atomic cascade (tasks 2.1-2.2, 3.1-3.3)
- Status: Implementer DONE (commit 898382c, 111 files +357/-357 all git-mv; reviewer
  dispatched)
- Module/package/entry class renamed (SystemApplication, org.birdbro.lumen.system);
  /api/v1/auth swept to /api/v1/system (9 controllers + permit-all + test URLs); 16
  dict files relocated into the five-layer layout (log write path untouched, 4 javadoc
  lines re-pinned + install protocol run); docs re-pinned (naming.md, CLAUDE.md,
  AGENTS.md mirror, verify.config.yaml, coordination port table, zh proposal); gitignore
  re-pinned + check-ignore verified
- Batch 1 handover 3/3 done (SYSTEM_SCHEMA/[system-test-bootstrap], class-name alignment,
  frozen migrations untouched)
- Gates: L1 clean compile green, L3 full suite MVN_EXIT=0 50/50; residual sweep only 4
  allowed hits (2 frozen migration comments + 2 provenance notes)
- Incident (self-corrected): first commit ff671e1 captured pre-sweep staged content -
  amended to 898382c; reviewer tasked with reflog + completeness verification

---

# Change: system-data
## Execution Mode: SDD
## Started: 2026-11-03
## Base: e00d447 (branch: dev)

### Preflight rulings (user, 2026-11-03)
- Tables land in `public` schema of the shared lumen DB (public = design-level shared
  exception to role confinement); entities UNQUALIFIED via `currentSchema=auth,public`
- No new module: dict copies ADDITIVELY into `framework/dict` (symmetry with
  `framework/log`); admin endpoints live in lumen-auth
- Sign events: login success/failure wiring IN SCOPE (logout already wired by the copied
  LogoutSuccessHandlerImpl - discovered during propose Q&A); dict_city DEFERRED to the
  lumen-patient change

### Batch 1: Migration + pg-init + framework (tasks 1.1-1.2, 2.1-2.2)
- Status: Complete + Approved (commit 88806a7; review-fix cd703cf)
- Commits: e00d447..cd703cf
- Review: Approved - 0 Critical / 1 Important / 4 Minor; suite independently re-run 41/41;
  DDL<->entity 1:1 verified (log_info 26 cols, log_sign 18); zero remaining ice. refs;
  framework untouched beyond 2 entities + 2 XMLs
- Review fix cd703cf: DictDetailServiceImpl enable filter aligned to lumen 1/0 (was OPS
  EnableConstants.TRUE=11; V3 frozen so reverse alignment not viable); red-green test
  dictDetailServiceCollectsSeededLiveDetails; full suite 42/42
- Batch 2 heads-ups: LogSignMapper.xml:40 pre-existing #{req} bug (goes LIVE once sign
  events wire - fix in batch 2, adaptation (7) scope); CatalCreate.enable is Byte
  (lumen Integer adaptation); list-by-caCode needs a NEW mapper/service method (getPage
  filters by caId); DetailQuery value-vs-label filter unpinned by spec (kept as copied)
- Environment trap recorded: `-pl lumen-auth` resolves framework from ~/.m2 - after ANY
  framework change run `./mvnw -pl lumen-bom,framework,common install -DskipTests` first
  (or run the full reactor), or test-compile fails on the stale jar
- RULING: V3 is applied to the shared test DB (checksum-frozen) - NEVER edited again,
  only V4+ appended (matches the flyway-history ruling in project memory)

### Batch 2: Endpoints + wiring + test closure (tasks 3.1-3.4, 4.1-4.5)
- Status: Complete + Approved (commit 33167c3, 24 files +1556/-26; one API-error-free run;
  146 tool uses)
- Review: Approved - 0 Critical / 0 Important / 5 Minor; suite independently re-run 50/0/0
  (real public.log_info/log_sign rows polled); sign-out test proves adaptations (7)+(8)
  end-to-end (200 envelope + type=12 row); @Log 19/19 write endpoints; handoffs 1-4 verified
- RequestContextConfig root cause deepened by review: copied SwaggerConfig @EnableWebMvc
  disables WebMvcAutoConfiguration, silently removing Boot 2.4+'s auto-configured
  RequestContextFilter - the new file restores exactly that bean (added to adaptation (8))
- Minor queue: (1) non-browser UA NPEs async pool at AsyncFactory.java:77 - sign/@Log rows
  silently dropped for scripted clients (copied-machinery defect, future recorded
  adaptation); (2) /logs pageSize uncapped; (3) login try-width double-record edge
  (theoretical); (4) DetailQuery value-vs-label kept as copied
- Parallel-session residue untouched (18 worktree paths intact; relicense f451962 noted)

---

## Change: web-foundation-auth-console
## Execution Mode: SDD
## Started: 2026-11-04
## Base: 9839652 (branch: dev)

> loop-state.yaml 单槽冲突说明:并行会话 rename-auth-to-system 正处于 verifying(10/10),
> 状态槽归它;本变更进度以本台账为准,待 rename 归档后再接管 loop-state。
> 规划完成时同步了并行更名(2026-11-03/04):模块 lumen-auth→lumen-system,端点前缀
> /api/v1/auth/**→/api/v1/system/**(proposal/specs/design/tasks/contract/zh 文档已全部对齐,
> artifacts_hash b0a081d7)。roles/list 缺口已声明(api delta),后端小变更跟进。

### Batch 5: UI Prototype (task 5.1) - COMPLETE, user-confirmed
- Status: Complete + Confirmed (user 2026-11-04, after 12 revision rounds; commit follows)
- Review: prototype delivered via frontend-design skill (subagent w/ Skill tool), then
  12 user-feedback revision rounds each anchored to OPS source facts - (1) three-region
  shell (68px rail/60px header/160px white collapsible sidebar), (2) no page-title blocks
  (compact lists), (3) sidebar renders active-L1 children: L2 dirs=group titles w/ icons,
  L3=flat text-only items, L1 never repeats; icon-only op columns; query-left tool-rows,
  (4) header user area text-left/avatar-right no caret + popover plain logout, (5)
  duotone -> (9) L3 iconless + rail 26px white + OPS fold button (24px icon bottom-right,
  40px collapsed strip w/ vertical text), (10) teal sidebar experiment REVERTED to white,
  (11) rail near-black tech blue #0B2540 (hover #12355C), (12) action primary reverted
  teal->bright blue #3178fc - final palette: single blue family (near-black shell +
  bright blue actions), red alarm-only
- Spec sync during revisions: web-design-system delta - Layout Metrics rewritten
  (three-region + menu display rules + compact lists + 10px content padding + header
  composition scenario + 26px white rail); OPS Palette Tokens -> single blue family
  (trajectory all-OPS-blue -> teal-action -> bright-blue recorded, hash 2876e72a)
- Pending follow-ups recorded: mock menu fixtures restructure to 3-level (batches 5.2-5.4
  brief), backend V2 seed menu restructure + roles/list (backend change), profile org field
- Notes: prototype HTML committed as planning artifacts; 61/61 tests green throughout

### Batch 7: Integration Verification (tasks 7.1-7.3)
- Status: Complete + Approved (report: web-foundation-b7-report.md; commit follows)
- 7.1: frozen-lockfile install + 155/155 + build green (rm -rf denied by safety gate -
  equivalent frozen-lockfile verification used; full fresh-checkout re-check optional at verify)
- 7.2: browser-level Playwright walkthrough (system Chrome channel) **10/10 PASS** -
  auth flow, three-zone metrics (68/60/160 measured), every console page scenario,
  logout + cleared storage; two script-side fixes only (dialog checkbox wait, 取 消
  auto-space), zero product-code changes
- 7.3: design-system scenarios green (unit assertions + browser metrics + fonts.css
  static offline check)
- **CHANGE IMPLEMENTATION COMPLETE: 19/19 tasks.** Next: /opsx:verify L2 -> archive
  confirmation. Backlog handed off: roles/list backend change; V2 seed menu restructure;
  MOCK LAYER REMOVED (user ruling 2026-11-05, frontend-backend-first): mock/ deleted,
  vite plugin unwired, web-app-shell delta requirement rewritten to Dev Server Serves Only
  Real Backend; real-mode preview verified against lumen-system :8081.
  REAL-DATA FINDING: the shared dev DB carries unit-test pollution (ut.dictcatal.*
  数据层往返目录 row id 2 from data-layer round-trip tests) - backend follow-up: tests
  must not pollute the dev database (transactional rollback or dedicated test schema).
profile org field; user edit/delete endpoints (if wanted); dict_catal_id_seq
  RESTART WITH 1000 (Flyway, user 2026-11-04 - mock already id 1000); mock fake-token switch;
  woff2 subsetting; dark theme

### Batch 6b: Console Pages II (tasks 6.4-6.7 roles/menus/dicts/logs)
- Status: Complete + Approved (commit follows; implemented in-session by the coordinator
  after the 6a subagent model-resolution failure - TDD kept: 28 RED (missing modules) ->
  GREEN)
- Review: self-reviewed then independently re-verified - 155/155 (3 consecutive green
  runs; one transient flake observed once and gone), build green, hex guard green,
  API smoke on 5179 clean (A0714 x2 + A0400 verbatim, full-replace echo [1,13],
  menus 3-level perms, dicts sort order, logs filters)
- Real fixes landed during the batch: ConsoleTable now forwards onRow (dicts row-select
  was dead); roles/dicts mount double-fetch killed (useRef skip-first); logs query/reset
  explicit reload (page-state no-op); **AntD Tree replaced by nested AntD Checkbox grant
  list** in the assignment dialog - Tree's key stringification + cascade conduction
  broke the full-replace contract (minimal repro recorded, decision in component comment);
  AntD two-char button auto-space assertions
- Notes: role type column shows seed value 10 (prototype checklist item, user-confirmed
  overall); roles/list still mock-served (gap endpoint - page consumes typed client, no
  change needed when backend lands)

### Batch 6a: Console Pages I (tasks 6.1-6.3 orgs/deps/users)
- Status: Complete + Approved (commit follows; two-executor relay: implementer A died of
  API quota mid-smoke, coordinator completed audit/smoke/report in-session after a
  subagent model-resolution failure - work NOT rewritten, 127/127 green at handoff)
- Review: Approved - coordinator audited coverage matrix (all brief items have tests:
  orgs 9 / deps 10 / users 11 incl. multi-root, dup-code/name keep-dialog-open,
  password reset echo, enable out-of-range restore, perms gating); API-level smoke on
  5179 clean (org CRUD, A0712/A0111 verbatim, newPassword echo); one A0400 during smoke
  was the smoke script's own field-name typo (password vs newPassword), frontend client
  matches backend DTO - not a bug; hex guard green, build green, zero new deps
- Notes: users page has NO edit/delete (backend endpoints don't exist - capability gap
  recorded for a future backend change alongside roles/list); console-shell.tsx +
  org-tree.tsx shared components documented for 6b reuse; browser-level walkthrough
  deferred to Batch 7.2

### Batch 5b: Auth Flow UI (tasks 5.2-5.4 + mock fixture restructure)
- Status: Complete + Approved (commit follows this line's next shared commit)
- Review: Approved - coordinator independently re-ran test (91/91, 11 files) + build
  (exit 0); report includes full prototype-vs-implementation visual table; mock smoke
  = HTTP-level curl + browser-level Playwright 33/33 (login -> three-zone shell ->
  groups/flat rows/selection -> fold/expand -> leaf nav -> logout -> cleared-token reload)
- Accepted deviations (all reasoned in report): avatar first char from profile.name
  (generic) vs static demo char; sidebar text #666 (token) vs OPS #6f6f6f (hex discipline
  wins); selection bg = derived colorPrimaryBg vs prototype literal #EBF2FF; login stage
  follows rev-12 tokens vs prototype's embedded pre-rev-12 values; @ant-design/icons
  5.6.1 in dependencies (production import + pnpm strict - brief said dev, implementer's
  correction is right); FoldOutlined/ExpandOutlined don't exist in 5.6.1 ->
  MenuFold/MenuUnfoldOutlined (caught by tests)
- Honest limitation: browser-level fake-token 203 unconstructible (mock /me falls back to
  seeded admin for any Bearer - b3 mock-only fallback); 203 chain evidenced at unit +
  HTTP level; optional mock switch recorded as follow-up
- Real bugs caught by tests mid-batch: wrong Result import, missing CSS var injections
  (4 of 17), icons undefined at runtime
- Menu fixture restructure: groups 13/14/15 with path null (groups never navigate),
  pages keep ids/paths/perms, seedRoleMenus [1..15]; page title kept as 日志查询 per
  confirmed prototype (brief said 操作日志 - prototype wins)

### Batch 4: Transport Client & Auth Session (tasks 4.1-4.3)
- Status: Complete + Approved (commit with review fixes)
- Review: Approved - coordinator independently re-ran test (61/61, 7 files) + build
  (exit 0 strict); client 203 semantics verified structurally (never reads
  response.status; dedicated HTTP-200-203 test) + no store imports (DI one-way);
  path->spec table audited (19 functions, all documented); concerns: test-stub bug
  fixed by implementer without touching impl (26/27 -> 27/27); ListLogsQuery as type
  alias (implicit index signature) - accepted
- Review fixes by coordinator: web-app-shell delta gains MODIFIED API Client Seam
  (entity IDs typed as JSON numbers per ID Serialization - resolves the
  entity-id.ts(string) vs api spec(number) contradiction implementer flagged);
  entity-id.ts rewritten to `EntityId = number` (stale snowflake-string doc updated);
  src/api/index.ts seam comment refreshed (seam now populated); hash 98f2d2e7
- Deferred observations: timeout/abort non-goal (additive later); login returns
  menus/perms superset vs main-spec wording (recorded, harmless); tasks 4.2 said
  login/clear, brief specified setSession/clear - brief wins (store has no HTTP)

### Batch 3: Mock Server & Seed-Parity Fixtures (task 3.1)
- Status: Complete + Approved (commit with spec-fix, see b3 feat commit)
- Review: Approved - coordinator independently re-ran test (14/14) + build (exit 0) and
  curl smoke on :5178 (login good/bad, 203 gate, /me, orgs tree, roles IPage, full-replace
  shrink 4->1 top menus + perms [] then restored, port freed). Three concerns accepted:
  (1) brief's literal url-gate conflicted with itself (auth/dicts/logs live in main specs) -
  union-gate over all openspec sources is the correct resolution, 24/24 URLs documented;
  (2) users/list is a plain List per implemented surface - api delta + web-system-console
  wording fixed by coordinator in this batch's commit (paged -> plain list; hash d2722d21);
  (3) menu placeholder paths follow frontend routes (/ultrasound//endoscopy) over V2 seed
  (/us//endo), org_dep codes stay seed-exact - noted as potential backend follow-up
- Notes: plugin 2.7.1 needs NAMED export mockDevServerPlugin (README default-import broken);
  *.mock.ts include glob only - _fixtures.ts safe as helper; per-file esbuild bundling means
  cross-file session state lives in a globalThis bucket (dev-memory only); mock-only fields
  flagged (token shape, menu ids 7-12, roles menuIds echo, arbitrary-Bearer fallback);
  login field is username (mirrors backend LoginRequest); OrbStack real backend on :80 - 
  proxy passthrough proven both variants (real 203 / ECONNREFUSED 500)

### Batch 2: Design System Foundation (tasks 2.1-2.3)
- Status: Complete + Approved (commit 766c81e, 12 files incl. 3 TTFs)
- Review: Approved - coordinator independently re-ran test (14/14) + build (exit 0,
  3 hashed MiSans in dist); hex-scan re-run with corrected globs (first run's 2 "hits"
  were the reviewer's own glob error - both files sit in the sanctioned theme/test
  exclusions); MSYH scan clean; scope exact (4 M + 5 new in lumen-web)
- Notes: TDD RED->GREEN evidence captured for tokens (9 failures on teal baseline) and
  layout (header null / sider 200px); hex guard proven to bite via canary mutation;
  TS18048 fixed by tightening type (NonNullable<ThemeConfig['token']>) - strict intact;
  App.tsx wiring corrected to full themeConfig so component tokens reach the tree;
  fonts 24MB total (8.07/8.05/7.96 MB), cmp-verified byte-identical to OPS sources

### Batch 1: Dependencies & Tooling (task 1.1)
- Status: Complete + Approved (docs commit 3244ccd; feat commit b02e5ca)
- Review: Approved - coordinator independently re-ran test (2/2) + build (exit 0);
  diff scope exactly matches brief; D3 selection: vite-plugin-mock-dev-server 2.7.1
  (peer vite >=5.0.0 covers 7.3.7), no msw fallback; all deps exact-pinned, baseline
  values untouched (pnpm key reorder only); notes: esbuild build-script warning is
  pre-existing pnpm-10 behavior (build green proves working); vitest major 5 unpinned
  in brief - peer evidence captured
- Notes: progress.md shared with parallel rename session - ledger lines for this
  change land in shared commits only when the tree is quiet

## Change: sign-log-query
## Execution Mode: SDD
## Started: 2026-11-05
## Base: d98e5b9 (branch: dev)

### Batch 1: V13 partitioned log tables (tasks 1.1-1.2)
- Status: Complete + Approved (commit b24895a; reviewer independently re-ran suite 71/71,
  live layout + checksum + scope verified). All 3 deviations proven correct: id-first per
  AuthSystemDataMigrationTests:154; flyway_schema_history delete = sanctioned repair
  (standing ruling) with convergent two-branch preamble; partitions-before-INSERT mandatory
  (empty partitioned parent rejects INSERT), Flyway 7.7.3 file-wide tx strictly safer.
  Minor (non-gating, ledger-only): setval COALESCE skips id=1 on empty table; DROP CASCADE
  in already-partitioned branch latent for future dependents; design D1 amended with the
  file-wide-tx note (artifacts hash refreshed).

### Batch 2: sign-log endpoint TDD (tasks 2.1-2.3)
- Status: Complete + Approved (d48bf29; reviewer re-ran 74/74, verified 5-file additive
  scope, strict key-absence token assertion with REAL token values seeded). Deviations
  endorsed: @JsonInclude(NON_NULL) = technically optimal D7 solution (@JsonIgnore would kill
  the copied-XML carve-out) - recorded as coordination adaptation (12); fixture-user design
  correct + hygiene exceeds reference suite.
  Important #1 (probe rows occupy menu id 17 on test DB - V14 DO NOTHING would silently
  no-op there): folded into batch 3 as task 3.2 + revive-semantics conflict clause.
  Important #2 (field injection vs reviewer's overloaded-ctor suggestion): reviewer's
  mechanism cannot compile (final field unassigned in kept 1-arg ctor) - implementer's
  rationale held; house decision recorded instead: additive DI = @Autowired field when the
  existing ctor stays byte-identical (lumen-sev/CLAUDE.md Coding Standards).
  Minor ledger-only: per-run menu-sequence consumption (stopped by 3.2 hard-delete); uid
  collision ~27.7h window (accepted trade-off, same as reference suites); colon-form javadoc
  tags mirror the sibling ILogInfoService.getPage pattern (kept).

### Batch 3: V14 menu seed + probe cleanup (tasks 3.1 + 3.2)
- Status: Complete + Approved (2f39880; reviewer verified 2-file scope, V14 verbatim tuple,
  revive deviation documented IN the migration header, cleanupMenu FK-ordered hard-delete with
  assertions untouched, live DB checks, suite 74/74 x2 on reviewer's own runs; the reviewer
  additionally live-exercised the revive branch in a ROLLED-BACK transaction - pollution ->
  V14 verbatim -> convergence -> rollback, zero trace - closing the implementer's only open
  verification gap with positive evidence). Minor ledger-only: design D8 supersession note
  added (applied); revive SET list omits `visible` - benign (default 1, nothing writes 0),
  V14 already applied so unfixable without a rewrite - recorded, accepted.
openspec/changes/sign-log-query/verify-evidence.md written (task 5.1, 8-scenario evidence
map for /opsx:verify). Guard applying->verifying PASS; phase: verifying. 12/12 tasks.

### Batch 4: web sign-in log page TDD (tasks 4.1-4.4)
- Status: Complete + Approved (afa3a50 feature + f04f29f gitignore rescue; reviewer re-ran
  167/167 + build exit 0; proved index.tsx was never tracked on ANY branch pre-rescue - real
  fresh-clone breakage fixed). 0 Critical / 0 Important. Minor ledger-only: token-absence
  runtime pin is fixture-weak (backend select-exclusion is the real guard - b2 pins it);
  global-gitignore line now removed by user authorization (backup .gitignore_global.bak-20261105);
  month filter mirrors logs page exactly (no client yyyyMM validation - by design).

### Batch 5: WHEN/THEN walkthrough (task 5.1)
- Status: Queued (verify stage)

### Archive (2026-11-05)
- Status: ARCHIVED to openspec/changes/archive/2026-11-05-sign-log-query (verify PASS 8/8;
  guard PASS; specs synced inline BEFORE the move - system-data MODIFIED System Log Tables
  + ADDED Sign Log Query Endpoint, web-system-console ADDED Sign-in Log Query; validate
  confirms ADDED headers already exist in main specs = sync proven). Slot released.
- Acceptance addendum: user-browser pass done; test-fixture log pollution swept from the
  shared DB per user order (816 log_sign + 839 log_info + 5 fixture users soft-deleted,
  V5-precedent style; suites re-pollute on every ./mvnw test run - standing cleanup left
  as an open user decision).

## Follow-up: test-fixture DB cleanup hook (user ruling 2026-11-05 #1)
- Design: run-scoped admin clone (`itadmin_<ts>`, cloned bcrypt hash + role 1) in
  AuthIntegrationTestBase + @AfterAll residue sweep (log rows by RUN_ACCOUNT exact +
  fixture family prefixes; leaked users/roles by family) - zero time-window races, zero
  prod-code changes. AuthLoginTests stays on real admin (documented ~2 rows/run residue);
  AuthAuditIdentityTests createBy==1 -> runUserId (same identity-propagation contract).
- Status: Dispatched (implementer running; brief fitup-cleanup-hook-brief.md)
- Note: Constants.APP_CODE checked - compile-time constant, config route rejected.
- Implementer DONE (commit 1dc6c37; 14 test files; 81/81 green incl. parallel session's new
  tests; itadmin/family post-run = 0). Reviewer running. Deviations under review:
  (1) @BeforeAll pre-refresh lazy retry; (2) 5 numeric-id assertion re-points beyond the
  ruled createBy==1 (DictCrud/OperationLog x2/UserAgentResilience) - reviewer vetoes any
  non-operator-identity semantics. Open residue: 147/131 live log rows (pre-hook legacy
  runs + real user activity mixed) - attribution pending reviewer query; final legacy
  sweep = user decision (hook never touches real-admin rows by design).
- Reviewer: Approved (81/81 independent run; all 5 assertion re-points verdict (a) operator
  identity - two strictly TIGHTER than old uid=1; hunk-level zero-prod verified; lazy-retry
  sound). Dispositions: Important #1 (menuperm_u_/AuthMenuManageTests leak) = handoff to
  menu-management change owner; Minor #2 crash-orphaned itadmin sweep REJECTED (adding
  "itadmin_" prefix would let concurrent-session sweeps eat an active run's rows - exact
  match stays, manual V5 sweep covers orphans); Minors #3-#5 cosmetic, no action.
- Final DB state: log_info live = 0 (131-row pre-hook test burst 17:33-17:36 swept per the
  user's standing cleanup order - titles were 100% suite CRUD); log_sign admin 152 left
  (mixed real logins + pre-hook test logins, hook guarantees no new accumulation except
  AuthLoginTests ~2/run). follow-up CLOSED.

## audit-log-unify-api (SDD, 4 batches) — Started 2026-11-10
- Preflight: contract fresh (hash ca106d78), guard proposing->applying PASS, loop-state
  phase=applying change=audit-log-unify-api mode=SDD. Branch dev (no worktree rule).
- Batch 1 (1.1-1.3 schema + LogTypes): V25 applied on the shared test PG (layout
  verified live), LogTypes + unit test green, RED evidence recorded; reactor 9
  interim failures all mapped to Batches 2/3/4 (log_sign-family tests + String-type
  write path) per the batch plan; report audit-log-unify-api-b1-report.md.
- Implementer DONE_WITH_CONCERNS (commit 26e9c40; V25 24→25 green, psql 8/8, LogTypes 4/4).
  Deviation: log_info.type held 18 real label rows → guarded CASE (five labels→codes,
  unknown→NULL) instead of the design's literal NULLIF USING; recorded in report, ledger
  disposition pending reviewer. Reactor mid-flight failures map to Batches 2/3/4 (expected)
  + 4 flaky admin-login (pass solo, shared-server contention). Reviewer dispatched.
- Reviewer: APPROVED (independent JDBC spot-checks; deviation verdict ACCEPT → ledger #2
  one-sentence addendum). Important #1: V25 section-2 idempotence header overclaims —
  re-applying the ALTER on already-integer column errors (btrim(integer)); fix = DO-block
  gate on information_schema.data_type='character varying', rides with Batch 2's commit.
  Minors: GREEN count 14 vs 13 (evidence hygiene), 1.3 RED manufactured (disclosed,
  acceptable for constants class), stale method name fourSystemTables..., FQN ResultSet.
- Batch 1 CLOSED (tasks 1.1-1.3 checked, 3/12). Deviation ACCEPTED → ledger #2 addendum
  appended to coordination doc.
- Batch 2 (2.1-2.4 write path retarget + reviewer's V25 idempotence fix): Dispatched
  (implementer running; brief audit-log-unify-api-b2-brief.md; checksum procedure =
  history-row delete + re-apply, BLOCKED if impossible).
- Implementer b2 DONE_WITH_CONCERNS: 2.1/2.3 RED (PG 570 errors exactly as briefed),
  2.2/2.4 GREEN (AuthAuditLogWriteTests 2/2), zero-touch callers compile-verified;
  V25 DO-block fix applied + history-row delete/re-apply procedure run (checksum
  1666894264→954461499, flyway-calculator MATCH). Deviation found by implementer probe:
  hutool 5.8.20 copyProperties boolean overload is ignoreCase NOT ignoreError —
  String→Integer copy THROWS on 新增 (design D3 "silent null" premise false); fix =
  CopyOptions.setIgnoreProperties("type") + codeOf override (same single-translation-
  point shape, recorded in b2 report). Reactor 147: 3F+3E all Batch 3/4 (log_sign
  queries + /sign 500 + String-type filter); String write-path breakage from b1
  RESOLVED (AuthOperationLogTests green). Report audit-log-unify-api-b2-report.md.
  tasks 4/12.
- [Wait] tasks.md checkbox total was 11 in the brief but openspec counts 12 (api) —
  verified: tasks.md has 12 checkboxes (4+4+2+2 batches); brief said 11, miscount only.
- Batch 2 implementer DONE_WITH_CONCERNS (commit 9a2ee81; 4 tasks red→green,
  AuthAuditLogWriteTests new; V25 DO-block fix + full history-row procedure checksum-
  proven). Deviation: hutool 5.8.20 copyProperties 3rd arg = ignoreCase NOT ignoreError
  — String→Integer copy THROWS on labels (D3 "silent-null" premise false); fix =
  setIgnoreProperties("type") + codeOf override (D3 shape intact). Flyway history in
  `system` schema (brief said public) — recorded. Reactor 147: 3F+3E all Batch 3/4-owned;
  b1 String write-path breakage RESOLVED. Reviewer dispatched (two deviation verdicts).
- Batch 2 reviewer: APPROVED. Deviation (a) ACCEPT — hutool premise verified 3 ways
  (bytecode + probe: "新增" throws NumberFormatException, "2" eagerly converts bypassing
  codeOf); fix behavior-preserving; DESIGN D3 WORDING AMEND required (silent-null →
  eager-convert-or-throw; copy excludes type; codeOf sole path) in design.md/coordination
  D3/LogTypes javadoc/execution contract. (b) record-only: flyway history lives in
  system schema. V25 checksums independently reproduced (954461499 MATCH, b1 blob
  1666894264 = reported pre-state). 18 label rows intact as codes + 3 sign residue.
  Minors: def-partition write edge case has NO owning task (flag for 4.2/verify);
  stale silent-null wording in 4 files; SpringUtils vs @Resource cosmetic.
- Batch 2 CLOSED (tasks 2.1-2.4 checked, 7/12). D3 wording amended in coordination +
  design + execution contract (hutool eager-convert-or-throw); contract hash refreshed
  (bad4368b). LogTypes javadoc + SpringUtils→@Resource minors ride with Batch 4 (its
  family edits those classes anyway).
- Batch 3 (3.1-3.2 query convergence): Dispatched (implementer running; brief
  audit-log-unify-api-b3-brief.md; reactor target = strictly the Batch-4 failure set).
- [TAKEOVER 2026-11-10] Batch 3 implementer hit 3 API timeouts (investigation phase
  twice on the A-code fork, ruling issued both times), no RED tests / code / commits
  produced (git diff on b3 file set = empty; only its brief exists). User ruled 接管 -
  agent stopped, parent session drives Batch 3 directly (Batch Inline mode for this
  batch). Parallel-session note: unrelated org-dep edits in the working tree (another
  session) - stage b3 files by explicit path only.
- [b3 takeover RED evidence] AuthAuditLogQueryTests RED confirmed twice:
  run 1 (plain -pl, STALE framework jar from ~/.m2 11-07 predating b2!) → 2F+2E incl.
  BadSqlGrammar; run 2 (-am, fresh classes) → 4F clean: account filter returned 33
  (endpoint ignores the param today), type filter 500 (String overload vs Integer
  column), non-integer type → 500 not A-class, /sign → 200. MyBatis param-log proves
  the b2 write path live: 修改→2(Integer), sign 11/12(Integer) + anchor→session(String).
  hutool premise re-probed from the exact classpath jar: boolean overload THROWS on
  新增 / EAGERLY converts "10" (bypassing codeOf); setIgnoreProperties("type") copy
  leaves type null both ways — b2 fix verified correct.
- [b3 takeover] GREEN: AuthAuditLogQueryTests 4/4 (unified endpoint: account matches
  BOTH families w/ Total:2, Integer type filter, A0421 for non-integer type - copied
  handler's actual MethodArgumentTypeMismatch mapping per ruling, /sign 404, session
  column absent from SELECT per MyBatis SQL log). Sweep fixed to hard-DELETE (ruling
  2026-11-07) - removeById soft-delete was wrong, replaced with marker-keyed JDBC
  DELETE (b3.audit./b3.filter. account prefix + b3-% title + 'b3 %' descr). Full
  reactor dispatched in background.
- [b3 reactor] 153 tests, 4F+3E, ALL Batch-4-owned as predicted: AuthLogQueryTests 1F
  (String type filter → A0421 now — the old test sends the old String contract),
  AuthSignLogQueryTests 3F (/sign gone + perm-gate proofs), AuthSignLogTests 2E +
  AuthUserAgentResilienceTests 1E (log_sign direct queries). NOTHING un-mapped.
  Note: reactor exit was mvn-failure (mvn <args> resume line) — the "exit code 0" in
  the notification is the background-shell wrapper's, not mvn's; verdict read from
  surefire. These 7 are exactly task 4.2's re-target list.
- Batch 3 CLOSED (tasks 3.1-3.2 checked, 9/12; commits d5d3427 + 1b4de3c checkbox).
  Contract hash e3a85940. Since subagent runs are timing out, Batch 4 review will be
  self-review + the standing L1/L3 gates (or a fresh agent if the API stabilizes).
- Batch 4 (4.1-4.3 deletion + sweep): Dispatched INLINE (parent drives; scope: delete
  log_sign code family keep common LogSign POJO; re-target AuthSignLogTests/
  AuthSignLogQueryTests/AuthUserAgentResilienceTests/AuthLogQueryTests to log_info;
  def-partition edge case pickup per b2 review Minor; full reactor green).
- [b4 progress] 4.1 done: log_sign family DELETED (5 files: Entity/Mapper.java/Mapper.xml/
  ILogSignService/LogSignServiceImpl); NEW LogSignInsertService + impl (the insert half
  survives as the AsyncFactory dependency — rename-not-gut: deleting ILogSignService
  outright would break recordForSign's getBean; ledger #4 amended accordingly). common
  LogSign POJO kept. AsyncFactory: ONLY import + getBean type + comment changed (signature
  byte-identical). LogTypes javadoc de-staled (hutool probe wording). 4.2 partial:
  AuthSignLogTests 2/2 green (log_info + title= + session IS NOT NULL),
  AuthUserAgentResilienceTests 3/3 green (log_info), AuthLogQueryTests 1/1 green
  (Integer type=1 + marker-a1 match fix — test-side bug), AuthSignLogQueryTests DELETED
  (endpoint + dual-perm scenario retired by D4; /sign-404 covered in
  AuthAuditLogQueryTests); base ROLE_NAME_PREFIXES javadoc updated (prefix list kept
  for shared-DB history purge). 4.3: full reactor running (monitor armed).
- [b4 debug #1] Full reactor FAILED with ~30 classes ALL erroring on context load:
  root cause = STALE BUILD ARTIFACT — framework/target/classes/mapper/LogSignMapper.xml
  survived the source deletion (incremental compile never cleans removed resources) and
  MyBatis's classpath*:mapper/**/*.xml scan choked on it. Fix: rm the stale target file;
  full reactor re-running. (Not a code bug — build-hygiene; a clean mvn would not hit it.)
- Batch 4 CLOSED (12/12; commits 5ac8c6e + de26178 + e97892b). Full reactor 156/156
  BUILD SUCCESS (the 3 "failures" were stale surefire reports of the deleted class).
  Phase gate applying→verifying PASS. NEXT: /opsx:verify audit-log-unify-api (L1/L3
  per verify.config), then the web change.
- [verify CLOSED 2026-11-10] audit-log-unify-api PASS: L1 ✓ / L2 15/15 / L3 155/155
  (151 lumen-system incl. the new def-partition assertion + 4 common). The PARTIAL
  closed with AuthSystemDataMigrationTests.writeIntoAnUnpartitionedYearLands... (
  179901 → log_info_def, finally-hard-delete + residue-zero). Commits da8b5d9 (first
  credential) + cae1a3a (PASS refresh). READY FOR ARCHIVE.
- [web b1+b2 CLOSED 2026-11-10] commit 1d2fa11. Client convergence (LogItem.type number
  + account filter; LogSign family types/client deleted; TS2322 RED→GREEN) + unified
  page (merged columns, dict Select 审计日志类型, em-dash cells, degrade-on-failure;
  tests 8/8) + sign.tsx//sign route/menu-paths deletion. tsc 0 + vitest 277/277 +
  build OK. SMOKE PENDING: the IDE-launched lumen-system (PID 19177) serves the OLD
  LogController (NoSuchMethod list(6-arg) on /logs 500) — user restarting in IDEA;
  smoke = real-backend 3 checks (both families visible / 审计日志 menu / dict labels).
  Redis shared-server timeouts (2×) also seen during login attempts — transient, retry
  pattern worked.
- [web smoke 2026-11-10, after user's IDEA restart (new PID 68401)] Check results:
  ①menu ✓ (审计日志 path=log upId=16 perms=system:log:list; signlog perm gone from admin)
  ②A0421 ✓ (type=abc → A0421 参数格式不匹配). ③session-column: select-exclusion works
  (SQL lacks session; all values NULL) BUT the JSON key still serializes as "session":
  null — LogInfoEntity.session lacked the @JsonInclude(NON_NULL) half of the D5 double-
  guard (the deleted LogSignEntity.token precedent had BOTH halves). FIX APPLIED:
  NON_NULL + javadoc added to the entity (framework installed via -am install).
  ④dict lookup: /dicts/items/{name} 404s — that's the STALE api-spec path; the code +
  frontend + role-type-dict archive all use /dicts/detail/items/{name} (200, 8 items
  correct). Noted as a spec-sync correction for archive. NEEDS: one more IDEA restart
  to load the NON_NULL entity; then session-key smoke re-check.
- [web smoke ROUND 2 2026-11-10] after the user's second IDEA restart (PID 72757,
  fresh framework jar w/ NON_NULL): session KEY absent from all 20 rows ✓; both
  families visible (ops 1/2/3 + sign 10×12/11×5) ✓; type=11 filter 6 hits all-11 ✓;
  /sign 404 ✓. SMOKE COMPLETE. 3.1 checked. Remaining: 3.2 user UI confirmation
  (browser pass) → verify both changes → archive both → coordination gate.
- [VERIFY CLOSED 2026-11-10] BOTH changes PASS: api (L2 15/15, L3 155/155) + web
  (L2 6/6, L3 277/277 + build; smoke 4/4 after the NON_NULL fix). Commits ebadbbd.
  web 3.2 carries an asterisk: the browser UI pass is the user's own confirmation
  (pnpm dev + 审计日志 page) — checked provisionally on the smoke evidence; flip the
  asterisk when the user confirms. NEXT: /opsx:archive both + coordination gate +
  the api-spec /dicts/items path correction at sync time.
- [ARCHIVED 2026-11-10] audit-log-unify-api → archive/2026-11-10-audit-log-unify-api
  (verify PASS gate, guard verifying→archived PASS, phase=archived). Specs synced:
  system-data 3 MODIFIED (Operation Log Recording absorbs Sign Event Recording + sign
  scenarios; System Log Tables log_sign drop; Log Query Endpoint unified) + 2 REMOVED
  gone + Shared Placement four→three tables wording; api spec /dicts/items→
  /dicts/detail/items path correction (stale role-type-dict archive wording).
  validate: system-data ✓ api ✓.
- [FEATURE COMPLETE 2026-11-10] audit-log-unify ARCHIVED both changes (commit 4c8d5a5):
  api → 2026-11-10-audit-log-unify-api, web → 2026-11-10-audit-log-unify-web. Gate
  SATISFIED. Full commit train: 26e9c40(b1) → 9a2ee81(b2) → d5d3427/1b4de3c(b3) →
  5ac8c6e/de26178/e97892b(b4) → cae1a3a(def-partition) → da8b5d9(verify api) →
  1d2fa11(web b1+b2) → 0f621f1(NON_NULL) → ebadbbd(verify web) → 4c8d5a5(archive+sync).
  Process notes: implementer subagents abandoned after repeated API timeouts (B3/B4/web
  driven directly by the parent session); two stale-surefire-report footguns recorded;
  -am stale-jar footgun recorded in b3 report.

---

# Change: patient-domain
## Execution Mode: SDD
## Started: 2026-11-17
## Base: 537c514 (branch: dev)

### Preflight (2026-11-17)
- Contract fresh (hash 697d708b), ensure-branch PASS (dev), DP-3 = explicit /opsx:apply
  invocation. workflow_mode: full, execution_mode: SDD. tasks_total corrected 18→17
  (tasks.md has 17 checkboxes; CLI count confirmed).
- Coordinator schema clarifications pinned pre-b1: (1) identity columns id_type/id_no
  live ON patient_master (partial unique index there — only reading consistent with
  merged_into in the predicate); patient_identifier carries additional numbers only.
  (2) +stamp_value varchar(16) NULL on patient_number_rule (last-issued stamp token —
  required by the ruled day-reset; stamp = format, stamp_value = state) + idx rule_type.
  (3) stamp stores a Java date pattern directly ('yyMMdd' seed) — makes "format is data"
  literal; avoids the week-year-Y trap. All landed in V1 pre-apply, no repair needed.
- Working tree carries unrelated parallel-change residue (exam-item* in
  lumen-sev/lumen-web + openspec/) — ALL batches stage by explicit path only.

### Batch 1: module scaffold + V1 ledger (tasks 1.1-1.3)
- Status: Implementer DONE (commit 25bca2f; 14 files +1009). Reviewer dispatched.
- TDD: RED0 module-absent exit 1 → RED1 context boots 3F+1E missing tables → GREEN 5/5
  exit 0 → L1 compile exit 0 (logs lumen-sev/logs/b1-*.log). Both amendments landed
  pre-V1-write. Judgment call: patient_master.name varchar(64) (user_info.name
  precedent).
- Batch 1 review: APPROVED (0 Critical / 0 Important / 1 minor carry-forward).
  Independent re-run 5/5 exit 0 on real PG; DDL verified 1:1 vs binding map incl. both
  amendments; stub rationale verified against JwtAuthenticationTokenFilter claims path.
  Minor → b3 brief amended: id_no present WITHOUT id_type must be service-rejected
  (index predicate doesn't pin id_type — NULL-distinct PG semantics). Brief's stale
  'yymmdd' seed reference superseded by amendment 2 ('yyMMdd' — do not resurrect).
- Batch 1 CLOSED (tasks 1.1-1.3 checked, 3/17).

### Batch 2: entities/mappers + issuance (tasks 2.1-2.3)
- Status: Implementer DONE (commit 2c97741; 17 files +1070). Reviewer dispatched.
- TDD: RED exit 1 (missing packages) → GREEN exit 0 → 18/18 patient tests (logs
  b2-{red1,green1,verify}.log). Shared-DB residue 0, seed rule untouched.
- Deviations under review: (a) decision 6 landed JacksonTypeHandler+autoResultMap (no
  fallback) WITH `stringtype=unspecified` added to test-base URL + dev-yml template —
  DEPLOYMENT REQUIREMENT flagged (prod JDBC URL must carry it or jsonb inserts break);
  (b) decision 7 A0715 landed additively after A0714 (coordination entry = coordinator).
- b3 brief amended pre-dispatch with b1-review carry-forward: id_no without id_type →
  service-rejected (A0410/A0400) + test added.
- Batch 2 review: APPROVED (0C/1I/3m). Independent re-run 18/18 exit 0. Dispositions:
  Important (stringtype=unspecified URL foot-gun) → coordinator RULING folded into b3
  as an amendment: PatientJsonbTypeHandler (JacksonTypeHandler subclass, setObject
  Types.OTHER — no URL flag) + payload retyped String→Map<String,Object> (REAL jsonb
  object per spec "payload of the changed archive"; double-encoding wrinkle resolved)
  + URL flag removed from test base + dev-yml.example. Burn-harness premise assert
  (isActualTransactionActive) rides b3. D1 wording amendment (REQUIRES_NEW burn)
  landed in design.md + delta spec + contract, hash refreshed. Ledger-only minors:
  untested A0400-invalid-stamp branch + stamp_value 16-char cap (widen on demand).
- Batch 2 CLOSED (tasks 2.1-2.3 checked, 6/17).

### Batch 3: archive/resolve/merge/outbox services (tasks 3.1-3.5)
- Status: Implementer DONE (commit 9624aaf; 23 files +1870/-29). Reviewer dispatched.
- TDD: 44/0/0 exit 0 (18 archive + 5 merge + 3 outbox + 13 b1/b2 incl. rewritten jsonb
  round-trip). Transient test-server outage mid-batch — implementer ran 6/6 stability
  probes then a clean re-run; coordinator probed PG+Redis UP independently.
- Amendment landed: PatientJsonbTypeHandler (Types.OTHER, no URL flag), payload
  String→Map (real jsonb object), stringtype=unspecified removed from test-base URL +
  dev-yml.example, burn-harness isActualTransactionActive premise assert.
- Deviations recorded: append signature takes Map<String,Object>; not-found/immutable
  = B0031/B0003; 3.5 shape = reflection (1 interface method, 0 custom outbox mapper
  statements); b1 seed test narrowed to config-only (serial consumption moved the
  stamp_value premise — sanctioned, test-only); hutool auto-detected the biezhi
  TinyPinyin engine (no fallback needed); space-joined pinyin → b4 brief decision 11
  pins space-stripped-lowercase normalization at generation.
- Mid-green defect found+fixed honestly: MP wrapper eager arg evaluation — null pinyin
  prefix NPE'd on name-only page queries.
- Batch 3 CLOSED pending review (tasks 3.1-3.5 checked, 11/17).
- Batch 3 review: APPROVED (0C/0I/4m+1watch). Independent re-run 44/0/0 exit 0.
  All amendment items verified with round-trip proofs (payload->>'name',
  payload->>'survivorId'). Watch → b4 amendment: oid wired from JWT principal
  (UserLogin.user.entry.oid) via ADDITIVE create(request, oid) overload — spec SHALL
  proven; principal-derived (never request-supplied). Minors 1-3 (javadoc over-claim,
  jammed imports, mixed-language detail) ride b4 in passing; minor 4 (PROVISIONAL
  crash-window sweep blind spot) ledger-only, normal runs fully covered.

### Batch 4: API/perms/menu seeds (tasks 4.1-4.4)
- Status: Implementer DONE_WITH_CONCERNS (commit 005d127; 20 files +2161/-24; 9.2h
  runtime incl. overnight server degradation). Reviewer pending 4.4.
- Landed: PatientController (archive 6 routes, authentication-only) +
  PatientNumberRuleController (4 routes, patient:rule:* gating, A0301); decision-5
  rule CRUD semantics (A0714 conflict / active-rule delete rejected A0400 / yyMMdd
  default / serial_cur untouchable); V2__patient_menu.sql cross-schema 患者配置 seed
  (V22/V32 discipline + IS DISTINCT FROM NULL-safe icon convergence, icon 'team');
  oid additive overload (amendment: principal-derived via UserLogin.user.entry.oid);
  pinyin normalization (space-stripped lowercase, decision 11); b3 minors 1-3 folded.
- Module suite 63/0/0 (API 10 / perms 5 / seed 4 + b1-b3 44) — logs/b4-verify2.log.
- 4.4 NOT complete: 6 overnight full-reactor attempts all interrupted by degraded
  shared-server I/O (jstack: surefire blocked in PG SSL socketRead0, ZERO assertion
  failures — pure I/O family). Implementer stood down on coordinator order (9.2h);
  coordinator re-running the reactor in the daytime window. Shared-DB residue 0.
- Coordinator note recorded: production must enable the new lumen_patient_role GRANT
  comment block in docs/deployment/pg-init.sql (V2 cross-schema menu writes).
- tasks 4.1-4.3 checked (14/17); 4.4 open pending the reactor run.
- 4.4 attempt 7 (coordinator, 02:25-08:36): MVN_EXIT=1 at lumen-system. 250 tests,
  229 green, 15F+6E — ALL infrastructure-derived (root chain: degraded Redis/network →
  admin login 500 → downstream 203 认证失败; RedisSystem/DataAccessResourceFailure
  errors; class times 300-3000s vs normal seconds). ZERO assertion failures anywhere;
  bom/framework/common green (no failure lines). lumen-patient SKIPPED by reactor
  (declared after lumen-system) — standing module evidence 63/0/0 (b4-verify2).
  Verdict: code clean, shared test server's Redis/network degraded overnight through
  morning. 4.4 stays open — USER ESCALATION (server is user-owned infrastructure;
  7 consecutive I/O-family attempts across 11h). No blind retry #8 until the user
  confirms the server. Reviewer dispatched with adjusted re-run protocol.
- Batch 4 review: APPROVED (0C/1I/3m). Independent re-run PASSED (not blocked):
  lumen-patient 63/0/0 exit 0 — server recovered. Important (pg-init sequence grant
  lacked UPDATE — setval would fail production first-boot mid-migration) + minors
  (update DKE backstop, principalOid dead catch, API coverage gaps) fixed
  coordinator-inline, commit a038ce9 (4 files, 64/0/0 incl. new update-path A0714
  test). BONUS spec-compliance catch beyond the review: rule create's A0714 check was
  UNCONDITIONAL — an inactive second rule could not coexist with the active one,
  contradicting the spec's "two rules exist for pat_id with one active" scenario;
  fixed to gate on request.active==1 (update's check already gated).
- 4.4 attempt 8 launched (mvn -rf :lumen-system resume; bom/framework/common already
  proven green in attempt 7; server stable again).
- 4.4 attempt 8 (08:48-08:52, -rf :lumen-system): MVN_EXIT=1, 9F+1E in 5 classes —
  but class times NORMAL (3-50s, no hangs) and ALL failures are contention artifacts:
  A0301 page-perm denials + "org id 3443 does not exist" moments after create + 500s.
  ROOT CAUSE CONFIRMED: the parallel exam-item session's lumen-system suite was running
  CONCURRENTLY (its setting/* surefire reports landed 08:56-08:57 in the shared tree's
  target/) — mutual hard-DELETE sweeps + shared target-dir compilation. DB probe
  post-run: admin grants intact (role1 = all 72 live menus incl. 4 patient rows),
  zero residue. Window-clear monitor armed (180s quiescence + no maven procs, 40min
  cap); attempt 9 will be a FULL CLEAN reactor (concurrent overlap may have left
  stale-target contamination; clean removes it).
- 4.4 attempt 9 (clean full build ~09:00-09:07): MVN_EXIT=1, 6F in 5 classes (same
  contention shapes: 500-on-fixture / A0301 / A0201). ROOT CAUSE AGAIN CONCURRENT:
  pgrep caught ANOTHER full ./mvnw test started 09:04:32 ON THE SAME TREE (stdout
  /tmp/verify-backend-test3.log, "backend run3" signature = the parallel exam-item
  session's verify attempt 3), overlapping my clean run; its surefirebooter still
  alive. Attempt 9 failures = contention artifacts; NO clean uncontended window has
  existed all morning. Monitor v2 armed (240s quiescence); attempt 10 after. USER
  asked to hold the other session's verify runs for ~15 min (two sessions + one tree
  + one shared DB = guaranteed mutual poisoning; the known parallel-session collision
  class from memory).
- 4.4 attempt 10 (09:07-09:21, FULL CLEAN reactor, uncontended window after monitor-v2
  quiescence + tree-drift check): **MVN_EXIT=0 — GREEN**. Counts: common 4/0/0,
  lumen-system 249/0/0, lumen-patient 64/0/0 = 317/0/0 (framework: no tests). Logs
  b44-full-run4.log. Task 4.4 CLOSED. Backend implementation COMPLETE: 15/17 —
  remaining 5.1/5.2 are the frontend page, GATED on user backend verification.
  Night's full picture for the ledger: 10 full-reactor attempts (6 overnight I/O
  degradation with jstack evidence, 2 concurrent-session contention events with
  pgrep/live evidence, 1 clean PASS), zero genuine assertion failures at any point;
  the two contention events (attempt 8 with the exam-item suite, attempt 9 with its
  verify run3) were root-caused live via pgrep + DB probes (admin grant chain intact,
  zero residue) — window-clear monitoring + clean builds resolved it without a single
  blind retry.

### Batch 5: 号码规则 console page (tasks 5.1-5.2)
- Status: Complete (commit 1ec175d; 6 files +681). Backend gate satisfied by user
  (2026-11-18: booted both services, menu seed visible; user chose 直接开始任务 5).
- Prototype: frontend-design skill → prototype-number-rule.html (3 demo states),
  11/11 DOM checks; ONE real bug found by the user (样式乱) — root-caused via
  headless-Chrome rect probes: grid auto-placement let the fully-auto sidebar steal
  row1-col2, pushing the explicit-column header to row2 and content to a 68px col1
  row3. Fixed with explicit placement for ALL four shell regions; maskClosable=false
  ruling honored. USER CONFIRMED visuals.
- Implementation: self-contained src/api/patient.ts (types+client — parallel-session
  isolation on shared types.ts, documented in-file); page per confirmed prototype
  (ruleType code→影像号 label map with raw-code fallback; serial zero-padded 当前流水;
  serial-length bounds via FORM RULE only — an InputNumber min/max prop clamps typed
  values on blur and the field error could never surface); menu-paths + router lazy
  route (patient/number-rule/index → /patient/number-rules); vite /api/v1/patient
  proxy (must precede /api/v1; VITE_PATIENT_ENTRY_URL override, default 8082).
- TDD: RED (module missing) → 9 tests green after two honest test-side fixes
  (row-scoped 影像号 tag assertions; clear-before-type on the defaulted serial input).
- Full suite: 3 runs — A failed menus-page, B failed exam-body (both PRE-EXISTING
  files, stochastic multiple-tooltip isolation noise; exam-body = parallel-session
  WIP territory), C = 33 files / 392 tests ALL GREEN. Build exit 0 (2.08s).
- ALL 17/17 TASKS COMPLETE. Next: /opsx:verify patient-domain.

---

## Change: rep-template-structured-content
## Execution Mode: SDD
## Started: 2026-11-18
## Base: 389d481 (branch: dev)

### Batch 1: 后端迁移+数据模型 (tasks 1.1-1.4)
- Status: Complete + Approved (commit a62da9a)
- Commits: 389d481..a62da9a (11 files)
- Review: APPROVED - 0 Critical/0 Important/3 Minor; M1(update-with-content jsonb 写无测试)+M3(拒绝用例仅 POST、缺 impression=null 往返)并入 Batch 2;M2(SettingSchemaSeedTests.TEMP_COLUMNS 补 content)留 Batch 4 协调项(文件在他会话脏集)
- Notes: V38 属另一在途会话(exam-method remark);本批迁移从 V39 起。jsonb handler 先例 = patient-domain PatientJsonbTypeHandler(Types.OTHER)

### Batch 2: API 契约面测试补全 (tasks 2.1-2.2)
- Status: Complete + Approved (commit 8e8b222, 仅测试文件)
- Commits: a62da9a..8e8b222
- Review: APPROVED - 0/0/0, 专检 6/6;scope note: 空 sections 的 update 路径用例按 brief 未单列(骑 @Valid 级联),4.2 知悉即可
- Notes: M1/M3 全吸收(jsonb_typeof DB 级断言/PUT 拒绝×5/impression:null 往返/measures:[] 往返);2.2 结论 = 复用 A0400,errors spec 无 delta
- Notes: 吸收 Batch 1 review M1(update 往返)/M3(update 拒绝+impression=null 往返);M2 留 Batch 4

### Batch 3: 前端双形态模板表单 (tasks 3.1-3.6)
- Status: Complete + Approved (commit a45ebdc + Minor1 修复 77a72bc)
- Commits: 8e8b222..a45ebdc (4 files; 含本会话先前未提交的 typed-drawer 基线) + e17ec93 弃(污染,soft-reset)→ 77a72bc 重提
- Review: APPROVED - 0/0/2;Minor1(measures:null 崩溃路径)已修((s.measures ?? []) 边界归一);Minor2(索引 key 折叠卡片删行外观错位)定级外观留档不修
- Notes: orchestrator 提交时也踩过并行会话暂存 rename 坑(e17ec93 含 RM),soft-reset + pathspec 重提净化为 77a72bc;并行会话暂存态已复原
- Notes: brief 备好于 briefs/batch3-web.md;15 存量用例为回归底线;vitest seam 不依赖后端运行时

### Batch 4: 验证与收尾 (tasks 4.1-4.2)
- Status: Complete (orchestrator in-context; verify.md 落盘 overall=PASS)
- Commits: 77a72bc (Minor1 修复)
- Review: final attribution 完成 — 全量首跑 manage 登录 500 = 共享服务器瞬时态(重跑恢复);SettingSchemaSeedTests 14→15 = M2 延后炸账(已修,TEMP_COLUMNS 补 content,落在他会话脏集文件未单独提交);AuthLogQuery NoSuchMethodError = orchestrator 重跑漏 -am 陈旧 jar(命令修正即绿)
- Notes: verify.md 归因注记齐全;M2 未提交行的合流责任已写明(他会话 exam-method 提交或本 change 补 1 行)

---

## Change: rep-temp-scope-perms
## Execution Mode: SDD
## Started: 2026-11-19
## Base: 872ddce (branch: dev)

### Batch 1: 后端 V42 种子+族守卫 (tasks 1.1-1.4)
- Status: Complete + Approved (commit 9e18f6c, 6 文件 pathspec 限定)
- Commits: 872ddce..9e18f6c
- Review: 通过 - 0/0/3(M1 两个 D5 格子未锁→验证轮补;M2 dualFamily RED 为 canary 形态证据仍真;M3 简报四端点笔误已在工件侧修正);8/8 门过(提交纯净性含 tasks.md 夹带检查)
- Notes: DONE_WITH_CONCERNS 已消化——V41 中途被并行 number_rule 会话占用 → 顺延 V42(工件已回写,含「三个写端点」计数笔误修正);V42 history 行删除重放一次符合 never-rewrite 裁决;RED 6F+1E/13 → GREEN 20/20;全量 -am 回归绿(manage 竞态另行 68/68 隔离复验)

### Batch 2: 前端 Segmented 键控 (tasks 2.1-2.3)
- Status: Complete + Approved (commit 43ef5f6, 2 文件)
- Commits: 872ddce..43ef5f6
- Review: PASS - 0/0/2(M1 RED 日志被覆盖但 reviewer 独立复验 30/30+tsc 0;M2 every() 时序加固建议,不改)
- Notes: 并行会话暂存 rename 已自行提交(388b3a1),本批零 foreign 消耗

### 事故记录(2026-11-19):批次 1 implementer 将整份台账快照误写进 rep-temp-scope-perms/tasks.md(968 行)并以其陈旧快照覆写 progress.md(冲掉批次 2 Approved 态)——tasks.md 已由 orchestrator 重建,progress.md 批准态已恢复;规则已立:sdd/progress.md 与各 change tasks.md 为 orchestrator 专责,implementer 只写自己的 reports/ 报告文件

### Batch 3: 验证与收尾 (tasks 3.1-3.2)
- Status: Complete (orchestrator in-context; verify.md overall=PASS)
- Commits: 0b4e382 (D5 补格)
- Notes: 后端全量 manage 瞬时态归因(隔离 68/68 链);web 首跑 414/416 两外部失败 = 并行会话 WIP(隔离 26/26),其落地后全量 418/418 绿 + 最终树 L1 exit 0;verify.md 19 场景对照逐行挂证据

---

## Change: us-station-registration-sev
## Execution Mode: SDD
## Started: 2026-11-20
## Base: b562573 (branch: dev)

### Batch 1: module scaffold + ledger (tasks 1.1-1.3)
- Status: Complete + Approved (commit 3f2c8d0; review-fix commit follows)
- Review: Approved — vendored DDL 独立复diff 空、kernel/patient/system/api 零改动行、V3 CONTENT 锚定对 V22 实种子核验、16 测试全为共享库真 JDBC 断言（无 mock）；3 concern 全 ACCEPT（nginx/compose 顺延已录 D1 修正案、PK 无物理 FK 合 house、勾选循环管理）
- Fixes: 3 Minor 注释措辞（分号字符回归 D2 声明）已修
- Notes: V1 重放测试用抛置 schema finally 硬删；V3 重放为活 schema 行数 no-op 证明；loop-state tasks_done 3/8（verify 任务不计 total）

### Batch 2: patient internal surface + contract (tasks 2.1-2.2)
- Status: Complete + Approved (commit 2377148; static review — 并行会话占用共享库窗口,核验为代码+测试机制+diff 取证)
- Review: Approved — lumen-api 严格 add-only(0 改 6 增)/内钥 fail-closed(401 先于 service 层+零行副作用断言)/复合端点纯组合+REQUIRES_NEW 竞态绕行 sound(23505 落点=竞胜提交,重读必见胜者)/append-only 反射钉原样/DTO 与实体解耦
- Minor(不阻塞): A0715 竞态测试 3s sleep 在慢库下可能假阴(verify 窗口注意);delivery limit 无上界(仅持钥消费者可达,v1 可接受)
- 实锤存量 bug(父会话裁决项): patient create() 索引 backstop 死代码(25P02)——公共 create 竞态 500 而非 A0715;复合端点已加法绕开,根修=改既有方法体(never-modify)留待用户裁决
- Batch-3 缺口(已入 brief): us resolve 透传需 lookup-only 语义,patient 契约 add-only 增补

### Batch 3: us adapters + registration surface (tasks 3.1-3.2)
- Status: Complete + Approved (commit 534b88d; 34 文件; us 39/39 + patient 58/58; L1 ✓)
- Review: Approved — lookup 契约纯增(+134/-0 实证)+ refusal 阶梯先于写+5 端点全 @PreAuthorize+内核零触碰(git diff 空)+ThreadLocal hook sound(registerOrder 同步同线程+finally 清理+回滚证明测试)+checksum 修复正当(文件未动 history 落后=repair 语义反面形态)
- Minor: ext 块直绑实体→deleted/createBy 可被注入(并入 B4 加固);报告行数笔误;sweep SQL 补括号(并入 B4)
- Info: spec「rule accession」措辞松——内核实际按 1028 族 token 发号,已修 spec 措辞
- 事故附记: B1 评审修复改了已应用迁移注释→共享库校验和炸→B3 实现器按 repair 语义对齐 2 行 history(教训入 flyway 记忆)

### Batch 4: snapshot poller + B3 riders (task 4.1)
- Status: Complete, review in progress (commit b28c0d5; us 49/49; L1 ✓)
- Scope landed: PatientSnapshotPoller(ack-after-success/poison 隔离/传输错不 ack/ISSUED 拒绝确定性 ack)+Rider1 ext 审计字段剥离(实锤真注入)+Rider2 sweep 语义钉(B3 评审前提不成立,括号本在)
- 上抛裁决中: MERGED 载荷仅 {survivorId,mergedId} 无档案字段——repoint ✓ 但幸存者快照刷新落空(空覆盖),reviewer 裁定 accept+debt vs 小骑手 widening

---

## Change: registration-order-status-dict-sev + -web
## Execution Mode: Batch Inline (SDD-seeded mode; in-context sequential, no subagent dispatch)
## Started: 2026-11-26
## Branch: dev-US (dirty shared workspace)

### Apply: sev (registration-order-status-dict-sev)
- Status: Complete - phase verifying (guard PASS; 9/9 tasks incl. mid-apply 2b color scope)
- TDD: state-machine tests rewritten to the six-state contract RED (missing enum constants) -> enum+EDGES GREEN; V55 dict seed test RED (empty array) -> seed GREEN; tag-carrier test RED (size 2) -> DictItemDto+projection GREEN (blank-tag normalization for the empty-string legacy rows)
- Kernel: ExamOrderStatus collapsed to six (BOOKED/BOOKING_CANCELLED removed); forward-permissive EDGES; cancel single-landing; us register endpoint removed; lumen-us notIn narrowed (4 sites); fixtures re-seeded REGISTERED/IN_EXAM
- Migrations: V55 (1031 seed, codes = catalId*100+seq 103101-103106 per user correction, tag color seeds + idempotent backfill; replayed twice via the sanctioned history-row drop) + V56 (legacy remap BOOKED->REGISTERED, BOOKING_CANCELLED->CANCELLED, IN_PROGRESS->IN_EXAM)
- Note: bare `-pl` runs resolved a stale ~/.m2 framework jar (missing the 8-arg getPage) - always `-am` from here

### Apply: web (registration-order-status-dict-web)
- Status: Complete - phase verifying (guard PASS; 6/6 tasks)
- TDD: union narrowing RED (14 tsc errors) -> fallout GREEN; resolver tests RED (hue undefined) -> bridge 103101-103106 + hue passthrough GREEN; page tests 37/37 GREEN (chips dict-ordered with data-status-hue, cancel affordance on the three live states, dict-failure bridge-fallback meter)
- Page: RAIL_HEAD_STATUSES six states, LIVE_STATES = REGISTERED/IN_EXAM/IN_DIAGNOSIS, hueChipColors token map (blue/green/amber/red/gray -> antd tokens), STATUS_LABELS retired, datenav untouched (user reworked it into a calendar Popover mid-session)

### Regression evidence
- backend: full reactor 322 tests exit 0 (1 shared-DB connection flake, isolated rerun green) pre-color; dict tests 6/6 post-color; full suite re-runs at verify
- web: vitest 521/521 (36 files) exit 0 + pnpm build exit 0 post-color

## Change: us-order-exam-room-sev (+ coordination us-order-exam-room; -web pair planned)
## Execution Mode: SDD (workspace precedent: in-context sequential, no subagent dispatch)
## Started: 2026-11-26
## Branch: dev-US (dirty shared workspace; stacks on registration-order-status-dict pair)

### Mid-apply rewind (2c): provider internal rooms family
- 发现: lumen-system 房间读是 JWT+system:room:list 门控（Feign 无 JWT 撞门）→ 回退 proposing 修订: 提供方新增 /api/v1/system/internal/org-rooms/{list,{id}}（InternalKeyInterceptor 家族, NumberIssueController 先例; console 端点不动）, Feign SystemRoomApi 复用既有 lumen.feign.system.url 键; spec/api delta ADDED "Internal Exam Room Reads"; contract 重新生成+hash 刷新

### Apply: batch 1 kernel column (tasks 1.1-1.3)
- Status: Complete (RED 编译失败 setRoomId → GREEN core aggregate 6/6)
- Kernel: ExamOrder.roomId (javadoc: nullable, surface-enforced); kernel V4 源文件 + us V57 vendor copy (V56 归 status-dict); UsSchemaMigrationTests 列序断言补 room_id (6/6)

### Apply: batch 2 provider + feign (tasks 2.1-2.5)
- Status: Complete (RED 3/3 fail → GREEN 3/3; fallback 契约 RED 包不存在 → GREEN 3/3)
- Provider: OrgRoomService.listInternalByDepartment/getInternalById + InternalRoomController + InternalRoomApiWebConfig(新 configurer, additive) + yml permit-all 两行
- 测试脚注: disableRoom fixture 参数序错位(token 位传了 body)致 203 — 修正后绿; SystemRoomApi 分裂 fallback: list→empty / detail→throw C0001 (fail-closed)
- UsApplication EnableFeignClients + SystemRoomApi; UsIntegrationTestBase @MockBean seam; lumen.us.station-dept-id 旋钮(yml 注释: 缺省=目录空+创建拒, fail closed)

### Apply: batch 3 directory endpoint (tasks 3.1-3.2)
- Status: Complete (RED UsStationProperties 不存在 → GREEN 4/4)
- StationRoomService/Impl + StationRoomController (GET /api/v1/us/rooms, us:order:create 门控)
- 教训: 端点层模拟 fallback 抛异常会漏到全局处理器变 C0001 — 生产路径降级发生在 fallback 类内部(应答而非抛出); 端点测试改为验证降级带量(空列表)穿透真实链路
- 注意: UsStationRoomsApiTests 用 ReflectionTestUtils 改单例 bean → 需恢复纪律(@BeforeEach/@AfterAll restore 307), 防共享上下文测试污染

### Apply: batch 4 create gate + view (tasks 4.1-4.3)
- Status: Complete (RED 5 fail+1 error → GREEN 6/6)
- RegistrationCreateRequest.roomId; create() 第 0 步 requireValidRoom(port resolve 之前=连患者档案都不落); newOrder() 单盖章点双分支; RegistrationOrderView.roomId/roomName + applyRoomNames(一次目录读解全页名, 悬空 id→null 名)
- 涟漪: UsRegistrationApiTests 19 体 sed 补 roomId:90307 + NOUNID/ambiguous 两处手工(保测试意图); snapshot poller 1 体; 基座默认 stub(有效房 any-id did=307 + 空目录) + station-dept-id=307 property
- 盲 sed 事故: 未转义 "examItems" 命中 Java 断言 path("examItems") 一处 → 已修复(教训: 替换须匹配转义形态)
- 全量 us 套件回归后台运行中

### Review (batches 1-4) + stacking resolution
- Verdict: **Approved** (subagent review, WHEN/THEN 六维) — Important fix landed: UsStationRoomsApiTests 补 @AfterAll 恢复 stationDeptId=307（null 变异测试的共享上下文污染，回归 10/10 绿）
- 叠放已解: registration-order-status-dict 归档 2ac1a99 显式 co-riding 携带本 change 已应用切片（SystemRoomApi + internal 房间端点 + 创建门禁 + 目录端点 + V57 + 测试涟漪修补都在该 commit 内），剩余任务随本 change 归档落地
- 上抛（他 change 归属）: rail-quick-search 切片把 RegistrationOrderPageQuery.keyword 字段插错位（注解错绑 keyword、applyTimeStart 丢查询绑定元数据）— 归该 change owner 处理

### Batch 5 (task 5.1) + the keyword hotfix (user-authorized)
- Reactor 第一次(与归档/并发编辑全程并行) 14+3 红 → 定性"并行套件互删夹具"(行消失形态: 检查单不存在/计数对半/ext 读空) 不可信
- 树落定后 reactor: core 325 + patient 58 + system 全绿; us 95 仅 1 红 = applyTimeRange — 根因实锤 rail-quick-search 切片把 keyword 字段插进 applyTimeStart 注解与字段之间(注解错绑, @DateTimeFormat 被剥)
- 用户拍板"我顺手修": 注解移回原位(keyword 保留 javadoc + placement note), UsRegistrationApiTests 34/34 绿; us 模块完整绿证重跑中

## Change: us-order-exam-room-web
## Execution Mode: Batch Inline (in-context sequential)
## Started: 2026-11-26

### Apply: all 5 batches (tasks 1.1-5.1)
- Status: Complete - phase verifying (guard PASS; 9/9 tasks)
- TDD: client RED (export missing) -> listStationRooms GREEN (no org/dep ids on the wire); room-select RED x4 (no 检查室 combobox) -> GREEN 4/4 (refusal/pre-select+roomId/switch+persist/failure band); dialog RED x3 (确定 not gated) -> GREEN 3/3 (slot AND room gate + bookingTime+roomId 组合提交 + 清除预约不连清房间); display RED x2 -> GREEN 2/2 (卡片时间行挂房间 + 宽表列'—'带)
- 涟漪: 4 个既有 describe beforeEach 统一垫 rooms seam + us-last-room 种子（提交路径全带 roomId，房间专项 describe 自己开空态）
- jsdom 事故三则（皆 memory 既知家族）: antd 关闭动画 DOM 幽灵（改 getAllByText/按钮缺席断言）; Modal 关闭不卸载内容（同名双节点 -> getAllByText）; 表头列序与数据行错位（修补脚本插错 td 位 -> 列序索引断言经表头定位）
- L3: vitest 534/534 (36 files) exit 0

## Change: us-nav-calendar-day-counts
## Execution Mode: Inline
## Completed: 2026-11-26

### Apply + verify + archive
- Status: Complete - archived (verify PASS: L1 exit 0; L2 4/4; L3 537/537 after one popconfirm-flake rerun)
- Loader: ONE pageOrders per displayed-month day (pageSize 1 + exact range bounds, total-as-count), Promise.allSettled (a failed day = no badge, never a partial-month abort), gated on datePopOpen (the rail's load cycle untouched); refetch on open/month flip
- Render: cells 26 -> 34, the count badge (fontSize 10 primary tint, count > 0 only) under the day number - the booking-dialog badge family; the selected cell reads white-on-primary
- jsdom 教训一则: rc-motion 永不完成 -> 弹层关闭不留痕(节点恒带 visible band), 断言行为不断动画(点日跳轨 + onClick 里 setDatePopOpen(false) 即契约); 跨用例弹层幽灵取 last-match 亦不可靠, 一并弃断言

## Change: patient-identity-card-projection
## Execution Mode: Inline
## Started: 2026-11-26

### Apply: task 1 (TDD)
- Status: task 1 complete (RED cardNo 缺失断言 -> GREEN 10/10)
- 根因链: 档案卡号存 patient_identifier(id_type 'card') 而身份投影只读 PatientMaster -> PatientIdentityResponse 结构性无 cardNo -> web 回填映射(:522)与类型(:180)早已预留却永远拿到 null
- Fix: Feign DTO +cardNo(可空); toIdentity 注入 PatientIdentifierMapper 投影最新 live card(id desc LIMIT 1 = 当前就诊卡); 无卡投影 null
- web 零改动(us 直通层原样转发 Feign 结果; UsPatientIdentity.cardNo 已存在)
- 全量 reactor 后台运行中

## Change: patient-resolve-demographics-enrichment
## Execution Mode: Inline
## Started: 2026-11-26

### Apply: task 1 (TDD)
- Status: task 1 complete (RED sparse 档案不富集 -> GREEN 11/11 含 A0715 backstop 回归)
- 根因确认: composite 命中分支从不写回(卡片 00114 第二次提交的手机号只进订单快照, 档案 2244 恒 sparse) - 用户裁决"应该 update 患者信息"
- Fix: resolveOrRegister 的 MATCHED 分支事务内 enrichMatchedArchive: 最小合并(仅填空字段 name/gender/id_type/id_no/phone/birth_date, 永不覆盖) + absent card 追加标识行(idempotent); lookup 无副作用不动; id_no 冲突安全靠链序(被占用的 id_no 会先决命中其主档)
- 事故一则: 结构重组时 try/catch 与方法体错位(编译红) - 手工重排收口; selectCount 返回 Long 类型修正
- 全量 reactor 后台运行中

## Change: us-order-edit-sev
## Execution Mode: SDD
## Started: 2026-11-27

### Apply: batch 1 (kernel amendment, tasks 1.1-1.3, TDD)
- Status: implementer DONE (commit 7293560, 4 new files; RED 缺符号 -> GREEN 4/4, lumen-core 全模块 69/69), reviewer dispatched
- 结构: ExamOrderAmendmentService/Impl (patch-scoped SET 把 accession/patient/snapshot/status 排除在 UPDATE 外; 清约走 wrapper 显式 .set 写 NULL - null-ignoring updateById 写不进 NULL) + service/support/EntryCategoryPolicy (派生 invoked-not-copied; host 建单分支的 inline 戳不可达, 批 2 amend 路径注入同 bean)
- 平台事实一则: update_time 在本 OPS 线不随 update 走 (EntityBase 无 FieldFill.UPDATE, MetaObjectConfig 只填 update_by) - 按平台原样, 测试钉 update_by=501
- 设计修正回执: D2 overload 误判已改 caller-side 计数 .ne(id) (校验器收 caller 预算计数, dance 本在 host)
### Apply: batch 1 review
- Verdict: Approved (0 Critical / 0 Important; 5 minor 均为文档/测试补强, 批 2 吸收: policy javadoc 补 host inline 戳说明、emgFlag null->0 与 检查单不存在 两个一行测试、RED 证据未留档仅 GREEN 实证)
- 边界事实确认: host 现行语义 = NULL 分支才戳 WALK_IN(:190) / 非 NULL 分支先拒 past(:241) 再戳 PRE_REGISTERED(:264) - 与内核主规格散文 "NULL/now/past" 有历史分歧, 非本 diff 修正项
### Apply: batch 2 (us amendment surface, tasks 2.1-2.3, TDD)
- Status: implementer DONE (commit a17f0f1, 7 files +981; RED 10/10 404 形 -> GREEN 10/10; lumen-core 6/6 含批1两 minor; 邻套件 36/36+6/6), reviewer dispatched
- 共享文件纪律实锤: RegistrationOrderServiceImpl 与并行 us-order-query-extend 会话同文件共脏 -> 逐 hunk 过滤暂存(git apply --cached), 提交 blob 零外来内容, 残留 worktree diff 恰为其两 hunk 原样保留
- 结构: PUT /orders/{id} @PreAuthorize us:order:update; host dance=count(.ne(id))+validator(签名零动)+NULL bookingTime 不跑 dance; 内核 amend REQUIRED 入 host 事务; ext 1:1 全量替换+无 ext 行补插; 视图 tx 后重建
- EntryCategoryPolicy 不注入 host(内核 amend 消费之); 角落: null ext 块=行不动(规格未钉, web 恒送全块)

## Change: us-registration-wide-web
## Execution Mode: SDD
## Started: 2026-11-27
## Base: 7293560 (branch: dev-US)

### Batch 1: 查询区两层重排 (tasks 1.1-1.3)
- Status: Complete + Approved (commit: feat(us-web) two-layer band)
- Review: APPROVED - RED 4/539 -> GREEN 36 files/543; frozen lines held (Band A + compact untouched);
  roomId additive; no new glyphs
- Deviations ruled: D1 picker value DERIVES from filter fields (parallel applyRange would drift
  against the frozen shiftDate clearing) ACCEPTED load-bearing; 保存条件 kept until batch 4 (its
  removal = task 4.1 Red) ACCEPTED
- Carry-over: review Important finding -> NEW task 1.4 (meter parity: loadCounts must send the
  composed conditions; delta「Wide conditions compose」THEN clause) scheduled into Batch 2
### Apply: batch 2 review
- Verdict: Approved (0 Critical / 0 Important; 3 minor 处置: ①空 items+预约 先撞 未开通预登记=建单路径同序, web design D6 钉 UI 恒送非空 items ②null ext 块 no-op 钉进 sev/web 两 delta ③dance 双处=pending 未来合并, 不动)
### Apply: batch 3 (regression, task 3.1)
- Status: complete - ./mvnw test -q (reactor, JDK11 pinned) EXIT=0; surefire 聚合 567 tests / 0 failures / 0 errors (报告时间戳 16:23 当日新鲜); log=reports/batch3-test.log
- 7/7 tasks done. 两次批次审查均 Approved; 批1 minors 已被批2吸收, 批2 minors 已钉入工件(网页批 D6 + 两 delta null-ext no-op)
### Verify: us-order-edit-sev (2026-11-27)
- Verdict: PASS - L1 compile exit=0; L2 10/10 IMPLEMENTED (kernel 4 + us-station 6, 全场景 file:line 实证+测试对应); L3 ./mvnw test exit=0 (567/0/0, 16:39 新鲜); verify.md 已写
- Minor 两条挂账(非阻塞): null-ext no-op 无专测钉(代码+DTO javadoc 证据在); runAmendSlotDance 双处留待未来合并
- 下一步: web 批 /opsx:apply us-order-edit-web (真后端联调) -> 双栈 verify 齐后按协调文档批量归档

### Batch 2: 宽表 9 列重组 (tasks 2.1-2.3 + carry-over 1.4)
- Status: Complete + Approved after fix round 1 (commit: feat(us-web) wide-table columns)
- Review: round 1 NEEDS_FIXES (2 Important: meter parity missing accessionNo; sticky th translucent
  bleed-through) -> fix round 1 verified (arg set COMPLETE vs page query; stickyHeadStyle opaque
  composite scoped to the wide thead only) -> APPROVED
- TDD: RED 9F/542P -> GREEN 66/66 -> fix round RED 2F -> GREEN 36 files/552; tsc 0
- Deviations ruled: bookingTime||createTime anchor read accepted (string field, falsy = null/'');
  keyed-column architecture proportionate (D3 prerequisite for batch 3 drag); page-scoped <style>
  hover injection accepted (us-otable scoped, tokens only; the brief's us-ocard-hover pointer was
  phantom — prototype tr:hover was the real precedent)
- Notes: categoryTag fn removed with its sole consumer; localStorage orphan keys harmless;
  loaded-machine flake (2 unrelated files, isolated green) deferred to batch 6 full suite
### Change: us-order-edit-web
## Execution Mode: Batch Inline
## Started: 2026-11-27

### Apply (tasks 1.1-4.1, in-context TDD)
- Status: complete - commit 1efb6a4 (4 files +728/-22, 路径隔离; 并行会话 index.tsx 改动已先落库, diff 无外来 hunk)
- TDD: 每批 RED 确认 -> GREEN (client 1 + entry 4 + banner 1 + locked 1 + foot/submit 4 = 10 新测试); 事故一则: amendOrder 漏值导入 -> ReferenceError 被 void 吞掉(探针 waitFor 定位)
- 类型坑一则: token.colorCyanBg/colorCyan 不在 GlobalToken - preset 色板键为 cyan1..cyan10(无横杠); resolveDictLabel 需 gender 判空守卫
- 回归: us-registration-page 76/76 + api-clients 48/48; 全量前端套件 36 文件 562/562 绿 (SUITE_EXIT=0, log=logs/test-lumen-web.log); pnpm build exit=0

### Batch 3: 列设置拖拽排序 (tasks 3.1-3.3)
- Status: Complete + Approved (coordinator commit this batch)
- Review: APPROVED - frozen zones exactly six hunks; patient unhidable through EVERY path
  (toggle guard / reader hideable-filter / legacy branch strips 患者 / reset empty); legacy
  `patient:true` migration bug caught by tests and pinned; jsdom DnD mechanics pinned
  (lowercase bubbling events + createEvent clientY stamping, both halves asserted); net
  coverage +7 (the two retired Dropdown tests superseded)
- Deviations ruled: 8-key full-permutation order shape ACCEPTED (design.md D3 self-inconsistent;
  brief + prototype + normalizeOrder patient-pin = the intent; flip localized to normalizeOrder
  if ever revisited)
- Minors: gear-in-comment cleaned by the coordinator (prose only); normalizeOrder dedupe guard
  DECLINED per HERO scope (reviewer: not blocking, speculative)
- TDD: RED 9F/562P -> GREEN 83/83 targeted; tsc 0

### Batch 4: 我的查询 Popover 化 (tasks 4.1-4.2)
- Status: Complete + Approved (coordinator commit this batch)
- Review: APPROVED - persistence byte-identical (zero diff lines on the REST calls + auto-apply
  effect; prefetch moved into onOpenChange guarded by if(open), every open refetches); both
  deletions real (保存条件 button + searchListOpen Modal, zero dead refs); jsdom presence/behavior
  only; hunk scan clean incl. the parallel us-order-edit surfaces
- Minors (no action): report hunk-count 7 vs actual 9; applySavedSearch row aria-label consistent
  with the retired Modal pattern
- Deviation ruling: D+1 floor booking-dialog test = deterministic month-end landmine (proven on
  HEAD via stash; reproduced 2026-11-30) -> SCHEDULED as task 5.0 into batch 5 (one-assertion fix;
  otherwise the batch-6 verify gate eats a month-end red)
- TDD: RED 5F -> batch-4 green; file-scoped 85P/1F (the landmine only); tsc 0
### Verify: us-order-edit-web (2026-11-30)
- Verdict: PASS - L1 build exit=0; L2 6/6 IMPLEMENTED (全场景 web 侧 file:line 实证); L3 572/572 绿 (36 文件, 09:46 新鲜); verify.md 已写
- 外来热修 bd8a26e(用户授权): 预约弹窗日历月界时间炸弹 - 弹窗开明天月, 月末今天不在展示月, 既有测试无条件断言今天格 -> 加展示月限定; 页面行为本就正确
- 双栈 verify 齐 PASS -> 下一步按协调文档批量归档 us-order-edit-sev/-web
### Archive: us-order-edit-sev + us-order-edit-web (2026-11-30)
- Verdict: 双栈批量归档 commit 0cba5d0 (26 files, 路径隔离 add + staged 清单核对; 含 UI 权威原型 + 协调文档 + 三条 ADDED 需求同步进主规格)
- 同步: kernel +Order Amendment(4 场景) / us-station +Registration Order Amendment(6) / web-us-station +Registration Order Edit Mode(6) — 逐字并入, 无 delta 头残留
- 护士改单全链路收口: 提案->双栈实现(SDD/BatchInline)->双 verify PASS->批量归档; 后续挂账 = 患者档案修正页(患者域提案) + slot dance 双处合并(未来触碰建单路径时)

### Batch 5: icon 扫尾 + 预设标签 + D+1 floor (tasks 5.0-5.2)
- Status: Complete + Approved (coordinator commit this batch)
- Review: APPROVED - rotate via inline transition (prototype idiom, no keyframe lib); preset
  array 2-line change to the compact form; test diff pure-append (+117); zero literal glyphs in
  index.tsx incl. comments (grep exit 1); batch-1 commit-cycle jsdom pattern replicated
- Deviations ruled: 5.0 overlap via the parallel session's bd8a26e ACCEPTED (the exact
  month-gate form, meaning preserved); the scan test's document.body superset kept (stricter
  than the anchor); pnpm filter quirk noted for batch 6 (the --run passthrough runs all 36
  files/572 tests; the honest affected set = pnpm exec vitest run <file>)
- TDD: RED -> GREEN 89/89 file-scoped + tsc 0; the landmine gone (fully green)

### Batch 6: verify (tasks 6.1-6.2)
- Status: verify.md overall PASS (6.1 done; 6.2's visual half awaits the user per the house rule)
- L1: pnpm build exit 0 (2.07s); L3: full configured suite exit 0, 36 files / 575 tests, zero
  flakes (the month-end landmine stayed green via bd8a26e)
- L2: 11/11 IMPLEMENTED (coordinator audit on the SDD trail: 5 implementer batches + 5 reviewer
  verdicts + one verified fix round)
- Next: user visual pass -> tick 6.2 -> guard applying->verifying -> batch archive both changes

### Batch 7: 宽表横向滚动 + 操作列钉右 + EIS 列序 (tasks 7.1-7.3)
- Status: Complete + Approved (coordinator commit this batch)
- Review: APPROVED - the scroll CAUSE pinned (per-column min-widths + wrapper overflowX/Y
  longhands, the cssstyle shorthand caveat documented); the pin composes (th double-sticky +
  td opaque composite + left shadow; stripes/hover never bleed through the pinned cells);
  检查医生 reads the live registrarName (null = em dash, no fabricated wire value); the
  placeholders carry NO wire field; EIS order verbatim vs the spec; the 列设置 DEFAULT_ORDER
  derives from WIDE_COLUMNS (auto-sync); landed order tests strengthened (toEqual exact
  arrays, no membership weakening)
- Parallel hunks: CLEAN (the us-order-edit session's import/roValueStyle/edit-banner hunks
  zero-overlap with batch-7 territory)
- Minors (accepted): 创建时间 min-90 wraps under extreme squeeze (visual-review record);
  the pinned td rides positioned-element paint order (attribution corrected); the hover
  !important priority untestable in jsdom (cause-assertion discipline holds)
- TDD: RED 14F/80P -> GREEN 94/94 + tsc 0

### Batch 8: 宽表内编辑抽屉 (tasks 8.1-8.3, the final rework batch)
- Status: Complete + Approved (coordinator commit after the parallel-session split)
- Review: APPROVED - byte-preservation VERIFIED via whitespace-normalized diffs (banner /
  locked block / sections 2+3 / item dialog / slot dialog / saveAmend body byte-identical
  modulo editingOrder->order; gates REGISTERED-only + us:order:update intact; the prefill
  carries every row-derived fact); the drawer rulings all present; mode never flips
  (setMode('compact') 0 occurrences); state isolation tested
- Minors (no action): the create-lookup wipes dropped from openEdit (documented D9 delta);
  the surface refetches slot options per mount (one extra mocked GET); the commit-coupling
  note resolved by coordinating the parallel session first (16977bf + 36bbba0 landed, then
  the path-scoped split verified: zero chip markers in the remaining diff)
- TDD: RED 10F -> GREEN 104/104 + tsc 0; the landed bench-host body test + the new
  drawer-host body test pin both hosts

### Batch 9: re-verify after the rework (tasks 6.1 done / 6.2 visual pending)
- Status: verify.md regenerated, overall PASS (14/14)
- L1: pnpm build exit 0; L3: the loaded full run 1F/589P (the KNOWN 带载抖动 family, named
  in the batch-4 review) -> the file isolated-green 104/104 -> the quiet-machine full-suite
  rerun 36 files / 590 tests exit 0 (the honest-record pattern)
- L2: 14/14 (the 11 original + the 3 amendment scenarios); the 9-column scenario's column
  list synced to the EIS evolution pre-archive (internal supersession)
- Cross-change note: the parallel session's landed commits (16977bf/36bbba0) alter the
  card-anatomy facts — THEIR spec territory, recorded in verify.md issues

### Batch 1: backend query widen (tasks 1.1–1.3) — in progress, resumed
- implementer dispatched (brief: sdd/reports/us-order-query-extend-2-batch1-brief.md); RED tests
  landed (+311 lines, 4 @Test, US3/APPLY family) then the user paused mid-RED-run for a DB switch
- agent killed mid-run; orphan fixture (us.exam_order 2319 US3-PREREG-*) hard-deleted + its ext
  row, zero US3% leftovers verified; no commit, no prod-code touch, contract hash intact
- resumed same agent: re-baseline (RED re-run on the fresh DB; NEEDS_CONTEXT if the new
  connection fails) -> GREEN -> path-scoped commit -> report
- RESUMED RUN: DONE. RED 113/6F (right reasons) -> GREEN 113/0/0 (14 classes); commit 866fd86
  (path-scoped, 3 files +442/-23, openspec/ untouched). Deviations: single-ended hisApply range
  binds one end; room-shape test folded into the UsRegistrationApiTests compose family.
  Task 1.3 stays OPEN (frontend client half; the api/spec delta half was a verified no-op —
  openspec/specs/api/spec.md carries no us query contract).
- REVIEW (batch 1): PASS-WITH-NOTES. Major = D3 cast hole (shape regex admits calendar-invalid
  dates -> ::date throws -> 500, violates "never errors"); design.md D3 hardened to the
  zero-throw round-trip shape (loose regex + lenient to_date + to_char equality), fix
  dispatched back to the implementer with 3 minor test pins (calendar-invalid pair, end-only
  range, source meter parity). Task 1.3 = batch 2's client half (the api/spec half verified
  no-op); frontend batch 2 running in parallel against the green wire shape.
### Batch 2: frontend 14-field band (tasks 2.1–2.3)
- DONE: commit 9360d00 (path-scoped 3 files); tsc 0 + 109/109; RED 9F (right reasons) -> GREEN
- notes: brief said 8 new keys, actual 9 (agent verified vs DTO — correct); serializeOrderQuery
  exported as test seam; beyond-brief = applySavedQuery shared normalization covering the
  MOUNT-time default apply + roomId in SAVED_FILTER_KEYS (arrays would silently drop from
  default searches otherwise) — reviewer ruling pending
- backend review-fix commit b6a25d8 landed (constructed-date zero-throw + 3 pins, 114/0/0);
  my to_date-lenient premise empirically WRONG on this server (to_date throws) — implementer
  proved it and replaced with (YYYY-MM-01)::date + (day-1) construction + round-trip
- residual: '0000-01-01'::date also throws (empirically probed) -> year-segment bound
  `[1-9]\d{3}` micro-fix dispatched
- year-0000 micro-fix LANDED: bbdaf64 (path-scoped 2 files +34/-22), RED fixture reproduced the
  500 then GREEN 114/0/0; year segment bounded [1-9]\d{3} — the cast family is now fully
  zero-throw (shape-bound digits only reach the arithmetic). Backend line COMPLETE: 866fd86 ->
  b6a25d8 -> bbdaf64, all review findings addressed. Awaiting batch-2 reviewer verdict.
- REVIEW (batch 2): PASS-WITH-NOTES. BLOCKER = PRE-EXISTING bug surfaced: keyword never entered
  serializeOrderQuery -> rail quick-search dead on the real wire since 9ca86f4 (11-26); seam-level
  tests masked it. Fix dispatch: keyword one-liner (RED-first wire-shape pin) + SAVED_FILTER_KEYS
  gains the 3 new TEXT keys (reportDoc/hisApplyDoctor/hisApplyDept; range pairs stay excluded per
  the applyTime* precedent) + 2 test gaps (no-placeholder scan; mount-branch array normalization).
  Rulings: 9-keys correct (brief miscounted); export seam OK; beyond-brief helper both correct
  AND necessary (old guard would drop arrays AND numeric scalars at mount).
- review-fix LANDED: 77c8ad8 (keyword one-liner + 3 text keys into SAVED_FILTER_KEYS + placeholder
  scan + mount-branch pin), tsc 0, 113/113. ALL 9 tasks' code work complete (1.3's api/spec half =
  verified no-op; client half = 9360d00). Evidence on final SHAs: backend 114/0/0 @ bbdaf64,
  frontend tsc 0 + 113/113 @ 77c8ad8 (agents' own gate runs; no ceremonial re-run per the
  2026-11-26 ruling). Proceeding to the apply->verify gate.
### Verify (us-order-query-extend-2) — L1/L2 done, L3 rerunning
- L1: backend compile exit 0; lumen-web pnpm build exit 0 (logs under the change's logs/)
- L2: 26/26 scenarios IMPLEMENTED (backend 12 + frontend 14; evidence pinned to current lines;
  the two batch reviews' semantic walks + fresh line-number anchors)
- L3 r1: frontend 2F/597P = the KNOWN popconfirm tooltip flake family (isolated 31/31 green);
  backend 326P/1F = AuthDictItemsLookupTests asserting the OLD 登记号 — attributed to the
  interleaved edc5881 rename commit (kernel token + V57 migration + 3 tests) MISSING that one
  file; our lumen-us 114 all green
- cross-change repair: fix(system) 238c1dc aligned the dict-by-id assertion to 检查号 (one line,
  provenance comment, bypass direct-change) — committed OUTSIDE the verify workflow, suites
  rerunning (r2) for the honest credential
- L3 r2: backend exit 0 (full green after 238c1dc); frontend 2F/597P again but DIFFERENT victims
  (exam-item popconfirm + the birthdate backfill ghost-residue) — four victims/three files across
  two runs, ALL isolated-green (31/31, 113/113) = the named flake family, disposition per protocol
- verify.md WRITTEN: overall PASS (backend 12/12 + frontend 14/14, L1 both PASS, the flake trail
  + the 238c1dc attribution documented). Ready for /opsx:archive (batch-archive discipline).
### ARCHIVED (2026-12-01): us-order-query-extend-2
- gate: verify PASS + guard verifying->archived PASS + phase=archived pre-move; 9/9 tasks
- sync: both deltas merged into the main specs (supersets validated 9/9 content checks, zero
  delta headers, sync comments in); archive moved to changes/archive/2026-12-01-us-order-query-extend-2
- auto-commit 1391fbd path-scoped (11 files: the archived change + the two main specs; zero
  unrelated files — WorkstationChip/us-worklist-web/.baks untouched)
- change lineage: 866fd86 b6a25d8 bbdaf64 (backend) + 9360d00 77c8ad8 (frontend) + 238c1dc (repair)

## Change: us-worklist-web
## Execution Mode: SDD
## Started: 2026-11-30
## Base: dev-US (shared dirty tree with us-order-query-extend-2 - commits path-scoped per ruling 2026-11-19)

### Batch plan (execution order = 1 -> 3 -> 2 -> 4; 3 before 2 because the
## router's lazy import needs the page file for the per-batch L1 gate)
### Batch 1: lumen-us V58 menu seed + seed test (tasks 1.1-1.2) — backend
- Status: Complete + Approved (commit: batch-1 path-scoped; review APPROVED, 2 Minors:
  unused PAGE_COMPONENT removed + test-compile exit 0; .bak files exclusion noted)
- Notes: known cross-impact pre-adjudicated in brief - UsMenuSeedTests exclusivity
  assertion re-anchors from perms to component (V58 reuses us:order:list)

### Batch 3: worklist page + page tests + console-shell `enter` verb (tasks 3.1-3.3) — web
- Status: Complete + Approved (commit 3c40473; review APPROVED after the 2c band
  realignment - grid band rides the live registration idiom post-2026-12-01 rulings;
  3 Minors resolved: extras order unified to the registration sequence + 检查项目 kept
  as the worklist-only tail extra, spec wording fixed, route tracking note -> batch 2;
  8 page cases + scoped consumers 22/22 + build exit 0)
- Notes: console-shell ACTION_ICONS gains `enter` (ArrowRightOutlined) - the one
  allowed existing-file change; scope recorded in proposal.md Impact

### Batch 2: routes + mapping + /us/diagnosis placeholder (tasks 2.1-2.2) — web
- Status: In progress (implementer dispatched 2026-12-01)

### Batch 4: full build/tests + WHEN/THEN cross-check (tasks 4.1-4.2)
- Status: Pending
### 2c rewind event (2026-12-01, batch 3 mid-flight)
- Trigger: the parallel session's landed work re-made the registration wide band
  (2026-12-01 rulings: RCP auto-fill grid minmax(380px,1fr), default six-key field row,
  restored 更多条件 toggle, IN-set multi-selects, 登记时间 owns the day default) AND
  archived us-order-query-extend-2 (wire gained createTime pair + hisApply family +
  truthful-empty report pair). The brief's morning-snapshot band idiom diverged from the
  live registration band - the user's unify-styling ruling wins.
- Resolution: spec delta + proposal + design amended (band grammar / field vocabulary /
  default口径 anchor), contract hash refreshed (c6b55cc1...), batch-3 implementer resumed
  in place with the realignment instruction. Phase stayed applying (amendment completed
  within the turn; no scope change beyond following the live idiom).

### Batch 4: full build/tests + WHEN/THEN cross-check (tasks 4.1-4.2)
- Status: Complete - 9/9 tasks, guard applying->verifying PASS (phase verifying)
- 4.1 web: build exit 0; full suite 605/608 - 3 loaded-run failures ALL the known
  Popconfirm/tooltip flake family (exam-method/number-rule tooltip duplication +
  menus-page 用户权限, pre-dating this change per batch-2 report), isolated re-run
  46/46 green (the number-rule batch-4 precedent for loaded-run flakes)
- Backend full reactor: 325/327 - 2 failures in NumberRuleSeedTests (lumen-system,
  number-rule-modality-scope domain) = SHARED TEST DB DRIFT, not this change's
  footprint (this change touches lumen-us only, its suites 117/0/0): live toggles
  deactivated the global 检查号/预约号 rules + added the US-scoped rule, breaking the
  seed test's exact-3/all-active hard expectations. Surfaced to the user - the
  /opsx:verify L3 run will re-expose it; belongs to the number-rule owner or a
  shared-server robustness hardening (per-family >=1 active OR global, the afe3941
  precedent extended to deactivation drift).
- 4.2 scenarios: 5/5 IMPLEMENTED (seed tests 3/3 incl. re-run no-op; mapping test;
  page tests: default mount / diagnosis navigation / chips IN-filter / dead-verb
  absence; Menu wiring via promoted-bar machinery unchanged)

### us-worklist-web — ARCHIVED 2026-12-01
- verify PASS (L1 x2 / L2 6/6 / L3 x2) after the user-ruled NumberRuleSeedTests
  hardening (standalone commit); specs synced (web-us-station +Worklist Page,
  us-station Menu and Perms Seed superset); guard verifying->archived PASS;
  archived to openspec/changes/archive/2026-12-01-us-worklist-web/

## 2026-12-03 08:46 — us-order-type-body-projection
- Batch A (tasks 1.1–2.2): DONE_WITH_CONCERNS → commit a37a9ae (10 files +505, additive). Concern: permit-all entry for the internal path added (brief gap; design D1 + user-family precedent line 84 same shape) — accepted. lumen-system 338/338 green.
- Reviewer dispatched (a37a9ae diff vs provider-side spec scenarios + D1–D4).
- Batch A review: **Approved** — provider scenarios all compliant, permit-all addition accepted (D1-forced, precedent line 84 same shape). 3 minors: tasks.md 1.3 wording AMENDED (done); 2.2 seam clause deferred to C (disclosed); containsKey+get double lookup cosmetic (noted, skipped).

## Change: us-report-workflow-sev
## Execution Mode: SDD
## Started: 2026-12-03
## Base: dev-US @ 4229508 (branch: dev-US)

### Batch 1: 报告域地基 (tasks 1.1-1.5)
- Status: Complete + Approved (commit fc5edeb；follow-ups: tasks 5.3 hand-sync 挂账、4.2 索引挂账)
- Implementer: 2 RED rounds; new suites 23/23 green (Schema 7 / Perms 3 / RoundTrip 2 / Validator 11); full reactor 634 exit 0
- Declared deviations: full audit block + deleted col (house iron rule); text-variant normal field `text` not `raw`; V58 no-F invariant superseded (UsWorklistMenuSeedTests amended); perms ids 900-907 band above shared-DB ceiling 118
- Notes: parallel session landed 6c2bf0d mid-batch (excluded from fc5edeb); one shared-DB checksum repair after comment-only edit
- Batch C (tasks 3.1–3.4): DONE_WITH_CONCERNS → commit 6c2bf0d (view +2 fields, applyExamCatalogJoin, UsApplication +SettingExamItemApi, UsIntegrationTestBase seam +21 [4th file, justified: 57 context-boot errors without the @MockBean], 5 scenario tests). RED 4/5-fail → GREEN; full reactor exit 0; lumen-us 151/0/0 after rider.
- RIDER commit 8fd7b9c: SystemUserApi latent prod-boot breaker CONFIRMED (only registration surface = the clients array; pre-C array lacked it; masked by @MockBean seams + stale running instance). Fix = one array element + reflection guard test (RED asserted absent → GREEN). lumen-us 151/0/0 fresh surefire.
- Reviewer dispatched for 6c2bf0d + 8fd7b9c.
- Batch C review: **Approved** — S1/S2/S3 all pinned (LinkedHashSet dedupe, invocation-count via ArgumentCaptor, never() empty-page), D5/D6 compliant, rider verified end-to-end (no scanning, no spring.factories — array is the only path), 4th-file deviation upheld (5th @MockBean mirrors the four base seams). 1 minor: guard test name overpromises discovery — accepted as-is.
- Web Batch W1 (tasks 1.1–1.4): DONE → commit ec7f6d8 (two pages identical surgery, keys v1→v2/v2→v3, 5 files). TDD: 142 baseline → RED 6/16 → 22 → RED 14/107 → 121 → 143 green + tsc clean.
- W1 reviewer dispatched (pinned range ec7f6d8^..ec7f6d8); W2 implementer dispatched in parallel (ops RCP grammar).
- W1 review: **Approved** — projection/merged/mirror/key-bump all pinned (zero new imports = no catalog read; stale-key test proves old record inert). 2 minors: worklist suite lacks DOM-level applyDocDept assertions (registration-side only, preserves existing coverage shape); report wording. Not blockers.

### Batch 2: 生命周期 HTTP (tasks 2.1-2.6)
- Status: Complete + Approved (commit fe262e2)；1 Important（GET read 端点未排程→已补 batch3 简报 3.1b）+ 5 Minor（3 条小修已修 ce86af3 RED 先行：消息状态化/update_by 落章/enter 竞态收窄——竞态修复顺带钉死 COMPLETED 单 enter 可写实例的真 bug；残留观察：enter upsert DO-UPDATE 分支 update_by 未落——终审挂账；2 条挂 batch4 简报：stale 措辞改判 + flags 归源对齐）
- Implementer: 1 RED round (12 fail + 1 err); module 164 green; reactor 648 exit 0
- Declared coordination points: enter skeleton=空 content（套用客户端驱动，spec 措辞归档对齐→tasks 5.4）; 409→house envelope A0440; predicate split（submit 不可能完成 REGISTERED）; 检查开始→exam_execution.start_time 首次置位
- Web Batch W2 (tasks 2.1–2.3): DONE → commit f31a709 (ops trio + 4 ACTION_ICONS keys + 申请单 modal + hints; 3 files). TDD: RED 5/21 → GREEN 26/26; console-shell suite 16/16; tsc clean. Reviewer dispatched.
- W2 review: **Approved** — trio/hints/modal/D1-D3 all pinned, RCP hover deliberately not ported, overlay discipline correct. 3 minors (popover-open-behind-modal cosmetic; ConsoleAction onClick-required no-op; brief FOUR-vs-five wording). Full suite 656/656 + pnpm build clean → task 3.1 done (8/10).

### Batch 3: 临时池与贴图 (tasks 3.1-3.4 incl. 3.1b)
- Status: Complete + Approved（6679a9a + 跟修 118c84e 复核 APPROVED：锁序三方法全修 RED 复现、死代码兜底删除、A0440/readOnly 生效；并发 pin 实跑绿；一条非门观察已记录——interleave 就绪探针在并行会话下可能弱化 RED 复现但不假失败）
- Implementer: 1 RED round (25 fail + 1 err); 26 new green (Capture 10 / Image 16); lifecycle re-run 17/17 byte-identical; module 194; reactor 678 exit 0
- Declared deviations: image writes carry owner+IN_DIAGNOSIS guard（签发后不可改贴图集）; reorder requires exact live set; upload validates order existence; void-delete 204; per-JVM temp upload.home; numbering serializes via kernel FOR UPDATE row lock
- Storage: org-logo-upload 惯例 1:1（upload.capture /profile/captures，匿名 /profile/** 服务）

### Batch 4: 模板汇聚与跨单历史 (tasks 4.1-4.4)
- Status: Complete + APPROVED（7e1840b → 24f8bea → 13cc11d 终核全过：守卫位置/pin 双面真实性/全量 null 审计干净/独立复证；finding 台账全部关闭；flags anchor 归宿定型=内核 overload 已提交有 pin）
- 事件：API 重置误判旧代理死亡→重派新代理→旧代理迟到完成（7e1840b 落地）→新代理即刻 TaskStop（零写入，停在最终反应堆验证阶段）
- Implementer: 1 RED round (22 fail); 23 new green (Template 8 / History 9 / Provider 4 / flags pins 2); lifecycle 19/19; reactor 714 exit 0
- 关键交付：lumen-system provider internal family（X-Internal-Key、PUBLIC rows only、omission IS degrade）+ Feign SettingRepTempApi + US 聚合面 + flags 归源（server-held anchorNormals，tampered-echo pin RED 先行）+ 历史（身份出自 order aggregate 无冗余拷贝、医生名批量 join）+ V64 同名 jsonb 表达式索引
- 挂账：并行会话的 kernel computeOverRangeFlags 双参 overload（未提交在途）与本提交 anchorNormals 方案**双实现并存**——终审合并（原代理报告 reconcile-time flag）

### Batch 5: 收口 (tasks 5.1-5.4)
- Status: in flight — reactor full run (5.1) + final review (cross-batch coherence + 挂账) 并行

### Post-archive: us.station 域包对齐 (2026-12-03)
- Status: Complete — commit 4f9bcb5 (refactor(us): the station domain package alignment)；反应堆 715 绿
- us 平铺登记侧收进 us.station.{controller,dto,entity,mapper,service,hook,poller,adapter,config}（27 main + 14 test）；根留 UsApplication + security（域中立 auth 壳）；us.report 不动；UsStationProperties 的 us.station.* 前缀与包名天然一致
- ⚠️ 混合归属：4f9bcb5 同时卷入并行会话暂存区的 system 包对称化（250 lumen-system 文件：SystemApplication → system 根、manage/** → system.manage/**）——其新提交（275d984/70302c2 web）已叠于其上，且其仍在继续编辑 search 域（在途 M 文件）；树绿、未推送；**不重写历史**，归属以本账为准

### Post-archive: 全模块包层级统一 (2026-12-03)
- Status: Complete — commits 4f9bcb5 (us.station 对齐, 含并行会话 system 对称化混合归属) + 170d0b3 (core.exam 折叠) + 31ab913 (naming.md 同步)
- 终态：system = system.{manage,search,setting}；us = us.{station,report}（根 = app + security 壳）；core = core.{exam,number,patient,report} 四域（内核 ExamOrder 聚合/状态机/容量/HIS/钩子/快照折叠入 exam，测试树镜像：基座/shell 留测试根）；patient = 单域平铺（合规）；feign = feign.{number,patient,system}（合规）；bom 纯 pom
- 反应堆 715 绿 × 2 轮（us 对齐后 / core 对齐后）

## Change: us-report-workflow-web
## Execution Mode: Batch Inline
## Started: 2026-12-04
## Base: dev-US @ 5373fe9 (branch: dev-US)

### Batch 1: 共享 rail 提取 (tasks 1.1-1.3)
- Status: 1.1 ✓ (byte baseline: 四变体卡 outerHTML 字节快照 + 壳锚集；字典桩 code 对齐 fixture、快照等字典稳态两教训) / 1.2 ✓ (QueueOrderCard 卡解剖逐字 + QueueRail 三原语 QuickSearchInput/AutoRefreshSwitch/CardListContainer；双态头留登记页；字节快照零改动 + 121/121) / 1.3 RED 落位（us-report-page.test.tsx：import 失败即红，2.1-2.3 绿之）
- Commits: 基线 (331 行) → 7c129aa (QueueOrderCard) → 05ffcf3 (QueueRail 原语) → 5373fe9 (红测)
- 教训：resolveDictLabel raw-code 兜底会把数字码钉进快照（桩 code 必须对齐 fixture）；快照须等字典解析稳态（首绘/解析后两态抖动）

## Change: us-operation-log
## Execution Mode: SDD
## Started: 2026-12-14
## Base: dev-US @ 83c485e (branch: dev-US)

### Batch 1: 后端 AMEND diff (tasks 1.1-1.3)
- Status: 1.1 ✓ RED 意图落位（UsRegistrationAmendApiTests 两例：变更字段恰名 diff + 无变化 detail=null；用户 IDEA 跑） / 1.2 ✓（amendDiffText/diffField/cap/joinDiff 私有助手；十对话框字段 diff、单值 40 字符帽、255 逐字段截断带 …；仅 AMEND 写点接线） / 1.3 ✓ 范围守卫（其余写点 byte 不动）
- Commits: b3d68a4
- 关注点：性别 diff 现原码（1→2）——lumen-us 无 dict 标签助手，按简报 no-new-infra 分支；3.1 页面核对时向用户呈现
- Review: Approved（零 Critical/Important；Minor×2：性别原码=sanctioned 分支待用户 3.1 拍板、注释引 change id=cosmetic；复核实证 null 语义不扭曲 diff、diff 先于 merge 真存储行、容量数学成立、测试走真 DB 行断言）

### Batch 2: web 时间线抽屉 (tasks 2.1-2.3)
- Status: 2.1 ✓ RED（3 failed|35 passed，占位测试重写计入） / 2.2 ✓（orderId prop、14 码 OPERATION_ACTION_LABELS 裸 token 兜底、alive-flag 每开即拉、空态暂无操作记录、operator null=空槽） / 2.3 ✓（38/38 + build exit 0）
- Commits: c4d7ec2（含 batch 0 抽屉壳改造随行）+ 66cf2f1（复核 Minor×2 当场收：onClose 同步清 operations 防重开残影、对比测试补 no-stack 钉子）
- Review: Approved（零 Critical/Important；测试计数 36→38 对账成立）
- 12-15 用户反馈轮：抽屉时间轴化（AntD Timeline）、同操作者连续 ENTER 折叠 ×N（跨操作者不并、append-only 不动）、宽 560、字号回显 16/14；spec+design 同步 Decision 6，39/39 + build 绿
- 12-15 detail 清理裁决：REOPEN 枚举→中文（已诊断/已打印）、PASTE/UNPIN/DELETE_CAPTURE id detail 置 null（internal ids never reach the UI）；UsReportLifecycleApiTests:217 断言同步已诊断；spec 收口；commit 97f681c
## Verify (2026-12-15): overall PASS
- L1 双栈 PASS（backend mvnw compile / web pnpm build）; L3 双栈 PASS（backend 全 reactor exit 0；web 44 文件 743 例绿）; L2 9/9 IMPLEMENTED（证据见 verify.md）
- 门禁 proposing→applying→verifying 双 PASS；契约重生成（Decision 6 + detail 清理入锁）hash 3d5b92…；loop-state 修正 --update 粘行坑
## Verify re-run + Archive (2026-12-15): overall PASS → archived
- 扩 scope 后全量重验：L1 双栈 0/0、L3 backend 全 reactor exit 0 + web 44 文件 745 例、L2 12/12（backend 7/7 + web 5/5，证据见归档 verify.md）
- 门禁 verifying→archived PASS；openspec archive → archive/2026-12-15-us-operation-log，主 spec openspec/specs/us-operation-log/spec.md 新建 +6 需求（无 delta 头残留）
- 归档提交（pathspec 隔离，29 文件 +1667/-223）；竞态残留（AMEND 重构为 amendDiffChanges→formatAmendDetail）补跑受影响两类 exit 0 后 amend 入账；工作区仅剩 .agents/

## Change: us-same-name-date-query
## Execution Mode: SDD
## Started: 2026-12-16
## Base: 2f81604 (branch: dev-US)

### Batch 1: backend booking window + bookingTime (tasks 1.1-1.2)
- Status: In progress (implementer dispatched, brief us-same-name-date-query-backend.md)
- Status: implementer DONE_WITH_CONCERNS (commit aed5ba4); reviewer Approved, 0 Critical/Important, 3 Minor
- Deviation accepted: no mapper statement exists (read = two LambdaQueryWrapper in service impl); window predicate rides both wrappers via applyBookingWindow helper — D2/D3/D5 intent held
- Minor fixes in flight (test-file only): 1) fixture anchor-column discrimination (signed_at in-window vs booking_time out), 2) malformed bookingStart binding-shape assert; Minor 3 (sub-second 23:59:59 bound) record-only
- Tests pending user IDEA run: UsReportHistoryApiTests (3 new cases + full-class regression)
- Minor fixes committed: 829f5d0 (W1 signed_at in-window vs booking_time out — anchor pinned; malformed bookingStart asserts framework binding envelope; Minor 3 noted in report)
- Status: batch 1 code-complete (aed5ba4 + 829f5d0), awaiting user IDEA run of UsReportHistoryApiTests
- Compile fix 1 (user IDEA run): Date.from(ZonedDateTime) type error in window bounds — .toInstant() added (be36613); ExamOrder.bookingTime is java.util.Date
- User authorized agent-run tests (2026-12-17): UsReportHistoryApiTests 13/13 green exit=0 via ./mvnw -pl lumen-us -am test (JDK 11, shared test PG up); batch 1 COMPLETE, tasks 1.1+1.2 done

### Batch 2: frontend manual same-name query (tasks 2.1-2.3)
- Status: In progress (implementer dispatched, brief us-same-name-date-query-frontend.md)
- Status: implementer DONE (commit aa04547, selectively staged to exclude parallel session's uncommitted dock-feature hunks in index.tsx/test file); TDD RED 6f/56p -> GREEN 62/62; full suite 768/768 (known unrelated worker-race flake cleared via credential protocol single-file + --no-file-parallelism); reviewer dispatched
- Review verdict: Approved; Important fixed in-coordinator (patient-switch during in-flight query bricked the 查询 spinner — setSameNameLoading(false) added to the reset effect; RED test 'releases the 查询 loading state...' reproduced the brick first, then GREEN); Minor (catch->empty wording) left per house catch->[] precedent
- Post-fix: file 63/63; pnpm build exit 0; full suite 769/769 exit 0. Batch 2 COMPLETE (commits aa04547 + loading-release fix), tasks 2.1-2.3 done
- Mid-flight additions (user ruling 2026-12-17): RangePicker presets 今天/昨天/最近7天 (最近7天 = incl. today, preset fills only — manual 查询 ruling intact; RED->GREEN case added), query strip styled as a token toolbar band, same-name drawer body padding 6px (历史 untouched, offered dual apply). Commit "presets and styled query bar" + artifacts commit; contract hash refreshed (2abdb6f1). tasks 6/7 done (2.4 added)
- Unification round (user rulings 2026-12-17): shared src/utils/date-presets.ts rangePresets() (今天/昨天/近7天/近30天, incl-today, function not module const — dayjs must recompute per render); 4 pages re-pointed (registration/worklist/logs converged from 今日+本月 outlier, report) + rail; same-name drawer = pick-and-go (auto-query on completed range, 查询 button removed, loading = Spin in the query band); tests rewritten (197/197 across us-report/logs/registration; build exit 0 after dropping logs' unused dayjs import)
- Open question to user: does pick-and-go also roll out to the other pages' date controls (currently only presets are shared; their 查询 buttons stay)
- Rollout done (user confirmed 2026-12-17): registration/worklist already auto-query on filters (effects) — verified, zero change; logs wired pick-and-go via runQueryWith (complete/clear both fire; RED 2 failed -> GREEN 10/10; build exit 0); new delta web-system-console Uniform Date Query Controls; task 3.1 user-confirmed [x]; scope grew into the same change per user approval, artifacts hash refreshed (1fbb1319)

## Change: us-report-record-doctor-sev
## Execution Mode: SDD
## Started: 2026-12-17
## Base: 829f5d0 (branch: dev-US)

### Batch 1: backend record doctor (tasks 1.1-3.2)
- Status: code-complete, awaiting user IDEA run
- Landed: V72 record_by; three new owner/stage-pinned mapper verbs (selection, submit fallback,
  abandon clear); internal enabled-user directory provider + Feign method/fallback; record-doctor
  options + update endpoints; view identity fields + resolver-aware assembly; SET_RECORD_DOCTOR
  operation log; print signing recordDoctor/recordDoctorSig
- Notes: v1 picker eligibility = all enabled live users (no record-doctor role/config yet); names
  never persist or come from the browser; directory outage degrades to empty/null, not a guess
- Tests written: UsReportRecordDoctorApiTests (options, owner selection, non-owner/signed refusals,
  submit fallback, abandon clear/reopen preserve, print payload); regression list in change tasks
- Tests pending user IDEA run: UsReportRecordDoctorApiTests + listed regressions
- Verify (2026-12-17): L1 both PASS; L2 18/18 IMPLEMENTED; L3 web serial 770/770 exit 0 (first parallel run 1 known pollution flake, isolated-green); L3 backend full reactor 830 tests — ONLY failing class = foreign UNTRACKED UsReportRecordDoctorApiTests (parallel session's record-doctor WIP, 3 failures); every committed class green incl. UsReportHistoryApiTests 13/13. verify.md overall=FAIL with foreign-WIP attribution. Archive pending user decision: (a) wait for parallel commit + re-verify, or (b) exclude foreign class + scoped archive commit

### Batch 2: web record doctor (us-report-record-doctor-web tasks 1.1-3.2)
- Status: code-complete; build/full vitest green; awaiting real-backend browser pass
- Landed: typed options/update clients; instance identity fields; searchable record-doctor Select;
  immediate PUT + response refresh; failure keeps prior value; unsigned default = session operator;
  signed strip uses backend recordByName/signedByName/signedAt and is read-only
- Compare current signedByName switched from session-profile inference to backend truth
- Verification: pnpm build exit 0; pnpm test 44 files / 773 tests exit 0
- User ruling 2026-12-17: unsigned strip previews the current operator as 诊断医生 and shows
  诊断时间 = 未签署 (backend 提交即签 semantics unchanged); spec delta + tests updated
- Verification rerun: pnpm build exit 0; full vitest 44 files / 773 tests exit 0
- Browser pass confirmed 2026-12-17: record doctor picker persists; unsigned strip previews the
  current operator with 诊断时间=未签署; signed strip stays read-only
- Backend targeted Maven run exit 0: 76 tests / 0 failures / 0 errors (RecordDoctor 5, Lifecycle 21,
  Image 19, Print 11, PrintSchema 11, Schema 7, SystemUserFallback 2)
- Fixes during verification: null-safe doctor-name list for the first picker write; V73 widens
  operation-log action to varchar(32) so SET_RECORD_DOCTOR fits; signed-refusal test pins the
  explicit choice before submit
- Both record-doctor changes verified PASS; ready to batch-archive

## Change: body-tree-unify
## Execution Mode: SDD
## Started: 2026-12-22

### Batch 2: console pages → body tree pickers (tasks 2.1–2.3)
- Status: Complete + Approved (commit c2e2044; JSX-text comment fix amended in)
- Review: Approved — group remnants grep-clean, any-node picker semantics verified via esbuild compile; one Critical fixed (3 bare // lines rendered as visible drawer text — wrapped to a JSX comment); 48 files / 815 tests green, build green
- Minors deferred: ExamItem.groupName TS sweep rides batch 1's item-side task; picker enable=1 asymmetry (rep-template filters, exam-item does not) noted for the coordination doc

### Batch 1: dictionary merge + group retirement (tasks 1.1–1.3)
- Status: Complete + Approved (commit b540851; review fixes committed — ut-group exclusion in V73, false sibling-uniqueness SHALL amended, stale DI comment reworded)
- Review: Approved-with-fixes — merge determinism verified (group_id-marker join beats the unsafe name join), knock-ons ruled legitimate, migration test deviation honored; ut-fixture poisoning ruled OUT only with the exclusion (parallel suite boots are routine)
- Note: the implementer commit 782e7ca was re-created as b540851 during an index-contamination repair (amend swept the parallel batch's staged files; content identical)

### Verify: PASS (L1/L2 31/31/L3) — backend full reactor exit=0 zero failures; web 48 files / 815 passed (evidence reuse from the final web tree); verify.md written
