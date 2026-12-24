# Tasks

## 1. Frontend (lumen-web)

- [x] 1.1 TDD red: `us-report-page.test.tsx` — 预览 inside the 5s window fires the pending
      draft PUT immediately (latest content) and opens the dialog after it lands; 完成 inside
      the window PUTs (after an in-flight save resolves) then submits; the flush degrades on
      save failure (verb still proceeds).
- [x] 1.2 `index.tsx`: track the in-flight save promise; `flushAutosave` (clear pending timer →
      PUT latest content chained after the in-flight save; honest resolve); wire 预览 / 完成 /
      打印 onClick through the flush.
- [x] 1.3 Green: affected suites (`us-report-page`, `print-preview-dialog`) + `pnpm build`.
