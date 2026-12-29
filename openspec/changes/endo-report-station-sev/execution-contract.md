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

- **Change name**: endo-report-station-sev
- **Problem to solve**:
Stage C of the `endo-workstation` coordination: the ENDO report workbench needs the shared
report domain. The kernel already carries the report entities, mappers, and content validator
(`org.birdbro.lumen.core.report` — the partial sink from the us-report-workflow batches), but
the application services, DTOs, and support classes still live in `lumen-us`'s `us.report`
package (48 files), and six report tables still carry `us_`-prefixed physical names that a
department-neutral ENDO schema cannot share. Copying any of it would fork the report rules the
same way stage A prevented for registration.

<!-- AI: summarize the above into 1-2 sentences -->
- **In scope**:
- In scope: the report-domain sink completion, the six-table neutral renames (canonical V7 +
  us V80 + endo V7), the ENDO report HTTP surface + perms + seed, the 1033 one-level dict
  adjustment, and parity tests.
- Out of scope: ENDO-specific report content — body map/tags, pathology/infection fields,
  endoscope identity (镜号), print layout (stage D per coordination); two-level review; the
  frontend workbench extraction (`endo-report-station-web`); US behavior changes.
- **Out of scope**:
<!-- AI: extract 'Out of scope' items from the scope section above -->

## Approved Behavior

<!-- AI: review and confirm these verification scenarios -->
- `specs/endo-report/spec.md`
5:### Requirement: ENDO Report Host Surface
16:#### Scenario: Report lifecycle endpoints mirror the US contract
23:#### Scenario: Capture pool rides the neutral table
29:### Requirement: Report Menu and Perms Seed
38:#### Scenario: Seed applies to a fresh database and re-runs as a no-op
44:### Requirement: 1033 One-Level Vocabulary
52:#### Scenario: One-level chain resolves on the ENDO worklist and report
58:### Requirement: Neutral Report Ledger
68:#### Scenario: Fresh endo schema carries the neutral report tables
74:#### Scenario: The us rename preserves rows
80:### Requirement: Behavior Parity with the US Report Station
90:#### Scenario: Mirrored parity suite passes
- `specs/exam-report/spec.md`
5:### Requirement: Capture Staging Pool
21:#### Scenario: Staging capture bypasses the report lock
28:#### Scenario: Staging files survive abandon and re-enter
33:#### Scenario: WebM recording enters the staging pool
39:#### Scenario: A response-lost recording retry is idempotent
45:### Requirement: Report Image Paste and Ordering
58:#### Scenario: Pasting is idempotent per staging file
63:#### Scenario: Drag reorder persists the batch sequence
69:#### Scenario: Deleting a pasted staging file cascades
75:#### Scenario: A video capture cannot be pasted


## Design Constraints

- **Architecture/Decisions**:
- **D1 — Sink shape (the stage-A pattern)**: `us.report` services/DTOs/support move to
  `core.report.{service,dto}` de-`Us`-prefixed (`UsReportLifecycleService` →
  `ReportLifecycleService`, `UsOperationDiffs` → `OperationDiffs`,
  `UsReportImageNumbering` → `ReportImageNumbering`, ...); interfaces keep plain names; the
  US controllers re-import from the kernel packages with unchanged annotations. US-owned host
  plumbing stays: `PdfArchiveExecutorConfig` + PDF renderer sidecar yml (ENDO gets its own
  twins). `UsReportCompareMapper` moves to `core.report.mapper` (its SQL is department-neutral
  aggregate reads).
