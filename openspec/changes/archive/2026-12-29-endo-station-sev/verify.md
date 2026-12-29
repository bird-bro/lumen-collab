---
verify:
  change: endo-station-sev
  date: 2026-12-29
  overall: PASS
  stacks:
    backend:
      L1: PASS
      L2: "12/12"
      L3: PASS
---

# Verification: endo-station-sev

Overall: **PASS**

## Stack Summary

| Stack | L1 Build | L2 Spec | L3 Tests | Log |
|:--|:--|:--|:--|:--|
| backend | PASS | 12/12 | PASS | logs/build-backend.log |

L3 evidence reuse: the full reactor (`./mvnw test -q`, exit 0, **1007 tests / 0 failures / 0
errors / 0 skipped**, `/tmp/endo-sev-pm-verify-reactor.log`) ran on backend content
`1128f12`; `git diff 1128f12..HEAD -- lumen-sev/` is empty, so the merged tree's backend
content is identical and the run is valid evidence for this commit.

## Scenario Alignment

| Scenario | Status | Evidence |
|:--|:--|:--|
| Boots as an isolated department host | IMPLEMENTED | `EndoApplication.java:23`, `application.yml` (port 8084, `schemas/default-schema: endo`); `EndoContextBootTests`, `EndoSchemaMigrationTests` |
| Unbound department fails closed | IMPLEMENTED | `EndoStationProperties.java:20` (departmentId), kernel `StationRoomServiceImpl.java:41-47`; `EndoStationDescriptorTests` |
| Fresh department schema carries kernel tables | IMPLEMENTED | V1–V6 byte-identical to `lumen-core/db/kernel/` (verified diff); `EndoKernelDdlIdentityTests` |
| Create a walk-in order | IMPLEMENTED | `RegistrationController.java:47-55` (resolve/create, `endo:order:create`); `EndoRegistrationApiTests` |
| Amend and cancel follow the kernel machine | IMPLEMENTED | `RegistrationController.java:91-92` (PUT, `endo:order:update`), `:83-84` (cancel, `endo:order:cancel`); `EndoRegistrationAmendApiTests` |
| Page and status counts | IMPLEMENTED | `RegistrationController.java:61-70` (`endo:order:list` reads); `EndoRegistrationApiTests` |
| Permission denial | IMPLEMENTED | `@PreAuthorize` on every endpoint (`:47,54,61,68,75,83,91`); `EndoStationApiContractTests`, `EndoSecurityOptionalWiringTests` |
| Slot options report unconfigured | IMPLEMENTED | `RegistrationController.java:75-76,105` (US-guard twin `setting:slot:list`); kernel `configured:false`; `EndoStationApiContractTests` |
| Room directory scoped to the ENDO department | IMPLEMENTED | `StationRoomController.java:26`; kernel scoping + Sentinel empty degradation; `EndoStationRoomsApiTests` |
| Patient resolve mirrors the US lookup | IMPLEMENTED | `RegistrationController.java:47-48`; explicit Feign array `EndoApplication.java:17-22`; `EndoApplicationFeignRegistrationTests` |
| Seed applies to a fresh database and re-runs as a no-op | IMPLEMENTED | `V7__endo_menu_seed.sql:11,24,37` (content-only anchors, no hardcoded ids); `EndoMenuSeedTests` |
| Mirrored parity suite passes | IMPLEMENTED | parity classes (`EndoRegistrationApiTests`/`AmendApiTests`/`RoomTests`/`CatalogJoinTests`/`SnapshotPollerTests`) all green in the PM reactor run |

## Issues

- Manual smoke gate (real-backend click-through on `/api/v1/endo` + mounted routes) is the
  user's confirmation step — pending, not part of the three layers; the archive gate still
  requires it (coordination doc Gate section).

## Notes

- D9 rename (`exam_order_operation_log`) covered by `OperationLogSchemaTests` (canonical shape
  pin) + lumen-us V78 rename with us suites green; D10 fresh-install icon repair covered by
  `UsRegisterMenuIconTests` (100 lines) — both within the reactor run.
