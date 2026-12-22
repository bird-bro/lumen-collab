---
verify:
  change: us-multi-report-compare-sev
  date: 2026-12-22
  overall: PASS
---

# Verify

| Check | Result | Evidence |
|:--|:--|:--|
| Compare candidate contract | PASS | `UsReportCompareApiTests`: signed-only scope, `PRINTED` inclusion, cross-patient rows, signed-time ordering, status/meta fields |
| Candidate filters | PASS | keyword OR-match, exam-item contains, inclusive booking window, one-sided window no-op, page size/total |
| Compare detail contract | PASS | `COMPLETED`/`PRINTED` reads, content and `numberNo` image order, side-effect-free row assertion |
| Signed-only refusal | PASS | missing and unsigned reports answer `A0400`; unsigned row unchanged |
| Permission gate | PASS | tokenless `203`, perm-less `A0301` for candidates and detail |
| Existing history contract | PASS | `UsReportHistoryApiTests` unchanged and green |
| Reactor regression | PASS | `./mvnw test` from `lumen-sev`: 838 tests, 0 failures, 0 errors, 0 skipped |

## Command Evidence

- Affected classes: `/tmp/us-multi-compare-history.log` (exit 0)
- Reactor suite: `/tmp/us-multi-compare-reactor.log` (exit 0; counts from Surefire reports)

Overall: PASS
