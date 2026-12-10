# Spec Delta — exam-report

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

Signing a report SHALL queue the versioned PDF archive as a lifecycle consequence
(user ruling 2026-12-09): the submit transaction inserts a new PDF version row (status
PENDING, version = next per instance) and the archive pipeline runs AFTER COMMIT —
never inside the sign transaction (the pipeline is runtime-optional and must not
rollback the sign). The print action accepts a 诊断中 (IN_DIAGNOSIS) report as the
compound 完成-and-print verb: it runs the submit path (lock check, sign, machine
COMPLETED, lock release, SUBMIT operation log) inside the print transaction before the
COMPLETED → PRINTED flip, so one click signs, prints and archives. Abandon and
unsigned states archive nothing.

#### Scenario: Submit queues the PDF archive after commit

- **WHEN** the operator submits (完成) a report in 诊断中 while the renderer sidecar is
  reachable
- **THEN** the sign lands (COMPLETED, signing fields stamped) in the same transaction
  that inserts PDF version row N (status PENDING), and after commit the archive
  pipeline renders and stores the PDF, settling the row ARCHIVED with its url

#### Scenario: Submit signs even when the sidecar is absent

- **WHEN** the operator submits a report while the renderer sidecar is unreachable
- **THEN** the sign still lands (COMPLETED), the version row settles FAILED after
  commit, the print view and paper print keep working, and a later 重开修改 → complete
  produces version N+1 that can archive

#### Scenario: Compound print from 诊断中 signs, prints and archives in one click

- **WHEN** `POST /api/v1/us/reports/{orderId}/print` is called for an IN_DIAGNOSIS
  report by the lock owner
- **THEN** the same transaction runs the submit path (sign fields stamped, machine
  COMPLETED, lock released, SUBMIT operation log) then the print flip to PRINTED, the
  print log gains its row, and the after-commit pipeline archives PDF version 1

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

### Requirement: Report Print Action and Archive

The report surface SHALL expose the print action and archive read under
`/api/v1/us/reports/{orderId}/print*`. The print action is allowed on a 诊断中 report
(the compound 完成-and-print verb, lock owner only) and on signed reports (instance
status COMPLETED or PRINTED); it records a print log row (template resolved per the
print-template binding rules, operator, time) and transitions COMPLETED → PRINTED on
the first print — for a 诊断中 input the sign lands first in the same transaction.
Reprinting is allowed from PRINTED (status unchanged); each print appends its own log
row. The print action no longer queues PDF archive generation — the archive rides the
sign event (see the Versioned PDF Archive requirement), and a signed report's content
is frozen, so prints reuse the existing archive. The print VIEW (resolved template +
report data, no status change) is allowed on COMPLETED and PRINTED. The print log
keeps print history only: its archive status and url columns are dormant for new rows
(left null; not dropped). The instance SHALL record the applied writing-template id
(repTempId, additive column) whenever a template is applied on the writing surface —
the input of the print-template resolution chain; reports written without an applied
template leave it null and print resolution falls to the default template.

#### Scenario: First print flips a signed report to PRINTED

- **WHEN** `POST /api/v1/us/reports/{orderId}/print` is called for a COMPLETED report
- **THEN** a print log row is created (resolved template id, operator, print time) and
  the instance status becomes PRINTED in the same transaction, with NO new PDF version
  row (the signed content is frozen; the existing archive is reused)

#### Scenario: Print on an unsigned report is refused

- **WHEN** the print action is called while the report is REGISTERED / IN_EXAM (not
  yet entered) or has no instance
- **THEN** the response is a validation error, no log row is created, and the status is
  unchanged (a 诊断中 report is NOT refused — it is the compound 完成-and-print verb,
  see the lifecycle requirement)

#### Scenario: Compound print from 诊断中 by a non-owner is refused

- **WHEN** the print action is called for an IN_DIAGNOSIS report by an operator who is
  not the lock owner
- **THEN** the response is the lock-conflict error with the owner identity, no sign, no
  log row, and the status is unchanged

#### Scenario: Reprint appends a log row without changing status

- **WHEN** the print action is called for a PRINTED report
- **THEN** a new print log row is appended and the instance status remains PRINTED

#### Scenario: Print view reads without side effects

- **WHEN** `GET /api/v1/us/reports/{orderId}/print-view` is called for a COMPLETED or
  PRINTED report
- **THEN** the response carries the resolved template config and the full report print
  data (patient strip fields, content, over-range flags, images in sequence, signing
  fields), no log row is created, and the status is unchanged

#### Scenario: Print log carries the archive reference

- **WHEN** the print log is read after any post-deploy print
- **THEN** the rows carry operator, time and resolved template id, and the archive
  status/url columns answer null (the log's archive face is dormant by design — the
  reference lives on the PDF version chain, see the Versioned PDF Archive requirement)

#### Scenario: Applied template id is recorded for print resolution

- **WHEN** the operator applies a writing template on the report page and the draft is
  saved
- **THEN** the instance stores that template's id (repTempId); applying a different
  template later overwrites it with the latest one

#### Scenario: Print resolution survives multi-item orders

- **WHEN** an order carries several exam items (e.g. 心脏 + 腹部常规) and its single
  report has a recorded repTempId
- **THEN** print resolution uses that one template chain — no per-item ambiguity exists

## ADDED Requirements

### Requirement: Versioned PDF Archive

Every report instance SHALL keep a versioned PDF archive chain: each sign (submit,
including the compound-print sign) inserts one version row — 1-based version per
instance, archive status (PENDING / ARCHIVED / FAILED), pdf url, trigger source
(SUBMIT / COMPOUND_PRINT), operator and generated time — in the department schema,
sibling of the print log. The after-commit pipeline renders the report through the
print pipeline and settles the row ARCHIVED with its url, or FAILED on any degrade
(null template config, null shell, sidecar unreachable, storage error) — a degrade
never fails the sign transaction. Prior versions are immutable history: a re-sign
after 修改报告 (recall → edit → complete) appends version N+1 and never rewrites or
deletes earlier rows. The newest ARCHIVED version is readable via
`GET /api/v1/us/reports/{orderId}/pdf-archive/latest` (null when nothing archived —
the honest absence); the read requires the report perms family and carries no side
effects.

#### Scenario: Re-completion appends a new version and keeps history

- **WHEN** a signed report is recalled via 修改报告, edited, and completed again
- **THEN** a new version row N+1 is inserted and archived after commit, and version N
  and all earlier rows remain unchanged with their original urls

#### Scenario: Latest archive read answers the newest archived version

- **WHEN** `GET /api/v1/us/reports/{orderId}/pdf-archive/latest` is called for a report
  whose latest version is ARCHIVED
- **THEN** the response carries the version number, pdf url, status ARCHIVED and
  generated time, and nothing is written

#### Scenario: Nothing archived answers null

- **WHEN** the latest-version read is called for a report with no ARCHIVED version
  (never signed, or every version FAILED)
- **THEN** the response is null (没有数据不要显示) with no error

#### Scenario: Version rows are per instance and ordered

- **WHEN** a report's version rows are listed by version
- **THEN** versions are consecutive from 1 with one row per sign event, each carrying
  its trigger source, operator and generated time
