# Design: us-report-record-doctor-web

## Goals

Replace the static sign strip with a live lifecycle view while keeping the report paper's existing
layout and autosave mechanics untouched.

## Decisions

### D1 — the sign strip owns the picker

The page adds options and update clients to `us-report.ts`; no console user-management client is
used. The options request starts once per instance load and is read-only.

### D2 — optimistic value is not written until the server confirms

Changing the picker calls `PUT /{orderId}/record-doctor`. On success it adopts the returned
instance fields. On failure it keeps the previous instance value and surfaces the backend message.
No localStorage default and no frontend name snapshot.

### D3 — unsigned default is session-only

When `instance.recordBy` is null, the Select value is the current auth profile uid; the report is
not patched until the operator actually changes it. If submit leaves it null, the backend stamps
the submitting operator.

### D3a — the unsigned strip previews the signer honestly

While editable, 诊断医生 shows the current auth profile as the expected signer and 诊断时间
shows 未签署. Neither value persists before submit; backend signing remains the lifecycle truth.

### D4 — signed display is backend truth

For COMPLETED/PRINTED reports, the strip uses `recordByName`, `signedByName`, and `signedAt` from
the instance view. The Select stays read-only.

## Tests

- `us-report-page.test.tsx`: options request, picker persistence, failure rollback, unsigned
  signer preview / 未签署 time, signed read-only display.
- Regression: `pnpm build` and `pnpm test`.
