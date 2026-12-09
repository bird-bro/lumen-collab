# exam-report Specification

## Purpose
TBD - created by archiving change us-report-workflow-sev. Update Purpose after archive.

## Requirements

<!-- synced from: report-print-template 2026-12-09 -->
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

### Requirement: Report Content Model

The report instance content SHALL be the jsonb document
`{version:1, sections:[{name, measures:[{code,label,unit,normal,value}]}], findingsText,
impression}` — the rep-template content model (archived) extended with the findings-level
free-text field `findingsText` (user ruling #9: 描述统一写所见，逐节文字输入撤场 — the
findings text is the single home for prose outside measure sections; it is NOT modeled as
a pseudo-section). Sections ride the applied template: the writing surface cannot
add/remove/reorder sections (ruling #9 — 添加节/删除节 is template-editor-only), so the
server persists sections as submitted WITHOUT section-structure mutations, and measure
`unit`/`normal` stay the template-defined read-only anchors while `value` is the only
operator-writable field per measure. A content document with an unknown `version` SHALL be
rejected.

#### Scenario: Content document round-trips with findingsText

- **WHEN** a draft content carrying sections measures values, a findingsText prose and an
  impression is saved and re-read
- **THEN** the document returns byte-equal (modulo server-side over-range flag envelope),
  with findingsText and impression intact alongside the template sections

#### Scenario: Unknown content version is rejected

- **WHEN** a draft PUT carries `version` other than 1
- **THEN** the save is rejected with a version error and nothing is persisted

### Requirement: Capture Staging Pool

The capture staging pool (采图临时池, the EIS order_file staging counterpart) SHALL collect
camera-captured frames and uploads as per-order staging files BEFORE they become report
images (user ruling #4: 两段式). Staging files are created via `POST /api/v1/us/captures`
(PNG/JPG, floating-window frames and manual uploads share the one endpoint), listed per
order, and deleted individually. Staging operates as the 免锁旁路: creating/listing/deleting
staging files SHALL NOT require or touch the report lock (the pre-registration capture path
works from the queue before any enter), and entering the report page surfaces the pool for
pasting.

#### Scenario: Staging capture bypasses the report lock

- **WHEN** a capture frame is uploaded for an order whose report lock is held by another
  operator (pre-capture path)
- **THEN** the staging pool accepts the file and lists it for that order — no lock check,
  no token change

#### Scenario: Staging files survive abandon and re-enter

- **WHEN** the report is abandoned after staging captures and the page is re-entered
- **THEN** the staging pool still lists those files, available for pasting

### Requirement: Report Image Paste and Ordering

The report image list (报告贴图) SHALL be the ordered formal set pasted from the staging
pool, each image carrying a `numberNo` sequence that drives the future print layout (user
ruling #5). Pasting (`POST …/images`) from a staging file SHALL be idempotent per
(staging-file, report) pair; unpinning removes the report image WITHOUT deleting the
staging file; deleting a staging file that is already pasted SHALL cascade-remove the pasted
image; reordering (`PUT …/images/order`) SHALL persist the submitted numberNo sequence as
one batch (drag-reorder write-back). The paper image strip and the side panel consume the
one list (ruling #5: 同一数据源).

#### Scenario: Pasting is idempotent per staging file

- **WHEN** the same staging file is pasted twice for one report
- **THEN** the second paste is a no-op returning the existing image — no duplicate row

#### Scenario: Drag reorder persists the batch sequence

- **WHEN** the client submits the reordered image-id list to `PUT …/images/order`
- **THEN** the images renumber 1..N in the submitted order in one transaction, and the
  next read returns the images sorted by the new numberNo

#### Scenario: Deleting a pasted staging file cascades

- **WHEN** a staging file that has been pasted is deleted from the pool
- **THEN** its pasted report image is removed too, and the remaining images renumber
  without gaps

### Requirement: Cross-Order History Read

The report surface SHALL provide the history-compare read (user ruling #7: v1 就要):
`GET /api/v1/us/reports/history?patUid=&name=` returns, for the diagnosis page's side rail,
the patient's historical 已诊断 (COMPLETED) reports (历史检查) and same-name OTHER patients'
COMPLETED reports (同名检查), each entry carrying the list-level fields the compare drawer
needs (patient identity, exam item, report doctor, diagnose moment, accession no) plus a
detail read for the picked reports' content/images. Reads are lock-free.

#### Scenario: History lists this patient's completed reports

- **WHEN** history is queried with the current patient's patUid
- **THEN** every COMPLETED report of that patient returns (any modality order the patient
  owns), newest first, with the compare-drawer list fields

#### Scenario: Same-name query returns other patients sharing the name

- **WHEN** history is queried with a patient name
- **THEN** COMPLETED reports of OTHER patients with the same name return (the current
  patient's own reports excluded), newest first

### Requirement: Template Aggregation for the Writing Surface

The report page's template tree and apply action SHALL be served by the US report surface
aggregating the lumen-system exam-setting template domain over Feign
(`GET /api/v1/us/report-templates?modality=US`): the US service reads the template
content model (sections/measures/normals — the v3 measurement skeleton) PLUS the
template's finding/impression prose pair, and applies a template by returning its
content skeleton TOGETHER WITH the prose pair for the client to rebuild the section
area AND backfill the 影像学所见/影像学意见 textareas (ruling #9 — the server
exposes template content, the writing surface owns the confirm-before-overwrite
dialog; backfill added by rep-temp-content-v3 2026-12-03 — the template's fixed
pair rides the apply so the doctor never retypes it). The enter-path skeleton is
the empty content document — section areas and prose are rebuilt ONLY through the
client-driven apply and never depend on the Feign read. Template reads are
lock-free.

#### Scenario: Template list aggregates from the setting domain

- **WHEN** the template tree is queried with modality US
- **THEN** the response carries the US-visible templates (tree folders + leaves) with
  their content summaries (section count), sourced from the lumen-system template domain

#### Scenario: Applying a template yields the section skeleton

- **WHEN** a template is applied for an order's report
- **THEN** the response carries the template content skeleton (sections with measures
  code/label/unit/normal, empty values) AND the template's finding/impression texts,
  which the client merges into the report content after user confirmation — the
  section area rebuilt with values cleared and findingsText/impression backfilled
  from the pair

### Requirement: Report Perms Seed

The report actions SHALL be permission-gated under the US service URL family with a
deterministic seed: a 报告 action perm family (`us:report:*` — enter/draft/submit/abandon,
capture, image paste/order, history read) bound to the existing 诊断 menu, seeded with
stable ids, re-run as a no-op that never overwrites operator edits (`ON CONFLICT (id) DO
NOTHING`), with application-side sequences kept clear of the seeded ids (the setval-tails
discipline). The admin role SHALL receive the family on seed (the menu-create auto-grant
ruling lives in the RoleService family).

#### Scenario: Seed grants the report family to admin and re-runs clean

- **WHEN** the perms seed migration applies twice
- **THEN** the first application inserts the `us:report:*` family bound to the 诊断 menu
  with admin granted; the second is a no-op preserving any operator edits

<!-- synced from: report-print-template 2026-12-09 -->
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
