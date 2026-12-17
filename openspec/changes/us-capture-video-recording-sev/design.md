# Design: us-capture-video-recording-sev

## Decisions

- `us_capture_file` is generic enough through `mime` to hold both image and video assets; a separate video table would duplicate the same lifecycle.
- The existing `POST /api/v1/us/captures` remains the single capture write surface. WebM is an additive accepted extension, not a new API path.
- Paste is the formal boundary into report images; it must validate `image/*` in addition to ownership.
- The capture pool remains lock-free. Video upload/delete never read or mutate `us_report.lock_*`.

## Storage

Use `FileUtils.uploadFile` unchanged. The browser supplies a `.webm` original filename; the server keeps UUID renaming and date folders. The persisted `mime` is `video/webm`.

## Boundary

`UsReportImageServiceImpl.paste` checks MIME after capture existence/ownership. A `video/*` row answers A0400 with `视频不参与报告贴图` and writes no report image.

## Retry Boundary

A recorded upload may carry a client-generated `uploadId` (UUID). Before storage, the service
looks up `(order_id, upload_id)`. A partial unique index is the concurrency backstop; a
`DuplicateKeyException` re-reads and returns the authoritative row. The response returns the
same `uploadId`. Without an `uploadId`, image uploads retain the existing non-idempotent
behavior.