- **D2 — Rename targets**: `us_report` → `exam_report_document` (collision-free with the
  kernel V1 order-side `exam_report`), the other five keep their suffixes under the `exam_`
  prefix. One us migration (V80) with six `ALTER TABLE ... RENAME` statements (rows preserved);
  canonical kernel `V7__report_domain_tables.sql` distills the six CURRENT us shapes (the
- **Technical constraints**:
- `lumen-core` stays controller-free; the sink moves transport-independent logic only.
- The report-table renames ride their own migration (V80) — never piggyback on another batch
  (coordination rollback rule); `ALTER TABLE ... RENAME` preserves rows.
- US-facing behavior byte-preserved: the US controllers are not edited beyond whatever import
  moves require; the us-station + exam-report specs stay the US parity authorities.
- The 1033 dict adjustment and the frontend bridge update ship in the same release batch —
  the coordination Vocabulary clause makes them inseparable.

## Task Batches

<!-- AI: review task batching; adjust goals/inputs/outputs per batch -->
5:- [ ] 1.1 Move `us.report` services (9) + impls + DTOs (22) + support (4) + `UsReportCompareMapper` into `org.birdbro.lumen.core.report.{service,service.impl,dto,mapper,support}` with de-`Us`-prefixed kernel names (design D1 mapping); `lumen-us` controllers re-import with annotations unchanged; `PdfArchiveExecutorConfig` + sidecar yml stay host-side
6:- [ ] 1.2 Transport-independent report tests move to `lumen-core` (the stage-A pattern); us report API suites stay in `lumen-us` as parity anchors
7:- [ ] 1.3 House scan: no report business service remains in `us.report` (controllers + config only); `lumen-core` stays controller-free
11:- [ ] 2.1 Canonical kernel `V7__report_domain_tables.sql`: the six tables distilled to the CURRENT us shapes (V62/V64/V67 evolution collapsed — derive from the live us table definitions); entity `@TableName` updates (`us_report` → `exam_report_document` + the five siblings)
12:- [ ] 2.2 lumen-us `V80__report_tables_neutral_rename.sql`: six data-preserving `ALTER TABLE ... RENAME`; same-batch us test-name fixes (the D9 discipline)
13:- [ ] 2.3 endo ledger V7 copy (byte-identical) + ledger test (fresh-`endo` table set incl. the six neutral names, no `us_` table anywhere)
14:- [ ] 2.4 Schema test pinning the canonical V7 shapes (the `OperationLogSchemaTests` pattern)
18:- [ ] 3.1 Controller trio mirroring the US annotations 1:1 under `/api/v1/endo` (reports/captures/report-templates) with `endo:report:*` method checks, thin kernel delegates; host config twins (PDF sidecar target, capture ceilings, pdf-archive executor wiring); Feign array unchanged unless a report port requires a client
19:- [ ] 3.2 HTTP parity tests mirroring the us report suites (lifecycle lock/transitions/refusals, capture pool incl. `orderId + uploadId` idempotency, image paste/order/cascade, history read, compare, critical value, print + pdf archive, record doctor, personal template tree/apply) + permission denial on every endpoint
23:- [ ] 4.1 `V8__endo_report_menu_seed.sql` (the V63 twin): report C page `endo/report/index` + F buttons for the `endo:report:*` action family under the seeded 诊断列表 C page, grant carry-over, admin auto-grant, setval tails, content-only anchors, explicit `system.` qualification
24:- [ ] 4.2 Seed tests: fresh apply / re-run no-op / role-1 chain complete / anchors break loudly
28:- [ ] 5.1 lumen-system `V74__endo_report_status_one_level.sql`: live one-level rows for the complete chain (待诊断/诊断中/已审核/已打印/已取消), dormant audit rows untouched (no delete/enable), content-guarded idempotent statements (the V59 discipline)
29:- [ ] 5.2 Dict tests: one-level chain complete on 1033; dormant rows still disabled; re-run no-op
33:- [ ] 6.1 House scan: no `us:report` literal / `us_` report table name inside `lumen-endo` or `lumen-core` (entity annotations are the single SQL source)
34:- [ ] 6.2 `export JAVA_HOME=$(/usr/libexec/java_home -v 11) && cd lumen-sev && ./mvnw test -q` exits 0 across the reactor
35:- [ ] 6.3 `openspec validate endo-report-station-sev` passes; spec WHEN/THEN covered by the tests above

## Test Obligations

- **Behaviors requiring failing-test-first**: fresh-endo ledger table set incl. six neutral
  names (2.3); canonical V7 shape pin (2.4); us V80 rename preserves rows (2.2); seed
  fresh/no-op/chain (4.2); 1033 one-level complete + dormant intact (5.2); permission denial on
  every endpoint (3.2).
- **Required edge cases**: capture orderId+uploadId idempotency; video-capture paste refusal;
  lock/transitions/refusal contracts under the endo substitution; dormant 1033 rows untouched.
- **Regression-sensitive areas**: the us report API suites are the US parity authority (V80
  name fixes same batch); exam-report spec scenario set; entity annotations are the single SQL
  source.
- **Behaviors requiring failing-test-first**: 
- **Required edge cases**: 
- **Regression-sensitive areas**: 

## Execution Mode

- **Selection rationale**: 16 tasks across 6 groups, single Maven reactor with two governed migrations (V7/V80) + the sink + the ENDO surface - batch inline by one dispatched worker.
- **Mode**: `Batch Inline`

## Verification Dimensions

| Dimension | Status | Findings |
|:--|:--|:--|
| Completeness | Pending | - |
| Correctness | Pending | - |
| Coherence | Pending | - |

**Overall**: Pending

## Review Gates

- **Mandatory review points**: 
- **Blocking categories**: 

## Escalation Rules

- **When to rewind to proposing**: new scope appears; key design assumption wrong; interfaces change materially
- **When NOT to continue**: contract intent lock no longer matches proposal scope
