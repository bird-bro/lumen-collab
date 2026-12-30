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

<!-- synced from: endo-report-station-sev 2026-12-29 (the department-neutral table names) -->

### Requirement: Capture Staging Pool

The capture staging pool (采图临时池, the EIS order_file staging counterpart) SHALL collect
camera-captured frames, uploads, and camera recordings as per-order staging files BEFORE they
become report images (user ruling #4: 两段式). Staging files are created via
`POST /api/v1/us/captures` (PNG/JPG images and WebM recordings share the one endpoint; WebM
uploads may carry a client-generated `uploadId`), listed per order, and deleted individually.
When an `uploadId` is supplied, the same `orderId + uploadId` retry SHALL return the original
pool row instead of creating a duplicate — even if the first server write succeeded but its
response was lost. Staging operates as the 免锁旁路: creating/listing/deleting
staging files SHALL NOT require or touch the report lock (the pre-registration capture path
works from the queue before any enter), and entering the report page surfaces the pool for
pasting. Staging rows live in the department-neutral `exam_capture_file` table (the physical
name is department-neutral since endo-report-station-sev; the endpoint paths remain
department-prefixed).

#### Scenario: Staging capture bypasses the report lock

- **WHEN** a capture frame is uploaded for an order whose report lock is held by another
  operator (pre-capture path)
- **THEN** the staging pool accepts the file and lists it for that order — no lock check,
  no token change

#### Scenario: Staging files survive abandon and re-enter

- **WHEN** the report is abandoned after staging captures and the page is re-entered
- **THEN** the staging pool still lists those files, available for pasting

#### Scenario: WebM recording enters the staging pool

- **WHEN** a `.webm` recording is uploaded for an existing order
- **THEN** the pool persists it with `video/webm`, stores the bytes under `/profile/captures`,
  and returns it in the order's pool list

#### Scenario: A response-lost recording retry is idempotent

- **WHEN** the same `orderId + uploadId` recording is submitted more than once
- **THEN** the endpoint returns the original pool item and `exam_capture_file` contains
  exactly one row for that key

### Requirement: Report Image Paste and Ordering

The report image list (报告贴图) SHALL be the ordered formal set pasted from image-type staging
pool files, each image carrying a `numberNo` sequence that drives the future print layout (user
ruling #5). Pasting (`POST …/images`) from a staging file SHALL be idempotent per
(staging-file, report) pair; unpinning removes the report image WITHOUT deleting the staging
file; deleting a staging file that is already pasted SHALL cascade-remove the pasted image;
reordering (`PUT …/images/order`) SHALL persist the submitted numberNo sequence as one batch
(drag-reorder write-back). The paper image strip and the side panel consume the one list
(ruling #5: 同一数据源). Video captures SHALL remain pool-only assets and SHALL NOT enter the
formal image set, print layout, or PDF archive. Formal images live in the department-neutral
`exam_report_image` table (physical name department-neutral since endo-report-station-sev).

A paste request MAY carry a lesion-tag snapshot (tag name, color token, and dot coordinates);
the snapshot SHALL persist on the image row at paste time — an archival copy, never a live
join to the setting-side tag config, so later config edits/deletes cannot mutate pasted
reports. A paste without a tag (「不标记」) leaves the snapshot columns null. Re-selecting a
tag on a pasted image (`PUT …/images/{id}/tag`) SHALL overwrite the snapshot in one update
under the draft-save envelope (IN_DIAGNOSIS + lock owner); the tag columns ride null for
every US-station image (additive columns, US behavior unchanged).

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

#### Scenario: A video capture cannot be pasted

- **WHEN** a video capture is submitted to the paste endpoint
- **THEN** the request is refused and no `exam_report_image` row is created

#### Scenario: Paste persists the lesion-tag snapshot

- **WHEN** an image is pasted carrying a tag snapshot (name/color/coordinates)
- **THEN** the image row stores the snapshot as given, and later edits to the setting-side
  tag config do not alter it

#### Scenario: Tag re-select overwrites the snapshot under the lock envelope

- **WHEN** the lock owner re-selects a tag (or clears to 不标记) on a pasted image while
  the report is IN_DIAGNOSIS
- **THEN** the snapshot columns update (or null out) in one transaction; a non-owner or a
  signed report is refused with the draft-save error contract

### Requirement: Cross-Order History Read

The report surface SHALL provide the history-compare read (user ruling #7: v1 就要):
`GET /api/v1/us/reports/history?patUid=&name=` returns, for the diagnosis page's side rail,
the patient's historical 已诊断 (COMPLETED) reports (历史检查) and same-name OTHER patients'
COMPLETED reports (同名检查), each entry carrying the list-level fields the compare drawer
needs (patient identity, exam item, report doctor, diagnose moment, 检查时间, accession no)
plus a detail read for the picked reports' content/images. Reads are lock-free.

The endpoint SHALL accept two optional query parameters `bookingStart` and `bookingEnd`
(`yyyy-MM-dd`, day granularity): when both are present, results are restricted to reports
whose order's `booking_time` (检查时间锚) falls within the inclusive window
`[bookingStart 00:00:00, bookingEnd 23:59:59]`; absent parameters leave the result unbounded
by booking time (current behavior). The window applies to whichever mode the request takes
(own-mode and same-name alike); the 历史检查 drawer does not send it. Every returned entry
carries `bookingTime` — the report's order 检查时间 (additive response field).

#### Scenario: History lists this patient's completed reports

- **WHEN** history is queried with the current patient's patUid
- **THEN** every COMPLETED report of that patient returns (any modality order the patient
  owns), newest first, with the compare-drawer list fields

#### Scenario: Same-name query returns other patients sharing the name

- **WHEN** history is queried with a patient name
- **THEN** COMPLETED reports of OTHER patients with the same name return (the current
  patient's own reports excluded), newest first

#### Scenario: Booking window bounds the result inclusively

- **WHEN** same-name history is queried with `bookingStart=2026-12-01&bookingEnd=2026-12-07`
- **THEN** only COMPLETED same-name reports whose order booking_time falls within
  2026-12-01 00:00:00 through 2026-12-07 23:59:59 return (reports booked on 12-01 or
  12-07 itself included, 11-30 and 12-08 excluded), newest first

#### Scenario: Absent booking params keep current behavior

- **WHEN** history is queried without bookingStart/bookingEnd
- **THEN** results are unbounded by booking time, identical to the pre-parameter behavior
  (regression guard)

#### Scenario: Rows carry the booking time

- **WHEN** history rows return in either mode
- **THEN** each entry carries bookingTime (the order's 检查时间) alongside the existing
  list-level fields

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
template leave it null and print resolution falls to the default template. The print
view SHALL fill the sketch slot (the 部位标识图 seam reserved since stage C) from the
instance's stored sketch snapshot URL when present, and leave it null otherwise
(没有数据不要显示 — an endo report without a base-map sketch rides null; US reports
always do).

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

#### Scenario: Print view fills the sketch slot only when a snapshot exists

- **WHEN** the print view is built for a report whose instance carries a sketch snapshot
  URL, and for one whose instance does not
- **THEN** the first print data carries the sketch (url as stored) and the second leaves
  the sketch null — no placeholder, no fabricated image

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
deletes earlier rows. The newest version row of ANY archive status is readable via
`GET /api/v1/us/reports/{orderId}/pdf-archive/latest` (newest by version desc; null
only when the report has no version rows at all — never signed): the face carries
the row's version, archive status and generated time, and `pdfUrl` only when that
row is ARCHIVED — a PENDING or FAILED newest row answers a null url and never
substitutes an older archived version's url (the download entry treats the absence
as no current PDF; user ruling 2026-12-10). The read requires the report perms
family and carries no side effects.

A post-sign pathology backfill (endo域, see `endo-pathology`) SHALL append a version
row the same way, with trigger source PATHOLOGY_BACKFILL — one row per successful
backfill, same insert-and-settle discipline as the sign-time chain (the ruling: the
archived PDF follows the page content, 回填后自动出新版本).

#### Scenario: Re-completion appends a new version and keeps history

- **WHEN** a signed report is recalled via 修改报告, edited, and completed again
- **THEN** a new version row N+1 is inserted and archived after commit, and version N
  and all earlier rows remain unchanged with their original urls

#### Scenario: Latest archive read answers the newest archived version

- **WHEN** `GET /api/v1/us/reports/{orderId}/pdf-archive/latest` is called for a report
  whose newest version row is ARCHIVED
- **THEN** the response carries that row's version number, pdf url, status ARCHIVED and
  generated time, and nothing is written

#### Scenario: A pending newest row answers a null url and never an older url

- **WHEN** the newest version row is PENDING (the after-commit render is still in
  flight) while an older version of the same report is ARCHIVED
- **THEN** the response carries the newest row's version number, status PENDING and
  generated time with a null pdf url — the older archived version's url is never
  returned as a substitute

#### Scenario: A failed newest row answers a null url with no fallback

- **WHEN** the newest version row settled FAILED while an older version of the same
  report is ARCHIVED
- **THEN** the response carries the newest row's version number, status FAILED and
  generated time with a null pdf url — the older archived version's url is never
  returned as a substitute

#### Scenario: Nothing archived answers null

- **WHEN** the latest-version read is called for a report with no version rows at all
  (never signed)
- **THEN** the response is null (没有数据不要显示) with no error

#### Scenario: Version rows are per instance and ordered

- **WHEN** a report's version rows are listed by version
- **THEN** versions are consecutive from 1 with one row per sign event, each carrying
  its trigger source, operator and generated time

#### Scenario: Backfill appends a PATHOLOGY_BACKFILL version

- **WHEN** a post-sign pathology backfill succeeds on a signed report
- **THEN** one version row with trigger PATHOLOGY_BACKFILL is appended after commit and
  settled by the same pipeline — earlier rows untouched

### Requirement: Record Doctor Selection and Identity

The report surface SHALL carry an explicit 记录医生 (record doctor) as report-instance
operator metadata, separate from the report content document. The selection rides the user uid
only; display names are resolved server-side.

`GET /api/v1/us/reports/record-doctor-options` SHALL return the enabled users eligible to be
selected as a report workbench record doctor. `PUT
/api/v1/us/reports/{orderId}/record-doctor` SHALL accept a selected uid and persist it only
when the report is IN_DIAGNOSIS and the caller owns the report lock; the update SHALL append a
dedicated operation-log row carrying the old and new identities. The instance view SHALL
expose `recordBy`, `recordByName`, and `signedByName`.

While a report is unsigned and no explicit selection exists, the picker SHALL treat the current
operator as the default. Submit SHALL stamp the explicit selection when present and SHALL fall
back to the submitting operator when absent, so every signed report carries a record doctor.
Abandon SHALL clear an explicit selection; reopening a signed report SHALL preserve it. Report
print data SHALL resolve `recordDoctor` and the record doctor's signature image; an absent
signature image degrades to the name text.

#### Scenario: The doctor picker reads workbench-eligible users

- **WHEN** a doctor opens the report workbench and requests record-doctor options
- **THEN** the endpoint returns enabled eligible users without requiring
  user-management-list permission

#### Scenario: The lock owner selects a record doctor

- **WHEN** the lock owner puts a selected record-doctor uid on an IN_DIAGNOSIS report
- **THEN** the instance stores that uid, returns backend-resolved `recordByName`, and the
  operation log gains a record-doctor change row

#### Scenario: A non-owner cannot change the record doctor

- **WHEN** a doctor who is not the lock owner puts a record-doctor uid
- **THEN** the update is refused with the lock-conflict shape and the report is unchanged

#### Scenario: A signed report cannot change its record doctor

- **WHEN** a record-doctor update is put on a COMPLETED or PRINTED report
- **THEN** the update is refused and the persisted record doctor is unchanged

#### Scenario: Submit keeps the explicit record doctor

- **WHEN** the lock owner submits a report whose `recordBy` was explicitly selected
- **THEN** the signed report keeps that selected record doctor and its backend-resolved name

#### Scenario: Submit falls back to the submitting operator

- **WHEN** the lock owner submits a report without an explicit record-doctor selection
- **THEN** the signed report records the submitting operator as the record doctor

#### Scenario: Abandon clears the record doctor

- **WHEN** the lock owner abandons an IN_DIAGNOSIS report with an explicit record doctor
- **THEN** `recordBy` returns to null and the report content, staging pool, and images survive

#### Scenario: Reopen preserves the record doctor

- **WHEN** a signed report is reopened for correction
- **THEN** the previously selected record doctor remains editable on the recalled report

#### Scenario: Print fills the record doctor slot

- **WHEN** print data is assembled for a report with a record doctor
- **THEN** the signing map carries `recordDoctor` as the backend-resolved name and
  `recordDoctorSig` as that user's signature path when present

<!-- synced from: us-template-personal-sev 2026-12-18 -->

### Requirement: Personal Template Tree

The US report surface SHALL expose the caller's personal template tree at
`GET /api/v1/us/report-templates/personal/tree?modality=US`, gated by `us:report:enter`.
A blank modality SHALL refuse. The existing public aggregation endpoints SHALL remain
unchanged.

#### Scenario: The personal tree lists only the caller's rows

- **WHEN** the operator requests the personal tree
- **THEN** the response contains only `type=2` rows whose `owner_uid` is the caller's uid,
  nested by folder, with section counts on structured leaves

#### Scenario: The personal tree degrades to empty

- **WHEN** the setting domain is unavailable
- **THEN** the response is an empty tree rather than a refusal

### Requirement: Personal Template Apply

The US report surface SHALL apply one owned personal template at
`GET /api/v1/us/report-templates/personal/{id}/content`, gated by `us:report:enter`.
A structured template SHALL return its section skeleton with empty values; a prose template
SHALL return an empty section skeleton. Both SHALL carry the prose pair. Missing, foreign,
folder, and dead templates SHALL fail closed.

#### Scenario: Applying a structured personal template rebuilds the skeleton

- **WHEN** the operator applies an owned structured personal template
- **THEN** the response carries empty-value sections plus the template's prose pair

#### Scenario: Applying a prose personal template backfills the prose pair

- **WHEN** the operator applies an owned prose personal template
- **THEN** the response carries an empty section skeleton plus the template's prose pair

#### Scenario: A foreign or missing personal template fails closed

- **WHEN** the operator applies a template that is not an owned live leaf
- **THEN** the response refuses without fabricating a skeleton

### Requirement: Save Current Report As Personal Template

The US report surface SHALL create one owned personal template leaf at
`POST /api/v1/us/report-templates/personal`, gated by `us:report:draft`. The save SHALL
carry the section skeleton and 影像学所见/影像学意见 pair; the owner SHALL come from the
JWT. The setting domain SHALL validate modality, parent, and content.

#### Scenario: Saving the current report creates a personal template

- **WHEN** the report operator saves a template with a name, optional owned folder, prose
  pair, and optional non-empty v3 sections
- **THEN** the response carries the new template id and the stored row is owned by the
  operator

#### Scenario: Save fails closed

- **WHEN** the setting domain is unavailable or refuses the parent/content
- **THEN** the report surface returns the business refusal and never reports success

### Requirement: Template Expand Keys for the Writing Surface

The US report surface SHALL expose
`GET /api/v1/us/report-templates/expand-keys?orderId=&modality=` returning the
public folder ids the writing surface's template tree should expand for that
order: the US service resolves the order's `exam_items` item ids and delegates to
the lumen-system internal expand-keys read over Feign. The answer mirrors the
internal one — an empty list on an unknown order, items without resolvable
anchors, or a degraded Feign read; it never errors the page. The endpoint is
read-only; template reads stay lock-free.

#### Scenario: Expand keys resolve from the order's exam items

- **WHEN** the expand keys are queried with an order whose exam items' body
  parts have anchored public folders
- **THEN** the response lists the hit folders with their folder ancestors and
  immediate child folders

#### Scenario: Degraded resolution answers an empty list

- **WHEN** the order is unknown, its items resolve no anchors, or the internal
  read degrades
- **THEN** the response is an empty list and the page falls back to its own
  default expansion

### Requirement: Multi-Report Compare Read

The US report surface SHALL provide a multi-report compare read for arbitrary signed reports:
`GET /api/v1/us/reports/compare/candidates` SHALL page `COMPLETED` and `PRINTED` reports
across patients and orders with the compare-list identity and exam metadata; optional filters
are a `keyword` OR-match over patient name, accession number, patient ID, and card number, an
`examItemName` contains match, and an inclusive `bookingStart`/`bookingEnd` day window over the
order's `bookingTime`. Results SHALL sort by `signedAt` descending, then `id` descending.
`GET /api/v1/us/reports/compare/{reportId}` SHALL return one signed report's full content and
paste list using the existing history-detail response shape. Both reads SHALL be lock-free,
side-effect-free, and gated by `us:report:history`. Unsigned or missing reports SHALL refuse the
not-found shape. The existing cross-order history read and its `COMPLETED`-only contract remain
unchanged.

#### Scenario: Candidates search signed reports across patients

- **WHEN** the operator requests compare candidates without a patient or same-name scope
- **THEN** the paged response contains only `COMPLETED` and `PRINTED` reports from any patient,
  newest diagnosed first, each carrying report/order identity, patient snapshot fields, exam
  item name, accession number, booking time, signing fields, and the report status token

#### Scenario: Candidate filters narrow the page

- **WHEN** the request carries a keyword, exam item text, and a complete booking date window
- **THEN** the candidate page matches the OR keyword predicate, the exam item contains
  predicate, and the inclusive booking-time window

#### Scenario: One-sided booking dates do not filter

- **WHEN** only one of `bookingStart` or `bookingEnd` is supplied
- **THEN** the booking window is not applied

#### Scenario: Compare detail reads a signed report

- **WHEN** the compare detail is requested for a `COMPLETED` or `PRINTED` report
- **THEN** the response returns that report's content document and its paste list in
  `numberNo` ascending order without touching the report lock or status

#### Scenario: Compare detail refuses an unsigned or missing report

- **WHEN** the compare detail is requested for a missing, `REGISTERED`, `IN_EXAM`, or
  `IN_DIAGNOSIS` report
- **THEN** the response is the not-found business-error shape and no report data is returned

### Requirement: Critical-Value Reporting

The US report surface SHALL report one live critical-value event per report at
`POST /api/v1/us/reports/{orderId}/critical-value`, carrying a doctor-entered critical
description. The server SHALL trim the text, refuse blank input, cap it at 255 characters, and
store it verbatim as the display/history snapshot. A CANCELLED order, missing/dead report, live
report lock held by another operator, or already-CONFIRMED event SHALL refuse the report. A new
report SHALL supersede a live REPORTED or CANCELLED event.

#### Scenario: The operator reports a critical value

- **WHEN** an authorized operator reports a non-blank description for an actionable report
- **THEN** the service stores one live REPORTED event with that description and reporter/time,
  returns the instance view carrying the event, and appends a REPORT operation

#### Scenario: A reported description can be corrected before confirmation

- **WHEN** the same actionable report already has a live REPORTED event and the operator
  reports another non-blank description
- **THEN** the prior event is soft-deleted, the new event becomes live REPORTED, and both the
  supersede and report actions remain auditable through the operation log

#### Scenario: A confirmed event requires explicit revocation first

- **WHEN** an operator reports a description while the report already has a live CONFIRMED
  event
- **THEN** the service refuses direct replacement without creating or replacing the event

#### Scenario: Blank input is refused

- **WHEN** the request omits the description or trims to blank
- **THEN** the service refuses and stores no event

### Requirement: Critical-Value Confirmation

The US report surface SHALL confirm the live REPORTED event at
`POST /api/v1/us/reports/{orderId}/critical-value/confirm`. Confirmation SHALL stamp the
confirmer and confirmation time and transition the live event to CONFIRMED. A CANCELLED order,
missing/dead report, or absent REPORTED event SHALL refuse.

#### Scenario: Clinical receipt is confirmed

- **WHEN** an authorized operator confirms a live REPORTED event
- **THEN** the event becomes CONFIRMED with confirmer/time, the response carries the instance
  view, and a CONFIRM operation is appended

#### Scenario: Confirming without a live report refuses

- **WHEN** the report has no live event or its live event is already CONFIRMED
- **THEN** the service refuses without mutating the event

### Requirement: Critical-Value Revocation

The US report surface SHALL revoke a live REPORTED or CONFIRMED event at
`POST /api/v1/us/reports/{orderId}/critical-value/cancel`. Revocation SHALL set the live event
to CANCELLED and stamp the canceller/time without erasing the description or the prior
report/confirm audit pairs. A CANCELLED event SHALL allow a later new live report. A missing
live event, another live CANCELLED event, CANCELLED order, missing/dead report, or another
operator's report lock SHALL refuse.

#### Scenario: A reported event is revoked

- **WHEN** an authorized operator cancels a live REPORTED event
- **THEN** the event becomes CANCELLED with canceller/time, the response carries the instance
  view, and a CANCEL operation is appended

#### Scenario: A confirmed event is revoked

- **WHEN** an authorized operator cancels a live CONFIRMED event
- **THEN** the event becomes CANCELLED while retaining its confirmation audit pair, and a
  CANCEL operation is appended

#### Scenario: A cancelled event permits a new report

- **WHEN** an operator reports a new description after the live event is CANCELLED
- **THEN** the cancelled event is soft-deleted, the new event becomes live REPORTED, and the
  operation log retains both actions

#### Scenario: Nothing cancellable refuses

- **WHEN** the report has no live event or its live event is already CANCELLED
- **THEN** the service refuses without mutating the event

### Requirement: Critical-Value Instance Projection

Every report instance view SHALL carry `criticalValue` as the live event projection or null.
The projection SHALL include id, description snapshot, state, reporter/time, and, when confirmed or cancelled, the corresponding confirmer/canceller
pair.

#### Scenario: A report without a critical value projects null

- **WHEN** an instance view is built for a report with no live event
- **THEN** `criticalValue` is null

#### Scenario: The live event projects audit metadata

- **WHEN** an instance view is built for a REPORTED or CONFIRMED event
- **THEN** the projection carries the event state and the REPORTED/CONFIRMED/CANCELLED audit pair
