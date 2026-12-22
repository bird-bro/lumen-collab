# Tasks

- [x] 1.1 RED: add WebM upload and video paste-refusal API tests; confirm the existing endpoint and paste service fail.
- [x] 1.2 Add `webm` to capture upload whitelist, map it to `video/webm`, and update user-facing rejection text.
- [x] 1.3 Add the paste MIME guard so only `image/*` capture files can enter `us_report_image`.
- [x] 1.4 Raise multipart transport ceiling to 100MB/120MB for recordings.
- [x] 1.5 Add `us_capture_file.upload_id` + partial unique index and idempotent upload overload/controller param.
- [x] 1.6 RED/GREEN the response-lost retry contract with the same `orderId + uploadId`.
- [x] 1.7 Run capture and image API suites; confirm green and no unrelated regressions.
