# Proposal: us-capture-video-recording-web

## Why

The US capture window only grabs photo frames. Operators also need EIS-style short video
recordings, and those recordings need a clear pool surface that never mixes with report paste.

## What Changes

- Add `开始录像 / 停止录像`, a recording timer, and a busy state to the capture float window.
- Record the existing camera stream with `MediaRecorder` as WebM, cache the Blob in IndexedDB,
  and upload it through the existing capture endpoint with an idempotent `uploadId` on stop.
- Split the image panel into image and video tabs by MIME.
- Render video tiles with playback preview and delete, with no paste affordance.
- Failed recordings remain in a local retry cache and expose a 待重传 tile that retries with the
  same `uploadId`.

## Affected Stacks

- frontend

## Depends-On

- backend: `us-capture-video-recording-sev`
- coordination: `us-capture-video-recording`

## Scope

- In scope: capture float-window recorder UI, WebM upload, pool video tab/preview/delete, affected tests.
- Out of scope: IndexedDB staging, transcoding, report paste/print/PDF, image capture behavior redesign.

## Success Criteria

- Stop-recording creates a `.webm` file, caches a retry row, and refreshes the capture pool after success.
- A failed upload keeps its Blob in IndexedDB; retry uses the same `uploadId` and removes the cache row on success.
- Videos display in a separate tab and cannot trigger `pasteImage`.
- Photo/F7 capture is blocked while a recording is active.
- Existing image paste and print behavior remain unchanged.

## Constraints

- Reuse the existing camera stream and capture API.
- WebM first; unsupported browsers disable recording rather than silently producing an unusable file.

## Risks

- A user may close the window during upload → the stop/upload state disables close until the upload settles.
