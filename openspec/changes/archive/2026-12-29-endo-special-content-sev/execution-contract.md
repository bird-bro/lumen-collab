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

- **Change name**: endo-special-content-sev
- **Problem to solve**:
Stage C landed the neutral report kernel and the ENDO report workbench, but the
first-release ENDO-specific faces are still absent: body-map sketch with lesion tags,
pathology/infection record with an independent backfill entry, and endoscope identity
(镜号). These are the settled 2026-12-25 rulings (DECISION 02/04/05/07); without them the
ENDO report is a bare US clone. The 1033 one-level bridge already landed in stage C and is
NOT touched here.

<!-- AI: summarize the above into 1-2 sentences -->
- **In scope**: settings-side body-map/lesion-tag config (tables/CRUD/seed, `setting:bodymap:*`); kernel additive anchors (sketch/scope/tag-snapshot columns + paste/unpin/re-select overloads + print-view sketch fill); endo sketch-snapshot & scope-device endpoints; `exam_report_pathology` record + 诊断中 edit + post-sign backfill (PATHOLOGY_BACKFILL oplog + new PDF version per user ruling 2026-12-29); endo button seed.
- **Out of scope**: print paper layout (separate print proposal), frontend (endo-special-content-web), 1033 dict/bridge (landed stage C), two-level review, drink call, anesthesia/bowel-prep/consent.

## Approved Behavior

<!-- AI: review and confirm these verification scenarios -->
- `specs/endo-pathology/spec.md`
5:### Requirement: Pathology Record Shape
16:#### Scenario: A report without a pathology record reads empty
22:#### Scenario: First save creates the single row
28:### Requirement: Pathology Edit Envelope
37:#### Scenario: Lock-owner save during diagnosis succeeds
43:#### Scenario: Non-owner or non-diagnosis save is refused
50:### Requirement: Post-Sign Pathology Backfill
62:#### Scenario: Backfill updates only the result section after sign-off
69:#### Scenario: Backfill cannot touch diagnosis-window fields
76:#### Scenario: Refused backfill leaves no trace
81:### Requirement: Backfill Re-Archives the PDF
91:#### Scenario: Backfill appends version N+1 after commit
97:#### Scenario: Archive degrade does not roll the backfill back
- `specs/endo-report/spec.md`
5:### Requirement: ENDO Special-Content Surface
31:#### Scenario: Sketch snapshot save obeys the draft envelope
38:#### Scenario: Scope device stores id plus formatted snapshot
44:#### Scenario: Report detail read carries the special-content fields
53:### Requirement: Report Menu and Perms Seed
66:#### Scenario: Seed applies to a fresh database and re-runs as a no-op
72:#### Scenario: Special-content buttons seed in their own migration
- `specs/exam-report/spec.md`
5:### Requirement: Report Image Paste and Ordering
26:#### Scenario: Pasting is idempotent per staging file
31:#### Scenario: Drag reorder persists the batch sequence
37:#### Scenario: Deleting a pasted staging file cascades
43:#### Scenario: A video capture cannot be pasted
48:#### Scenario: Paste persists the lesion-tag snapshot
54:#### Scenario: Tag re-select overwrites the snapshot under the lock envelope
61:### Requirement: Report Print Action and Archive
84:#### Scenario: First print flips a signed report to PRINTED
91:#### Scenario: Print on an unsigned report is refused
99:#### Scenario: Compound print from 诊断中 by a non-owner is refused
106:#### Scenario: Reprint appends a log row without changing status
111:#### Scenario: Print view reads without side effects
119:#### Scenario: Print view fills the sketch slot only when a snapshot exists
126:#### Scenario: Print log carries the archive reference
133:#### Scenario: Applied template id is recorded for print resolution
140:#### Scenario: Print resolution survives multi-item orders
146:### Requirement: Versioned PDF Archive
171:#### Scenario: Re-completion appends a new version and keeps history
177:#### Scenario: Latest archive read answers the newest archived version
184:#### Scenario: A pending newest row answers a null url and never an older url
192:#### Scenario: A failed newest row answers a null url with no fallback
200:#### Scenario: Nothing archived answers null
206:#### Scenario: Version rows are per instance and ordered
212:#### Scenario: Backfill appends a PATHOLOGY_BACKFILL version
- `specs/exam-setting/spec.md`
5:### Requirement: Body Base-Map and Lesion Tag Config
16:#### Scenario: One live base map per body
21:#### Scenario: Tag palette is restricted to three colors
26:#### Scenario: Tag names are unique per body
31:### Requirement: Body Map and Lesion Tag Endpoints
41:#### Scenario: List returns rows joined with body context
48:#### Scenario: Perms gate every write
54:#### Scenario: Body delete cascades its config rows
60:### Requirement: Body Map Menu and Perms Seed
68:#### Scenario: Seed applies to a fresh database and re-runs as a no-op
- `specs/us-operation-log/spec.md`
5:### Requirement: Operation recording on lifecycle verbs
9:#### Scenario: (characterization) every verb leaves one row
14:#### Scenario: (characterization) refused operation leaves no row
19:#### Scenario: Staging captures leave no operation row
25:#### Scenario: Backfill stamps one structured row
32:#### Scenario: Timeline drawer renders the backfill entry


