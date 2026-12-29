# exam-report — Report Kernel Special-Content Anchors (delta)

## MODIFIED Requirements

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
