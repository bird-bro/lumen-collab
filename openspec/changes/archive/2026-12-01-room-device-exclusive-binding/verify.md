---
verify:
  change: room-device-exclusive-binding
  date: 2026-12-01
  overall: PASS
  stacks:
    backend:
      L1: PASS
      L2: "4/4"
      L3: PASS
    lumen-web:
      L1: PASS
      L2: "3/3"
      L3: PASS
---

# Verification: room-device-exclusive-binding

## Per-stack results

### backend (lumen-sev)

| Layer | Status | Detail |
|:---|:---|:---|
| L1 build | PASS | `./mvnw compile -q` (JDK 11, full reactor); exit=0; logs/build-backend.log |
| L2 spec | 4/4 | all IMPLEMENTED |
| L3 tests | PASS | `./mvnw test -q` (full reactor); exit=0; **582 run, 0 failures, 0 errors** incl. `AuthRoomApiTests` 8/8; logs/test-backend.log |

### lumen-web

| Layer | Status | Detail |
|:---|:---|:---|
| L1 build | PASS | `pnpm build`; exit=0; logs/build-lumen-web.log |
| L2 spec | 3/3 | all IMPLEMENTED |
| L3 tests | PASS | `pnpm test`; 607/609 full-run + **isolated rerun of both failing files 37/37 green** (see Issues); room-page 18/18; logs/test-lumen-web.log |

## Scenario alignment

| Scenario | Stack | Status | Evidence |
|:---|:---|:---|:---|
| Create room binds a device by reference | backend | IMPLEMENTED | OrgRoomServiceImpl.java:111-128 (regression: `createRoomBindsDeviceByReferenceOnly` green) |
| Room create rejects dead or foreign references | backend | IMPLEMENTED | OrgRoomServiceImpl.java:194-222 (regression: `createRoomRejectsDeadOrForeignReferences` green) |
| Room create rejects a device bound to another room | backend | IMPLEMENTED | OrgRoomServiceImpl.java:115,242-252; AuthRoomApiTests.java:313 (`roomDeviceBindsExclusively` green) |
| Room update rejects rebinding to an occupied device | backend | IMPLEMENTED | OrgRoomServiceImpl.java:142 (exclude-self); AuthRoomApiTests.java:313 (rejected-update binding unchanged / self-keep / freed-rebind assertions green) |
| Create room with device binding | web | IMPLEMENTED | pages/system/room/index.tsx:371-397,700-708 (regression: picker bind-through test green) |
| Rebind or clear the device | web | IMPLEMENTED | pages/system/room/index.tsx:605-611 (regression: clear-binding test green) |
| Picker disables devices bound to another room | web | IMPLEMENTED | pages/system/room/index.tsx:737,769-770,797-798; test/room-page.test.tsx:558 (aria-disabled + 已绑定 / 当前绑定 tags, pick no-op green) |

## Issues

1. **RESOLVED (was blocking the first verify run): `NumberRuleSeedTests` ×2 shared-DB
   drift.** The parallel us-number/us-station work finished and hardened the seed
   proofs against live shared-server drift (commit `f85cc24`); the re-run full reactor
   suite is 582/582 green. No longer a blocker.
2. **Accepted flake (not a regression):** the second full web run failed 2 of 609
   (`menus-page` column-alignment, `users-page` Popconfirm delete) — both members of
   the documented full-run flake families (jsdom cross-case residue / Popconfirm
   tooltip duplication, memory 2026-11-series). Isolated rerun: 37/37 green.
   Room-page and worklist suites are unaffected.
