# Proposal: us-capture-video-recording-sev

## Why

The US diagnosis flow needs camera video capture, but the capture endpoint currently accepts only PNG/JPG and the paste boundary cannot stop a video capture from entering the formal image set.

## What Changes

- Extend the existing capture staging pool to accept WebM recordings and persist `video/webm`.
- Support an optional client `uploadId` so a response-lost recording retry is idempotent.
- Raise the transport multipart ceiling so a short WebM recording can reach the endpoint.
- Reject non-image captures at the report paste boundary so videos never enter `us_report_image`.
- Add API tests for WebM upload/list/delete, `uploadId` retry deduplication, and video paste refusal.

## Affected Stacks

- backend

## Depends-On

- coordination: `us-capture-video-recording`

## Scope

- In scope: `POST/GET/DELETE /api/v1/us/captures` WebM and `uploadId` behavior; paste MIME guard; multipart transport ceiling; affected backend tests.
- Out of scope: video transcoding, thumbnails, report print/PDF changes, frontend recorder UI, IndexedDB staging.

## Success Criteria

- A `.webm` upload returns `video/webm`, stores bytes under `/profile/captures`, and appears in the pool.
- Repeating the same `orderId + uploadId` returns the original pool row and never creates a duplicate.
- A video capture cannot be pasted into `us_report_image`, including by direct API call.
- Existing PNG/JPG upload, paste, reorder, and delete behavior remains unchanged.

## Constraints

- Reuse `us_capture_file`; no new table or endpoint.
- Preserve the capture pool's lock-free behavior.
- Store browser-generated WebM as-is; no transcode or business size cap.
- `uploadId` is optional: legacy image uploads remain byte-for-byte compatible.

## Risks

- Large recordings may exceed transport limits → the configured ceiling is raised and the UI reports upload failures.
