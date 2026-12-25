<!--
  Written by the verify step. This is the archive credential. Archive parses `overall`.
  Do not hand-edit; re-run verify to refresh. Keep it compact: no raw logs or source excerpts.
-->
---
verify:
  change: workstation-station-kernel-sev
  date: 2026-12-25
  overall: PASS
  stacks:
    backend:
      L1: PASS
      L2: "9/9"
      L3: PASS
---

# Verification: workstation-station-kernel-sev

Overall: **PASS**

## Stack Summary

| Stack | L1 Build | L2 Spec | L3 Tests | Log |
|:--|:--|:--|:--|:--|
| backend (lumen-sev) | PASS | 9/9 | PASS (full reactor, exit=0) | logs/build-backend.log · logs/test-backend.log |

## Scenario Alignment

### specs/station-kernel (ADDED)

| Scenario | Status | Evidence |
|:--|:--|:--|
| Station logic has one owner | IMPLEMENTED | org.birdbro.lumen.core.station.service/impl/* (moved domain); lumen-us station tree = controllers/config/ext only; StationKernelArchitectureTests.stationKernelOwnsTheRegistrationDomain green |
| Kernel boundary stays controller-free | IMPLEMENTED | KernelModuleArchitectureTests.mainSourcesDeclareNoBootApplicationAndNoControllers + StationKernelArchitectureTests.stationSourcesDeclareNoEntryPointAndNoControllers green; core pom carries no repackage |
| Descriptor binds the station | IMPLEMENTED | UsStationProperties.java:23 implements descriptor (getDepartmentId:35); consumed at StationRoomServiceImpl.java:43 + RegistrationOrderServiceImpl.java:489,930,1124 |
| Missing binding refuses instead of guessing | IMPLEMENTED | StationDescriptorFailClosedTests both methods green (empty directory without calling it; create refused 检查室不存在或未启用, patient port never reached); StationRoomServiceImpl.java:43-51 fail-closed branch |
| US extension stays US-owned | IMPLEMENTED | UsRegistrationExtPortImpl.java carries entity/mapper/holder + HIS SQL; core main sources import no department namespace (comment-stripped scan green) |
| A department without extensions omits the seam | IMPLEMENTED | RegistrationOrderServiceImpl ObjectProvider guards ×5 (create/page/meter/amend); core test context runs with NO ext port implementation — full station + exam suites green on it |
| Existing US registration suite remains green | IMPLEMENTED | L3 full reactor exit=0 (core 97 + us 293 affected suites; whole reactor green); adapter tests moved to core (StationRegistrationAdapterTests 16) |

### specs/us-station (MODIFIED)

| Scenario | Status | Evidence |
|:--|:--|:--|
| Endpoints are reachable under the unified entry | IMPLEMENTED | RegistrationController.java:52 `@RequestMapping("/api/v1/us")` unchanged; us schema/ledger config intact; UsSchemaMigrationTests green |
| Kernel DDL is vendored verbatim | IMPLEMENTED | us ledger migrations tracked (28 files); UsSchemaMigrationTests green validates the vendored registration DDL against the canonical statements |

## Issues

- (none)

## Notes

- The canonical kernel DDL (V1-V5) is now COMMITTED (a8844d6 + merge cf3c6f8) — earlier
  context failures in fresh worktrees came from the machine-global `*.sql` gitignore having
  silently untracked it; repo-level `!lumen-sev/**/*.sql` negation added in the same batch.
- lumen-core pom excludes the sentinel starter from lumen-feign (kernel carries client
  contracts only — commit 758db63); exam kernel test fakes are @Primary over the moved real
  adapters in core test contexts.
