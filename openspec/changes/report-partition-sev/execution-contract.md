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

- **Change name**: report-partition-sev
- **Problem to solve**:
Multi-item exam orders hard-merge into one report (`exam_report_document.order_id
UNIQUE`), but hospitals differ — some merge a modality's items into one report, others
split per item (endo: gastroscopy/colonoscopy separate). Coverage and ownership of the
shared design live in `openspec/coordination/report-partition.md` (READ FIRST).

<!-- AI: summarize the above into 1-2 sentences -->
- **Problem summary**: Make multi-item orders' report count a per-modality
  configuration (default split per item, merge on explicit row) via a coverage
  partition on the kernel report tables, replacing the hard per-order single report.
- **In scope**: partition columns + UNIQUE drop across all ledgers; strategy port +
  internal config endpoint + console CRUD + menus rename migration; registration
  partition; repId-scoped lifecycle + aggregated completion; pre-writing split/merge;
  the 6 selectOne conversions; api spec delta.
- **Out of scope**: MWL/queue/pricing/accession (order-level, untouched); partial
  item-level re-carving; strategy caching; frontend (report-partition-web);
  historical-data migration (test data only).

## Approved Behavior

<!-- AI: review and confirm these verification scenarios -->
- `specs/exam-report/spec.md`
5:### Requirement: Report Instance Lifecycle
46:#### Scenario: Submit queues the PDF archive after commit
54:#### Scenario: Submit signs even when the sidecar is absent
61:#### Scenario: Compound print from 诊断中 signs, prints and archives in one click
70:#### Scenario: Entering the report page acquires the order lock and starts the exam
78:#### Scenario: Re-enter on an unlocked in-diagnosis order re-acquires
86:#### Scenario: A second enter on a locked order is refused with owner identity
93:#### Scenario: Draft autosave persists one row's content and returns over-range flags
101:#### Scenario: Submit signs one row; the order completes on the last row
109:#### Scenario: Abandon releases the order lock while nothing is signed
116:#### Scenario: Abandon is refused once any row has signed
124:### Requirement: Manual Report Partition Adjustment
139:#### Scenario: Merge collapses unsigned rows into one
146:#### Scenario: Split expands one row per item
153:#### Scenario: Adjustment is refused outside the pre-writing window
- `specs/exam-setting/spec.md`
5:### Requirement: Report Partition Strategy Config
25:#### Scenario: Merge is an explicit row; absence means split
32:#### Scenario: Upsert switch semantics
39:#### Scenario: Internal read serves the strategy map
47:#### Scenario: Per-modality uniqueness
- `specs/exam-workflow-kernel/spec.md`
5:### Requirement: Exam-Order Aggregate
34:#### Scenario: Aggregate persists as four linked members
43:#### Scenario: Registration partitions per strategy
51:#### Scenario: Snapshot refresh guarded by report state
58:#### Scenario: Channel reserves the remote value
64:#### Scenario: Booking time anchors the pre-registration slot
72:#### Scenario: Registration type records the entry category
82:#### Scenario: Exam room anchors the exam destination
93:### Requirement: Document State Machine
110:#### Scenario: Booking enters at 已预约
121:#### Scenario: Walk-in and HIS confirm enter at 已登记
127:#### Scenario: Happy path advances through each stage
135:#### Scenario: Order completes only when every report row is signed
143:#### Scenario: Cancellation branches split by stage
156:#### Scenario: Illegal transition rejected
165:### Requirement: Report Partition Strategy Source
179:#### Scenario: Missing configuration resolves to split
184:#### Scenario: Merge row collapses the order to one report
189:#### Scenario: Strategy read failure fails registration


## Design Constraints

- **Architecture/Decisions**:
- **D1 Partition representation — `item_ids jsonb NOT NULL` on both report tables.**
  Alternative considered: separate partition/group table with FK-less row refs.
  Rejected: the coverage IS the report's identity of scope; a side table adds a join
  and a second exactly-once enforcement point for no gain. `item_ids` keeps the
  invariant checkable in one place (service layer, zero-FK contract).
- **D2 Lock stays order-scoped** (`acquireEnterLock(orderId)` unchanged). Alternative:
  per-report locks. Rejected: one operator works the order's tabs; per-report locks
  split the IN_DIAGNOSIS transition and re-introduce EIS-style row churn. Abandon
  refusals carry the any-ISSUED guard instead.
- **D3 Completion aggregation lives in the report lifecycle service**, not the state
  machine: the submit path counts unsigned rows of the order and flips COMPLETED only
  at the last row. The machine tokens stay unchanged; only the caller's decision of
- **Technical constraints**:
<!-- AI: fill from proposal Constraints -->

## Task Batches