## Design Constraints

- **Architecture/Decisions**:
- **D1 — Additive only, overloads for seams.** Kernel tables gain nullable columns
  (`exam_report_document`: `sketch_url`, `scope_device_id`, `scope_device_text`;
  `exam_report_image`: `lesion_tag_name/lesion_tag_color/lesion_coord_x/lesion_coord_y`).
  Paste/unpin gains additive overloads carrying the tag snapshot; the existing US-facing
  signatures and behavior are untouched (house rule: never modify existing public methods).
  US rows ride null; US suite must stay green.
- **D2 — Config lives in the `system` schema; the endo host never reads it.** The frontend
  fetches base-map/tag config from `/api/v1/setting/**` and composes the sketch; tag
  snapshots pass through the paste/save payloads. No cross-schema reads (guardrail 2).
- **D3 — Tag snapshot at paste time, never a live join.** The image row stores
  name/color/coordinates as given at paste/re-select; later setting-side config edits or
  deletes cannot mutate pasted reports (archival stability; EIS live-join is the anti-model
- **Technical constraints**: JDK 11 / Spring Boot 2.5 / MyBatis-Plus / Flyway (versions pinned by OPS train — no upgrades); kernel canonical DDL in `lumen-core/src/main/resources/db/kernel/` with content-identical copies at independent ledger numbers (us after V80, endo after V9, system after V74 — confirm each max at implementation, 撞号 hazard); applied migrations never renumbered; entity annotations are the single SQL source; house naming rules (`org.birdbro.lumen.*`, `@author birdbro`, kebab-case files); zero physical FKs; entity `@Builder` needs `@NoArgsConstructor`/`@AllArgsConstructor`; never modify existing public methods — overloads; no Feign array changes expected; permit-all families untouched; oplog verb registry = entity javadoc token list + literal writes.

## Task Batches

<!-- AI: review task batching; adjust goals/inputs/outputs per batch -->
5:- [ ] 1.1 Canonical kernel migration (next number after V7): additive ALTERs — `exam_report_document` + `sketch_url`, `scope_device_id`, `scope_device_text`; `exam_report_image` + `lesion_tag_name`, `lesion_tag_color`, `lesion_coord_x`, `lesion_coord_y` (all nullable; design D1/D4/D5); entity field additions per the builder convention; confirm each ledger's max version before numbering (撞号 hazard)
6:- [ ] 1.2 `lumen-us` ledger copy at its next number (content-identical); `lumen-endo` ledger copy at its next number; schema test pinning the new columns on both department schemas + canonical shapes
7:- [ ] 1.3 `ReportImage` paste/unpin additive overloads carrying the tag snapshot (name/color/coord x-y; 不标记 → nulls); tag re-select additive update seam under the draft-save envelope (IN_DIAGNOSIS + lock owner); existing signatures untouched; report detail read carries the additive fields (sketch URL, scope device, per-image tag snapshots)
8:- [ ] 1.4 Kernel test additions: paste with/without snapshot, re-select overwrite + refusal on signed/non-owner, US-signature regression (paste without tag leaves snapshot null)
12:- [ ] 2.1 Fill `ReportPrintReport.sketch` from `sketch_url` when present (null otherwise); no renderer/layout change (print 版式 = separate proposal)
13:- [ ] 2.2 Test: print view carries the sketch for a snapshot-bearing report; rides null without one (US parity anchor stays green)
17:- [ ] 3.1 `lumen-system` ledger migrations (next numbers after V74): `exam_body_map` (one live row per body, image URL via the existing file-storage seam) + `exam_body_lesion_tag` (name unique per body among live rows, color token BLUE/GREEN/AMBER, coord x-y percent 0–100, sort; zero physical FKs; house soft-delete + audit columns); schema tests pinning shapes
18:- [ ] 3.2 Setting-domain CRUD: `/api/v1/setting/body-maps` (list by modality with body context, upsert base map) + `/api/v1/setting/lesion-tags` (list by body, create/update/delete) under `setting:bodymap:{list,create,update,delete}`; palette + uniqueness validation; body delete soft-deletes its config rows in the same transaction; reuse the exam-body service pattern (`system/setting/` package)
19:- [ ] 3.3 System-ledger menu seed (next number): 部位示意图配置 C page under 检查设置 with the `setting:bodymap:*` F buttons — content-only anchors, grant carry-over, admin auto-grant, setval tails, re-run no-op
20:- [ ] 3.4 Tests: CRUD + palette/unique refusals + cascade soft-delete + perms denial + seed tests (fresh apply / re-run no-op / role-1 chain)
24:- [ ] 4.1 Sketch snapshot save endpoint (thin delegate to the kernel additive seam; IN_DIAGNOSIS + lock-owner envelope; overwrite per save; signed/non-owner refusal)
25:- [ ] 4.2 Scope-device set/clear endpoint (org_device ENDO-type source; stores id + display-text snapshot 「设备名（型号）」; clear nulls both; order untouched; same envelope)
26:- [ ] 4.3 Image paste/re-select/unpin endpoints accept the tag snapshot (thin delegates to 1.3)
27:- [ ] 4.4 HTTP tests: snapshot save envelope, scope-device set/clear + ENDO-type validation, tag-carrying paste/re-select, detail read carries special-content fields, permission denial on each
31:- [ ] 5.1 Endo ledger migration (next number after the 1.2 copy): `exam_report_pathology` (1:1 unique report_id; 病理号/活检部位/病理所见/病理诊断; hp NEGATIVE/POSITIVE/NOT_TESTED; four screens hbsag/hcv/hiv/tp NEGATIVE/POSITIVE/NOT_CHECKED; backfill operator/time attribution; zero physical FKs) + schema test
32:- [ ] 5.2 Endo pathology service (lazy 1:1 upsert) + endpoints under `/api/v1/endo/reports/{orderId}/pathology`: GET (empty face when absent), save during IN_DIAGNOSIS (`endo:report:pathology`, draft-save envelope), post-sign result-section backfill (`endo:report:backfill`, COMPLETED/PRINTED; wrong-section write refused)
33:- [ ] 5.3 Backfill side effects in one transaction: PATHOLOGY_BACKFILL oplog row (structured before/after of result fields; refused attempt writes nothing) + PDF version append (trigger PATHOLOGY_BACKFILL) via the additive `ReportPdfArchiveService` post-sign entry (degrade never fails the transaction); attribution stamped
34:- [ ] 5.4 Tests: record shape/lazy creation, envelope refusals, section restriction, oplog row + structured changes, version N+1 append + degrade isolation, attribution, permission denial
38:- [ ] 6.1 Endo ledger button-seed migration (next number): 病理信息 `endo:report:pathology` + 病理回填 `endo:report:backfill` F buttons under the report family (V9 discipline, content-only anchors, re-run no-op) + seed tests
39:- [ ] 6.2 Oplog registry: PATHOLOGY_BACKFILL joins the verb token list (entity javadoc registry); timeline read renders the entry; test mirrors the capture-oplog-trim suite style
43:- [ ] 7.1 House scan: no cross-schema reads in `lumen-endo` (no system-schema config access), no US-signature modifications (overloads only), entity annotations remain the single SQL source
44:- [ ] 7.2 `export JAVA_HOME=$(/usr/libexec/java_home -v 11) && cd lumen-sev && ./mvnw test -q` exits 0 across the reactor (us suites green = US regression proof)
45:- [ ] 7.3 `openspec validate endo-special-content-sev` passes; spec WHEN/THEN covered by the tests above

## Test Obligations

<!-- AI: identify behaviors requiring failing-test-first from scenarios above -->
- **Behaviors requiring failing-test-first**: tag-snapshot paste/re-select (incl. 不标记 nulls + signed/non-owner refusals); sketch-snapshot & scope-device envelope refusals; pathology lazy 1:1 + empty face; backfill section restriction + wrong-section refusal; PATHOLOGY_BACKFILL oplog row (structured changes; refused → no row); backfill PDF version N+1 + degrade isolation; setting palette/unique refusals; body-delete config cascade; seed fresh-apply/re-run no-op/role-1 chain.
- **Required edge cases**: paste without tag leaves snapshot null (US path); multi-paste same tag (dot grouping happens frontend, backend stores per-image snapshots); scope clear nulls both columns; endo ledger migration numbering after the kernel copy; backfill on PRINTED (not only COMPLETED).
- **Regression-sensitive areas**: US paste/unpin signatures (overloads only — us suites stay green); print view for US reports (sketch rides null); existing oplog verbs untouched (capture-oplog-trim characterization rows); exam-setting CRUD behavior unchanged.

## Execution Mode

- **Mode**: `SDD`
- **Selection rationale**: 7 task batches across three Maven modules with migration interdependencies (kernel canonical → two ledger copies → seeds) and cross-cutting invariants (overload discipline, zero-FK, seed no-op discipline) — beyond Batch Inline risk thresholds; dispatched to a Codex worker against this contract.

## Verification Dimensions

| Dimension | Status | Findings |
|:--|:--|:--|
| Completeness | Pending | - |
| Correctness | Pending | - |
| Coherence | Pending | - |

**Overall**: Pending

## Review Gates

- **Mandatory review points**: migration files + ledger copies diff review (content-identical, numbering); backfill transaction boundary review (oplog + version insert atomic, degrade isolated); US-signature regression diff (no existing method modified).
- **Blocking categories**: schema drift between canonical and ledger copies; US suite red; any existing-migration edit.

## Escalation Rules

- **When to rewind to proposing**: new scope appears; key design assumption wrong; interfaces change materially
- **When NOT to continue**: contract intent lock no longer matches proposal scope
