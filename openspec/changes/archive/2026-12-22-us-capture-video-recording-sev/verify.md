---
verify:
  change: us-capture-video-recording-sev
  date: 2026-12-22
  overall: PASS
---

# Verify: us-capture-video-recording-sev

## Results

- RED before implementation: `UsReportCaptureApiTests.webmUploadCarriesTheVideoMime` and
  `UsReportImageApiTests.pasteRefusesAVideoCapture` failed against the unchanged services.
- GREEN after implementation: `./mvnw test -q -Dtest='UsReportCaptureApiTests,UsReportImageApiTests' -DfailIfNoTests=false`
  — `UsReportCaptureApiTests` 12/12 PASS, `UsReportImageApiTests` 20/20 PASS.
- Reactor compile after JDK11 cleanup: PASS.
- OpenSpec validation: PASS.

## Scenarios

- WebM upload returns and persists `video/webm`, and disk bytes exist: PASS.
- Video capture paste returns A0400 and creates no `us_report_image`: PASS.
- Same `orderId + uploadId` retry returns the original row with exactly one DB row: PASS.
- Existing image paste/reorder/delete suites: PASS.
- Capture pool lock-free behavior regression: PASS.

**Overall**: PASS