<!-- AI: review task batching; adjust goals/inputs/outputs per batch -->
8:- [ ] 1.1 Kernel canonical V: add `item_ids jsonb NOT NULL` to `exam_report` + `exam_report_document`, backfill each existing row from its order's `exam_order.exam_items` (full set), drop `exam_report_document.order_id` UNIQUE
9:- [ ] 1.2 Mirror V in each department ledger (us / endo / radiology): same structural change + backfill, own ledger version numbers
10:- [ ] 1.3 Entities: `ExamReport.itemIds`, `ReportInstance.itemIds` (+ typed jsonb handler per house convention), tests' column pins updated in the same batch
14:- [ ] 2.1 `report_partition_strategy` table V in lumen-system ledger (`modality` UNIQUE, `strategy` CHECK IN ('MERGE_ALL','SPLIT_ALL'), zero FK) + entity/mapper/service
15:- [ ] 2.2 Console CRUD endpoints under `/api/v1/setting/**` (`setting:*` perms seed rows in the same migration), upsert switch semantics (MERGE_ALL upserts row / SPLIT_ALL deletes row)
16:- [ ] 2.3 Internal read endpoint returning the modality→strategy map (X-Internal-Key + `security.permit-all` single-path entry); InternalPermitAllConfigTests pinned for the new path
17:- [ ] 2.4 menus V migration: 放号设置 leaf renamed 登记设置 (by-perms locate + dual-guard idempotent, V61/V62 precedent)
21:- [ ] 3.1 Strategy port in `lumen-core` (department-neutral interface; Feign-backed impl in department hosts) — fail-closed 5xx, no fallback partition (TDD: unreachable endpoint fails registration)
22:- [ ] 3.2 `createAggregate` partition: resolve strategy, create 1-or-N report rows with `item_ids`; exactly-once coverage validation shared by all partition writes (TDD: split-all N rows, merge-all 1 row, coverage violation refused)
23:- [ ] 3.3 Snapshot refresh guard: any-ISSUED refusal (TDD: one signed row blocks refresh)
27:- [ ] 4.1 Enter returns the instance bundle (per-row content or empty skeleton), order lock + IN_DIAGNOSIS semantics unchanged; re-enter on unlocked 诊断中 re-locks without re-stamping exam start (TDD per scenario)
28:- [ ] 4.2 Draft/submit/print pathed by repId; submit signs one row and flips order COMPLETED only at the last unsigned row (TDD: multi-row order completes at last submit)
29:- [ ] 4.3 Abandon: allowed only with NO 已出 row (refused with client error otherwise) (TDD both branches)
30:- [ ] 4.4 Convert the 6 `selectOne(orderId)` sites to list/repId semantics (lifecycle read, snapshot guard, critical value, pdf archive ×2, report image); multi-item fixtures in each affected suite
34:- [ ] 5.1 Kernel split/merge services: whole-partition, exactly-once coverage, strategy-independent (TDD merge-union + split-expand)
35:- [ ] 5.2 Pre-writing window guard: refuse when any row is locked / has content beyond skeleton / is 已出 (TDD three refusal branches)
36:- [ ] 5.3 Department surface endpoints under the report perms family (US first; radiology/endo inherit kernel)
40:- [ ] 6.1 api spec delta: enter bundle shape, repId-pathed draft/submit/print, abandon-refusal error, split/merge endpoints
41:- [ ] 6.2 `openspec instructions verify` flow: L1 build (reactor from lumen-sev/, JDK 11), L2 spec WHEN/THEN sweep, L3 configured suite

## Test Obligations

<!-- AI: identify behaviors requiring failing-test-first from scenarios above -->
- **Behaviors requiring failing-test-first**: registration partition per strategy
  (split N rows / merge 1 row); strategy fail-closed on endpoint failure; exactly-once
  coverage refusal; last-row completion flip; abandon any-ISSUED refusal; pre-writing
  window guard (lock/content/已出); upsert switch semantics (MERGE_ALL upsert /
  SPLIT_ALL delete); internal endpoint key gating.
- **Required edge cases**: single-item order under SPLIT_ALL (K=1); single-item order
  under MERGE_ALL (K=1 union); re-enter on unlocked 诊断中 without exam-start re-stamp;
  snapshot refresh blocked by ONE signed row among K; backfill of existing rows to the
  full item set.
- **Regression-sensitive areas**: InternalPermitAllConfigTests (new internal path);
  SchemaTests column pins (both ledgers); the 6 converted selectOne suites;
  NumberIssuerPortTests (registration transaction unchanged otherwise).

## Execution Mode

- **Mode**: `SDD`
- **Selection rationale**: 6 task batches across kernel / lumen-system / three
  department ledgers — cross-module dependency chain, schema + contract risk
  indicators present.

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
