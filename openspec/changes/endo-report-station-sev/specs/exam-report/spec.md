# exam-report — Shared Report Domain

## MODIFIED Requirements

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
