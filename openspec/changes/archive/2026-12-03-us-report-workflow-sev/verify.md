---
verify:
  change: us-report-workflow-sev
  date: 2026-12-03
  overall: PASS
  stacks:
    backend:
      L1: PASS
      L2: "17/17"
      L3: PASS
---

# Verification: us-report-workflow-sev

## backend (lumen-sev)

| Layer | Status | Detail |
|:---|:---|:---|
| L1 build | PASS | `./mvnw compile -q` (JAVA_HOME 11 explicit); exit=0; logs/build-backend.log |
| L2 spec | 17/17 | all scenarios IMPLEMENTED — see alignment table |
| L3 tests | PASS | `./mvnw test -q`; exit=0; **715 tests, 0 failures, 0 errors, 0 skipped** (common 4 / core 77 / system 345 / patient 65 / us 224); logs/test-backend.log |

## Scenario alignment (specs/exam-report/spec.md)

| Scenario | Status | Evidence |
|:---|:---|:---|
| Entering acquires the lock and starts the exam | IMPLEMENTED | lumen-us/.../report/controller/UsReportController.java:85; lumen-core/.../report/mapper/ReportInstanceMapper.java:54 `acquireEnterLock` |
| Second enter refused with owner identity | IMPLEMENTED | .../us/report/service/support/UsReportRefusals.java:15 (A0440 owner+moment shape); lifecycle conflict tests |
| Draft autosave persists + over-range flags | IMPLEMENTED | UsReportController.java:97; ReportInstanceMapper.java:76 `saveDraftLocked`; validator envelope (flags-only) |
| Submit signs and completes | IMPLEMENTED | UsReportController.java:110; ReportInstanceMapper.java:96 `signOnSubmit`; status-aware refusal |
| Abandon releases back to queue | IMPLEMENTED | UsReportController.java:122; ReportInstanceMapper.java:114 `releaseOnAbandon`; instance/pool survive pin |
| Content round-trips with findingsText | IMPLEMENTED | kernel jsonb round-trip tests (tree-equal, findingsText/impression intact) |
| Unknown content version rejected | IMPLEMENTED | ReportContentValidatorImpl version pin (A0400, mirrors setting-domain precedent) |
| Staging bypasses the report lock | IMPLEMENTED | UsCaptureServiceImpl — zero `us_report.lock_*` reads (review-verified end-to-end); foreign-lock-held upload pin |
| Staging files survive abandon and re-enter | IMPLEMENTED | capture suite pin (abandon→re-enter pool intact) |
| Pasting idempotent per staging file | IMPLEMENTED | pair partial-unique index + FOR UPDATE serialization; 5-round twin-paste pin (both 200, one row) |
| Drag reorder persists batch sequence | IMPLEMENTED | UsReportController.java:177; UsReportImageServiceImpl.java:124 FOR UPDATE first; out-of-order [i3,i1,i2]→1,2,3 pin |
| Deleting a pasted staging file cascades | IMPLEMENTED | cascade + hole-free 1..N renumber pin (under foreign lock) |
| History lists this patient's completed reports | IMPLEMENTED | UsReportController.java:195; History suite 9 (newest-first, order-aggregate identity, batched doctor join — no N+1) |
| Same-name query returns other patients | IMPLEMENTED | same endpoint; excludes self; `patient_uid NOT NULL` intentional-exclusion recorded (V1 DDL) |
| Template list aggregates from setting domain | IMPLEMENTED | UsReportTemplateController.java:41; provider internal family (X-Internal-Key, PUBLIC-only); honest-empty degrade pin |
| Applying a template yields section skeleton | IMPLEMENTED | UsReportTemplateController.java:72; fail-closed on absent/private; REPORT v1 skeleton |
| Perms seed grants admin and re-runs clean | IMPLEMENTED | V63__us_report_perms_seed.sql (ids 900–907, ON CONFLICT DO NOTHING, setval tails); 3 seed tests |

## Issues / notes (non-blocking)

- **N1**: enter upsert DO-UPDATE branch does not stamp `update_by` (accepted residual — the actor is fully recorded via lock_owner_uid/lock_at; single-line fix rides the next touch of that mapper).
- **N2**: hand-syncs 5.3/5.4 applied pre-verify per final-review prescription (main spec no-`us:order`-F wording; enter-skeleton = empty content; coordination contract table synced).
- Validate: PASS with 7 prose-length WARNINGs (house long-paragraph style; advisory only).
- SDD trail: 4 batches × (implementer → reviewer), 7 commits (fc5edeb → 13cc11d), per-batch reviews + final review all APPROVED (reports/batch{1..4}-review.md, final-review.md).
