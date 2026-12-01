# Tasks: room-device-exclusive-binding

## 1. Backend guard (lumen-sev / lumen-system, TDD)

- [x] 1.1 Red: extend `AuthRoomApiTests` - create with a `devId` another live room
  already binds rejects `A0400` with no row created; update rebinding to an occupied
  device rejects `A0400` with the room's binding unchanged; update keeping the room's
  OWN device succeeds; after unbinding (rebind to null), the freed device binds
  successfully. Timestamped fixtures, hard-delete cleanup per the file's house pattern.
- [x] 1.2 Green: `OrgRoomServiceImpl` - add `rejectDuplicateDeviceBinding(devId,
  excludeRoomId)` (LambdaQueryWrapper `eq(devId)`, `ne(excludeId != null, id)`,
  `selectCount > 0` → `BusinessException(ERROR_A0400, "device " + devId + " is already
  bound to another room")`); wire into `create` (exclude null) and `update`
  (exclude id). No controller/DTO change.
- [x] 1.3 Run `lumen-system` tests (JDK 11, from `lumen-sev/`), all green.

## 2. Web picker (lumen-web, TDD)

- [x] 2.1 Red: `room-page.test.tsx` - with the edited room's department holding a
  device bound to another room, the picker renders that row disabled with the 已绑定
  tag and picking it is a no-op; the edited room's own bound device renders selectable
  with the 当前绑定 tag.
- [x] 2.2 Green: `src/pages/system/room/index.tsx` - `PickerList` fetches
  `listRooms(scope.orgId)` alongside the devices, builds the occupancy map
  (`devId → roomName`), renders bound-elsewhere rows disabled + 已绑定 tag and the
  edited room's own device selectable + 当前绑定 tag. Save error path unchanged.
- [x] 2.3 Run `pnpm test` (room-page suite), all green.

## 3. Verify

- [x] 3.1 `/opsx:verify` - L1 build (backend compile + web build), L2 WHEN/THEN
  alignment, L3 affected suites; verify.md overall = PASS.
