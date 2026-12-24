---
verify:
  change: us-report-critical-value-sev
  date: 2026-12-22
  overall: PASS
---

# Verify

**Overall: PASS**

## Commands

- `cd lumen-sev && JAVA_HOME=/Library/Java/JavaVirtualMachines/jdk-11.jdk/Contents/Home ./mvnw compile -q`
  - Exit: 0.
- `cd lumen-sev && JAVA_HOME=/Library/Java/JavaVirtualMachines/jdk-11.jdk/Contents/Home ./mvnw -pl lumen-us -am test -Dtest='UsReportCriticalValueApiTests,UsReportPrintApiTests,UsReportLifecycleApiTests,UsReportImageApiTests,UsApplicationFeignRegistrationTests' -DfailIfNoTests=false -q`
  - Exit: 0. Free-text report, pending replacement, confirmation, explicit revocation from
    REPORTED and CONFIRMED, cancelled re-report, blank refusal, ordinary read/re-enter
    projection, print snapshot, print null, lifecycle/image regression, and Feign registration
    all pass.
- `cd lumen-sev && JAVA_HOME=/Library/Java/JavaVirtualMachines/jdk-11.jdk/Contents/Home ./mvnw -pl lumen-system -am test -Dtest='AuthSystemDataMigrationTests' -DfailIfNoTests=false -q`
  - Exit: 0. The draft dictionary catalog cleanup migration applies successfully.

## Notes

- The user ruling 2026-12-18 supersedes the draft dictionary model: the report body is
  `criticalText`; no dictionary selection is used.
- `status` remains the first-class lifecycle field (`REPORTED` / `CONFIRMED`) with explicit
  reporter and confirmer audit pairs.
- The existing `UsReportSchemaTests` currently fails on V74's `upload_id` expectation (not this
  change); it was not part of the affected-test gate above.
- No full-suite run in this focused verification; the configured suite remains the batch-archive
  gate.
