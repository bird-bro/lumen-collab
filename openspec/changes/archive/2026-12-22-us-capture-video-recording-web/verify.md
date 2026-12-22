---
verify:
  change: us-capture-video-recording-web
  date: 2026-12-22
  overall: PASS
---

# Verify: us-capture-video-recording-web

## Results

- RED before implementation: video tab tests failed because the panel rendered one image grid.
- GREEN targeted recorder/video suite: 4/4 PASS.
- Targeted recorder/video/retry suite: 6/6 PASS.
- `pnpm build`: PASS.
- OpenSpec validation: PASS.

## Scenarios

- Start/stop recording creates WebM and calls the existing capture upload: PASS.
- Photo capture/F7 is blocked while recording: PASS.
- Video tiles render in a separate tab, open playback, and do not paste: PASS.
- Video delete uses the pool delete contract and does not call unpin: PASS.
- Video playback minimizes the capture window and restores it on close: PASS.
- Failed WebM remains cached and retries with the same `uploadId`, removing cache after success: PASS.

**Overall**: PASS
