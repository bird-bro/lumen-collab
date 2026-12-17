# Design: us-capture-video-recording-web

## Recorder

Use the stream already held by `CaptureFloatWindow`. On start, create one `MediaRecorder`
with `video/webm`, collect chunks in a ref, and run a one-second timer. Photo capture and its
global shortcut are disabled while recording. Stop flushes chunks into a Blob, creates a
timestamped `.webm` File, uploads through `uploadCapture`, then refreshes the pool. The
recorder is detached and refs are cleared after upload settles.

## Panel

`ImagePanel` partitions `captures` by MIME. Images retain the existing single-click browser
and double-click paste grammar. Videos render in their own tab, open a modal player, and expose
delete through the existing pool delete API. They never call `onPaste`.

## State

Recording/upload state lives inside the float window. The page only supplies `orderId` and
`onCaptured`, so its existing refresh contract stays unchanged.

## Retry Cache

`capture-retry-db.ts` stores one IndexedDB row per recorded Blob. The page writes the row before
calling the capture API, deletes it after success, refreshes the pool, and keeps it after failure.
Pending videos appear in the video tab as 待重传 tiles; retry reconstructs a `File` from the Blob
and uses the same `uploadId`. Object URLs are revoked when the pending list changes or unmounts.
