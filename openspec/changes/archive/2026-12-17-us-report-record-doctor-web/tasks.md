# Tasks

## 1. API and state

- [x] 1.1 Add `RecordDoctorOption`, `listRecordDoctorOptions`, and `updateRecordDoctor` clients.
- [x] 1.2 Extend the instance-view type with `recordBy`, `recordByName`, and `signedByName`.

## 2. Sign strip

- [x] 2.1 Render a searchable record-doctor Select in the editable sign strip, defaulting to the
      current operator only when no selection exists.
- [x] 2.2 Persist picker changes immediately and refresh from the response; keep the prior value
      on refusal.
- [x] 2.3 Render signed backend identities read-only; remove the static placeholders.

## 3. Verification

- [x] 3.1 Add report-page tests for options load, update, rollback, and signed read-only display.
- [x] 3.2 Run `pnpm build` and `pnpm test`; report exit code and counts.
- [x] 3.3 Real-backend pass: picker options load, selection persists, refusal surfaces, signed
      strip is read-only. Verify: user confirms in browser
