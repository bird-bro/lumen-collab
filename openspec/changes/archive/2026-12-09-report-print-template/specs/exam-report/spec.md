# exam-report Specification (DELTA)

## MODIFIED Requirements

### Requirement: Report Instance Lifecycle

The US report surface SHALL expose a per-order report instance lifecycle owned by the
kernel report domain and served under `/api/v1/us/reports/**` (user rulings 2026-12-02,
coordination doc `us-report-workflow.md` rulings #1/#2). The lifecycle rides the kernel
machine tokens with NO audit chain (US one-level: 提交即签 — 已诊断 COMPLETED is the
terminal signed state): entering the report page ACQUIRES the report lock and moves the
order REGISTERED/IN_EXAM → IN_DIAGNOSIS (recording the exam-start moment — the EIS
「首次进报告页置位」counterpart); draft saves are full-content PUTs valid only from the
lock owner; submit VALIDATES lock ownership then transitions IN_DIAGNOSIS → COMPLETED,
stamping the signing fields (报告医师 = the submitting operator, 诊断时间 = the submit
moment); abandon RELEASES the lock and returns the order to its 待诊断 token. The lock is
single-owner: a second enter on a locked order is refused with the lock owner identity.
Every lifecycle transition SHALL run the same server-side validation as its preview twin
in the coordination API contract. The print action extends the lifecycle per the Report
Print Action and Archive requirement below.

#### Scenario: Entering the report page acquires the lock and starts the exam

- **WHEN** `POST /api/v1/us/reports/{orderId}/enter` is called for an order whose token is
  REGISTERED or IN_EXAM and whose report instance does not yet exist
- **THEN** the response carries a report instance skeleton whose content is the EMPTY
  document `{version:1, sections:[]}` (findingsText/impression empty — the section area
  rides client-driven template apply per the Template Aggregation requirement, never the
  enter path) and the order token becomes IN_DIAGNOSIS with the exam-start moment written

#### Scenario: A second enter on a locked report is refused with owner identity

- **WHEN** operator B calls enter for an order whose report lock is held by operator A
  (since A's enter)
- **THEN** the response is a lock-conflict error carrying A's identity and the lock
  acquisition moment, and the order token is unchanged

#### Scenario: Draft autosave persists content and returns over-range flags

- **WHEN** the lock owner PUTs the full content jsonb to
  `/api/v1/us/reports/{orderId}/draft` while the order is IN_DIAGNOSIS
- **THEN** the content is persisted verbatim (version checked) and the response carries
  per-measure over-range flags computed server-side from the template normals (rule #10:
  flags only, never a submit blocker)

#### Scenario: Submit signs the report and completes the order

- **WHEN** the lock owner calls submit on an IN_DIAGNOSIS order
- **THEN** the report becomes signed (报告医师 = submitting operator, 诊断时间 = submit
  moment) and the order token becomes COMPLETED in one transaction; a non-owner submit is
  refused with the lock-conflict error

#### Scenario: Abandon releases the lock back to the queue

- **WHEN** the lock owner calls abandon on an IN_DIAGNOSIS order
- **THEN** the lock is released and the order token returns to its pre-enter token
  (REGISTERED), the report instance and its captured files surviving for the next enter

## ADDED Requirements

### Requirement: Report Print Action and Archive

The report surface SHALL expose the print action and archive read under
`/api/v1/us/reports/{orderId}/print*`. The print action is allowed only on a signed
report (instance status COMPLETED or PRINTED); it records a print log row (template
resolved per the print-template binding rules, operator, time), transitions
COMPLETED → PRINTED on the first print, and queues PDF archive generation through the
print pipeline. Reprinting is allowed from PRINTED (status unchanged); each print
appends its own log row. The print VIEW (resolved template + report data, no status
change) is allowed on COMPLETED and PRINTED. Archived PDFs are referenced from the
print log; the latest archive URL is readable with the log. The instance SHALL record
the applied writing-template id (repTempId, additive column) whenever a template is
applied on the writing surface — the input of the print-template resolution chain;
reports written without an applied template leave it null and print resolution falls
to the default template.

#### Scenario: First print flips a signed report to PRINTED

- **WHEN** `POST /api/v1/us/reports/{orderId}/print` is called for a COMPLETED report
- **THEN** a print log row is created (resolved template id, operator, print time), the
  instance status becomes PRINTED in the same transaction, and PDF archive generation
  is queued

#### Scenario: Print on an unsigned report is refused

- **WHEN** the print action is called while the report is not signed (status
  REGISTERED / IN_EXAM / IN_DIAGNOSIS or no instance)
- **THEN** the response is a validation error, no log row is created, and the status is
  unchanged

#### Scenario: Reprint appends a log row without changing status

- **WHEN** the print action is called for a PRINTED report
- **THEN** a new print log row is appended (the archive may regenerate), and the
  instance status remains PRINTED

#### Scenario: Print view reads without side effects

- **WHEN** `GET /api/v1/us/reports/{orderId}/print-view` is called for a COMPLETED or
  PRINTED report
- **THEN** the response carries the resolved template config and the full report print
  data (patient strip fields, content, over-range flags, images in sequence, signing
  fields), no log row is created, and the status is unchanged

#### Scenario: Print log carries the archive reference

- **WHEN** the print log is read after a print whose archive succeeded
- **THEN** the newest row carries the archived PDF URL; rows for prints whose archive
  failed carry the failure state instead

#### Scenario: Applied template id is recorded for print resolution

- **WHEN** the operator applies a writing template on the report page and the draft is
  saved
- **THEN** the instance stores that template's id (repTempId); applying a different
  template later overwrites it with the latest one

#### Scenario: Print resolution survives multi-item orders

- **WHEN** an order carries several exam items (e.g. 心脏 + 腹部常规) and its single
  report has a recorded repTempId
- **THEN** print resolution uses that one template chain — no per-item ambiguity exists
