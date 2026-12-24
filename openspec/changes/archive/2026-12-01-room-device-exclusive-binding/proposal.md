# Proposal: room-device-exclusive-binding

## Why

A device can currently be bound to several exam rooms: `OrgRoomServiceImpl.create/update`
validates only that `devId` references a live same-org device, never that the device is
free, and the room picker lists occupied devices as normal choices. A device physically
attached to one room binding to another produces wrong MWL/叫号 routing. User ruling
2026-12-01: one device binds at most one exam room (停用诊室的绑定仍占用设备).

## What Changes

- **Backend guard** (`lumen-system` / `org.birdbro.lumen.manage`): room create and room
  update reject a `devId` already bound to ANOTHER live room (`A0400`); the room's own
  current binding stays valid (exclude-self). Binding occupies regardless of the room's
  enable status; logically-deleted rooms never occupy (the `@TableLogic` filter applies).
  No schema change - the guard mirrors the existing `rejectDuplicateName` service-guard
  pattern (no unique index, same as room-name uniqueness).
- **Web picker** (`lumen-web` 诊室配置 page): the 选择设备 dialog disables devices
  already bound to another room of the org (deselected, "已绑定" tag) and keeps the room
  being edited's own device selectable ("当前绑定"); the backend rejection still surfaces
  as the save-error fallback. Uses the EXISTING `/system/org-rooms/list` endpoint
  (org-wide rooms carry `devId`) - no new API contract.

## Capabilities

### New Capabilities

(none)

### Modified Capabilities

- `api`: **Exam Room Binding Validation** - add the exclusive-binding rule (one device
  binds at most one live room; exclude-self on update) with create/update scenarios.
- `web-system-console`: **Exam Room Device Binding** - the picker disables devices bound
  to another room (已绑定 tag) and keeps the edited room's own device selectable.

## Impact

- `lumen-sev/lumen-system`: `OrgRoomServiceImpl` (guard wired into `create`/`update`)
  + `AuthRoomApiTests` (conflict / exclude-self / freed-device scenarios). No DTO, no
  controller, no schema change.
- `lumen-web`: `src/pages/system/room/index.tsx` (picker list + bound map via
  `listRooms(orgId)`) + `src/test/room-page.test.tsx`.
- Error contract unchanged (`A0400` + message; the room page's save error path already
  surfaces non-name messages through the message toast).
