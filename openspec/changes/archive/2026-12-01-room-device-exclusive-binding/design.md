# Design: room-device-exclusive-binding

## Context

`OrgRoomServiceImpl.create/update` already run service-level reference guards
(`requireLiveDeviceOfOrg`, `rejectDuplicateName`) and the update path is a D9
null-aware full replace. The room page picker (`PickerList` in
`src/pages/system/room/index.tsx`) fetches devices per scope via `listDevices(orgId, depId)`
and the frontend already has a typed `listRooms(orgId, depId?)` client riding the
existing `/system/org-rooms/list` endpoint (join-free `OrgRoom` entities carry `devId`).

## Goals / Non-Goals

**Goals:**
- One live room per device: service-side reject on create and update (exclude-self).
- Picker shows occupancy honestly: disabled + 已绑定 tag, own device selectable.
- Occupancy independent of enable status; deleted rooms never occupy.

**Non-Goals:**
- No DB unique index on `org_room.dev_id` (concurrency race accepted, same stance as
  room-name uniqueness; HERO - no over-defense).
- No re-scoping of binding to the department level (device stays org-anchored; the
  picker scopes by department but occupancy is org-wide).
- No device-side UI (the org-device page does not show which room binds a device).
- No data migration / duplicate cleanup - existing duplicate bindings, if any, stay
  until a room is re-saved.

## Decisions

- **D1 - Service guard, not DB constraint**: a `rejectDuplicateDeviceBinding(devId,
  excludeRoomId)` private guard next to `rejectDuplicateName`, wired into `create`
  (excludeRoomId = null) and `update` (excludeRoomId = id). `LambdaQueryWrapper` on
  `OrgRoom` `eq(devId)` + `ne(excludeId != null, id)`; `selectCount > 0` →
  `BusinessException(ERROR_A0400)`. `@TableLogic` keeps deleted rooms out.
  Alternative (partial unique index `ON org_room (dev_id) WHERE deleted = 0 AND
  dev_id IS NOT NULL`) rejected: needs a Flyway migration + duplicate pre-cleanup and
  diverges from the house guard pattern for a negligible race.
- **D2 - Error message**: `"device " + devId + " is already bound to another room"`
  (English, house backend-message style). The room page's save path routes
  non-`名称/name` messages to the toast, so no frontend message-parsing change.
- **D3 - Occupancy is enable-blind**: the guard queries live rows only (deleted
  filter), never filtering `enable`. Stated in spec; a 停用 room keeps occupying.
- **D4 - Picker occupancy map from the existing org-wide room list**: on picker open,
  fetch `listRooms(scope.orgId)` once and build `devId → roomName` for live rooms.
  Rows for devices bound to another room render disabled with a 已绑定 tag; the edited
  room's own `binding.devId` renders selectable with a 当前绑定 tag. Reuses an existing
  endpoint (no new API contract); the org is the occupancy scope, matching the device's
  org anchor.
- **D5 - Confirm-picker stays free to pick**: the disable happens at render (row not
  pickable); no extra confirm-time validation - the backend guard remains the
  authoritative fallback for stale-picker races (rooms changed since open).

## Risks / Trade-offs

- [Concurrent saves can still double-bind] → accepted (same as name uniqueness); the
  next conflicting save rejects.
- [Org-wide room list grows with room count] → admin-scale table (hundreds), one extra
  request per picker open; acceptable.
- [Picker staleness] → picker data fetched at open; a binding made in another tab after
  open still hits D1's backend guard on save.

## Migration Plan

None - no schema, no config, no deploy-order concerns. Backend and web may land in
either order (web only adds UI affordances; the authoritative rejection lives
backend-side).

## Open Questions

(none - occupancy semantics and picker behavior were user-ruled 2026-12-01)
