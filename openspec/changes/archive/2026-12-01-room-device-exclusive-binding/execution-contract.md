# Execution Contract

> Auto-generated compact bridge from planning artifacts.
> Do not duplicate full proposal/spec/design/tasks content here; cite source paths and line refs.
> Review AI-marked sections before applying. guard.sh checks contract existence + freshness.

## Source Map

- Proposal: `proposal.md`
- Specs: `specs/*/spec.md`
- Design: `design.md`
- Tasks: `tasks.md`

## Intent Lock

- **Change name**: room-device-exclusive-binding
- **Problem to solve**:
A device can currently be bound to several exam rooms: `OrgRoomServiceImpl.create/update`
validates only that `devId` references a live same-org device, never that the device is
free, and the room picker lists occupied devices as normal choices. A device physically
attached to one room binding to another produces wrong MWL/叫号 routing. User ruling
2026-12-01: one device binds at most one exam room (停用诊室的绑定仍占用设备).

<!-- AI: summarize the above into 1-2 sentences -->
- **In scope**: One live room per device - backend service guard rejects a `devId`
  already bound by another live room on room create/update (exclude-self, enable-blind
  occupancy, deleted rooms never occupy); web room picker disables devices bound to
  another room (已绑定 tag) and keeps the edited room's own device selectable
  (当前绑定 tag). TDD on both stacks; existing endpoint reuse, no new API contract.

- **Out of scope**: DB unique index on `org_room.dev_id`; department-scoped binding;
  device-page binding display; duplicate-binding data cleanup; schema/Flyway changes.

## Approved Behavior

<!-- AI: review and confirm these verification scenarios -->
- `specs/api/spec.md`
5:### Requirement: Exam Room Binding Validation
18:#### Scenario: Create room binds a device by reference
25:#### Scenario: Room create rejects dead or foreign references
32:#### Scenario: Room create rejects a device bound to another room
39:#### Scenario: Room update rejects rebinding to an occupied device
- `specs/web-system-console/spec.md`
5:### Requirement: Exam Room Device Binding
16:#### Scenario: Create room with device binding
24:#### Scenario: Rebind or clear the device
29:#### Scenario: Picker disables devices bound to another room


## Design Constraints

- **Architecture/Decisions**:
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
  filter); never filters `enable` - a 停用 room keeps occupying its device.
- **D4 - Picker occupancy map**: on picker open fetch `listRooms(scope.orgId)`
  (existing endpoint) and build `devId → roomName`; org = occupancy scope.
- **D5 - Backend guard stays authoritative**: picker disable is render-level; stale
  picker races still hit the backend rejection on save.
- **Technical constraints**:
<!-- AI: fill from proposal Constraints -->
- No new API contract (existing `/system/org-rooms/list`); error contract unchanged
  (`A0400`); no DTO/controller/schema change; JDK 11 reactor build from `lumen-sev/`.

## Task Batches

<!-- AI: review task batching; adjust goals/inputs/outputs per batch -->
5:- [ ] 1.1 Red: extend `AuthRoomApiTests` - create with a `devId` another live room
10:- [ ] 1.2 Green: `OrgRoomServiceImpl` - add `rejectDuplicateDeviceBinding(devId,
15:- [ ] 1.3 Run `lumen-system` tests (JDK 11, from `lumen-sev/`), all green.
19:- [ ] 2.1 Red: `room-page.test.tsx` - with the edited room's department holding a
23:- [ ] 2.2 Green: `src/pages/system/room/index.tsx` - `PickerList` fetches
27:- [ ] 2.3 Run `pnpm test` (room-page suite), all green.
31:- [ ] 3.1 `/opsx:verify` - L1 build (backend compile + web build), L2 WHEN/THEN

## Test Obligations

<!-- AI: identify behaviors requiring failing-test-first from scenarios above -->
- **Behaviors requiring failing-test-first**: Room create/update reject a `devId`
  bound by another live room (`specs/api/spec.md` scenarios 3-4); picker renders
  bound-elsewhere devices disabled + 已绑定 and the own device selectable + 当前绑定
  (`specs/web-system-console/spec.md` scenario 3).
- **Required edge cases**: exclude-self on update; freed device rebinds after unbind;
  occupancy ignores the binding room's enable status; logically-deleted rooms never
  occupy.
- **Regression-sensitive areas**: existing binding/reference guards
  (`requireLiveDeviceOfOrg`, dead/foreign rejection), D9 rebind/clear update
  semantics, room page save error path.

## Execution Mode

- **Mode**: `Batch Inline`
- **Selection rationale**: 7 small tasks in two independent TDD pairs (backend batch
  1.1-1.3, web batch 2.1-2.3) plus verify; no cross-module dependency beyond order,
  no risk indicators - both batches run inline sequentially in one session.

## Verification Dimensions

| Dimension | Status | Findings |
|:--|:--|:--|
| Completeness | Pending | - |
| Correctness | Pending | - |
| Coherence | Pending | - |

**Overall**: Pending

## Review Gates

- **Mandatory review points**: 
- **Blocking categories**: 

## Escalation Rules

- **When to rewind to proposing**: new scope appears; key design assumption wrong; interfaces change materially
- **When NOT to continue**: contract intent lock no longer matches proposal scope
