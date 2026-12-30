# Spec Delta

## MODIFIED Requirements

### Requirement: Report Instance Lifecycle

The US report surface SHALL expose a per-order report lifecycle owned by the kernel
report domain and served under `/api/v1/us/reports/**` (user rulings 2026-12-02,
coordination doc `us-report-workflow.md` rulings #1/#2). Under the report partition
(report-partition, 2026-12-30) an order carries K ≥ 1 report instances; the lifecycle
is scoped by `repId` within the order — every per-report operation (draft, submit,
print, abandon-adjacent reads) addresses one instance via `orderId + repId`, and list
reads return all of the order's instances. The lifecycle rides the kernel machine
tokens with NO audit chain (US one-level: 提交即签 — 已出 COMPLETED is the terminal
signed state per row): entering the report page ACQUIRES the ORDER-scoped lock and
moves the order REGISTERED/IN_EXAM → IN_DIAGNOSIS (recording the exam-start moment —
the EIS 「首次进报告页置位」counterpart); the enter response carries the order's
instance bundle — existing content for already-written rows, an EMPTY document
`{version:1, sections:[]}` skeleton (findingsText/impression empty — the section area
rides client-driven template apply per the Template Aggregation requirement, never
the enter path) for rows not yet written. Draft saves are full-content PUTs valid
only from the lock owner, addressed to one repId; submit VALIDATES lock ownership
then signs that row (报告医师 = the submitting operator, 诊断时间 = the submit moment)
and flips the ORDER to COMPLETED only when the last unsigned row signs (aggregated
completion per the Document State Machine). Abandon RELEASES the order lock and
returns the order to its 待诊断 token — allowed only while NO row of the order is
已出; once any row has signed, abandon is refused and the order stays 诊断中 until
the remaining rows complete. The lock is single-owner PER ORDER (one operator works
the order's K report tabs): a second enter on a locked order is refused with the
lock owner identity, and re-enter on an unlocked 诊断中 order re-acquires the lock
without re-stamping the exam start. Every lifecycle transition SHALL run the same
server-side validation as its preview twin in the coordination API contract. The
print action extends the lifecycle per the Report Print Action and Archive
requirement below.

Signing a report SHALL queue the versioned PDF archive as a lifecycle consequence
(user ruling 2026-12-09): the submit transaction inserts a new PDF version row (status
PENDING, version = next per instance) and the archive pipeline runs AFTER COMMIT —
never inside the sign transaction (the pipeline is runtime-optional and must not
rollback the sign). The print action accepts a 诊断中 order's 诊断中 row as the
compound 完成-and-print verb: it runs the submit path (lock check, sign that repId,
machine COMPLETED when it is the last unsigned row, lock release, SUBMIT operation
log) inside the print transaction before the COMPLETED → PRINTED flip, so one click
signs, prints and archives. Abandon and unsigned states archive nothing.

#### Scenario: Submit queues the PDF archive after commit

- **WHEN** the operator submits (完成) a report row in 诊断中 while the renderer
  sidecar is reachable
- **THEN** the sign lands (row 已出, signing fields stamped) in the same transaction
  that inserts PDF version row N (status PENDING), and after commit the archive
  pipeline renders and stores the PDF, settling the row ARCHIVED with its url

#### Scenario: Submit signs even when the sidecar is absent

- **WHEN** the operator submits a report row while the renderer sidecar is unreachable
- **THEN** the sign still lands (row 已出), the version row settles FAILED after
  commit, the print view and paper print keep working, and a later 重开修改 → complete
  produces version N+1 that can archive

#### Scenario: Compound print from 诊断中 signs, prints and archives in one click

- **WHEN** `POST /api/v1/us/reports/{orderId}/print` is called for an IN_DIAGNOSIS
  order by the lock owner with a repId whose row is unsigned
- **THEN** the same transaction runs the submit path for that row (sign fields
  stamped, row 已出, machine COMPLETED when it is the last unsigned row, lock
  released, SUBMIT operation log) then the print flip to PRINTED, the print log gains
  its row, and the after-commit pipeline archives PDF version 1

#### Scenario: Entering the report page acquires the order lock and starts the exam

- **WHEN** `POST /api/v1/us/reports/{orderId}/enter` is called for an order whose
  token is REGISTERED or IN_EXAM and whose report rows do not yet exist as content
- **THEN** the response carries the order's instance bundle — K skeletons, each an
  EMPTY document `{version:1, sections:[]}` — and the order token becomes
  IN_DIAGNOSIS with the exam-start moment written

#### Scenario: Re-enter on an unlocked in-diagnosis order re-acquires

- **WHEN** enter is called for an order already 诊断中 whose order lock is free
  (e.g. after an abandon while rows remain unsigned)
- **THEN** the lock is re-acquired, the exam-start moment is NOT re-stamped, and the
  response carries the bundle: written rows return their saved content, unsigned rows
  return skeletons

#### Scenario: A second enter on a locked order is refused with owner identity

- **WHEN** operator B calls enter for an order whose order lock is held by operator A
  (since A's enter)
- **THEN** the response is a lock-conflict error carrying A's identity and the lock
  acquisition moment, and the order token is unchanged

#### Scenario: Draft autosave persists one row's content and returns over-range flags

- **WHEN** the lock owner PUTs the full content jsonb to
  `/api/v1/us/reports/{orderId}/draft` for one repId while the order is IN_DIAGNOSIS
- **THEN** that row's content is persisted verbatim (version checked) and the
  response carries per-measure over-range flags computed server-side from the
  template normals (rule #10: flags only, never a submit blocker)

#### Scenario: Submit signs one row; the order completes on the last row

- **WHEN** the lock owner calls submit for one repId of an IN_DIAGNOSIS order
- **THEN** that row becomes signed (报告医师 = submitting operator, 诊断时间 = submit
  moment) in one transaction; the order stays 诊断中 while any other row is unsigned
  and flips to COMPLETED when this is the last unsigned row
- **AND** a non-owner submit is refused with the lock-conflict error

#### Scenario: Abandon releases the order lock while nothing is signed

- **WHEN** the lock owner calls abandon on an IN_DIAGNOSIS order with NO 已出 row
- **THEN** the order lock is released and the order token returns to its pre-enter
  token (REGISTERED), the report rows and their captured files surviving for the next
  enter

#### Scenario: Abandon is refused once any row has signed

- **WHEN** abandon is called for an IN_DIAGNOSIS order with at least one 已出 row
- **THEN** it is refused with a client error and the order stays 诊断中
- **AND** the remaining unsigned rows complete through re-enter + submit

## ADDED Requirements

### Requirement: Manual Report Partition Adjustment

The kernel SHALL expose whole-partition split and merge services for an order's report
rows, usable ONLY inside the pre-writing window: no row of the order holds the order
lock, no row has content beyond the empty skeleton, and no row is 已出 (the EIS
待诊断-only analog, enforced server-side; the EIS reference merges only pre-diagnosis
reports). Merge folds the absorbed rows' `item_ids` into the kept row and DELETES the
absorbed rows (real rows only — no EIS-style shadow flags); split re-partitions one
row's items into one row per item. Both operations are whole-partition (no partial
single-item carving — re-split covers it), run the exactly-once coverage validation
of the Report Partition Strategy Source requirement, and are strategy-independent:
manual adjustment is always available inside the window regardless of the configured
modality strategy. The operations are available to the department surfaces under the
report perms family.

#### Scenario: Merge collapses unsigned rows into one

- **WHEN** merge is called for an order inside the pre-writing window with K ≥ 2
  rows
- **THEN** one row survives covering the union of all rows' items, the other rows
  are deleted, and the exactly-once coverage invariant holds

#### Scenario: Split expands one row per item

- **WHEN** split is called for an order inside the pre-writing window whose kept row
  covers N items
- **THEN** N rows result, each covering exactly one item, and the exactly-once
  coverage invariant holds

#### Scenario: Adjustment is refused outside the pre-writing window

- **WHEN** split or merge is called for an order where any row holds the order lock,
  carries saved content beyond the empty skeleton, or is 已出
- **THEN** the operation is refused with a client error and every row is unchanged
