# Spec Delta: web-system-console

## MODIFIED Requirements

### Requirement: Exam Room Device Binding

The room form SHALL be organized as 基础信息 / 绑定设备 / 叫号设置 sections. 绑定设备
SHALL pick from the org's live devices (picker dialog listing name/code/type) and
SHALL echo the bound device's AE/IP/Port read-only from the room detail response.
The page SHALL never invent or edit device access fields on the room form. The
picker SHALL mark devices already bound to another live room of the org (any
department, any enable status) as disabled with an 已绑定 tag, and SHALL keep the
room being edited's own bound device selectable (当前绑定 tag); a backend
duplicate-binding rejection still surfaces through the save error path.

#### Scenario: Create room with device binding

- **WHEN** the administrator creates a room, selects 负责科室, optionally binds a
  device from the picker, and submits
- **THEN** the page posts to the real create endpoint and refreshes on success
- **AND** the drawer's device echo after save comes from a fresh detail fetch, not
  local state

#### Scenario: Rebind or clear the device

- **WHEN** the edit drawer submits a different device, or clears the binding
- **THEN** the room row re-renders with the new device summary (or empty state)

#### Scenario: Picker disables devices bound to another room

- **WHEN** the picker dialog lists the responsible department's devices and one of
  them is bound to another room of the org (any department, any enable status)
- **THEN** that row renders disabled with the 已绑定 tag and cannot be picked
- **AND** the edited room's own bound device stays selectable with the 当前绑定 tag
