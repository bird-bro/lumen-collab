# Coordination: us-capture-video-recording

## Shared Design

US video capture follows the EIS recording UX while reusing Lumen's server-side capture
staging pool instead of EIS's IndexedDB temp store. `MediaRecorder` records the existing
camera stream as WebM, the completed Blob uploads through `POST /api/v1/us/captures`, and
the pool row carries `video/webm`. The image panel separates the pool by MIME; video tiles
are playable and deletable but are never pasteable.

The report-image formal set, print view, and PDF archive remain image-only. Backend paste
must reject a non-image capture, so videos cannot enter `us_report_image` even by direct
API call.

## Decisions

- Reuse `us_capture_file`; no new video table.
- Accept `.webm` at the existing capture endpoint and map it to `video/webm`.
- Stop-recording uploads immediately, but every WebM Blob is cached in IndexedDB until upload resolves.
- A client-generated `uploadId` makes response-lost retries idempotent; success removes the cache row.
- Video operations remain on the lock-free capture pool.
- Video files do not participate in paste, print layout, or PDF archive.

## Change Registry

| Stack | Change | Responsibility |
|---|---|---|
| Backend | `us-capture-video-recording-sev` | capture upload MIME/extension acceptance, multipart ceiling, paste MIME guard, tests |
| Frontend | `us-capture-video-recording-web` | recorder UI/timer, upload, video panel/preview/delete, tests |

## Gate

- Verify each stack independently.
- Archive both changes together only when both verify.md results are overall PASS.
