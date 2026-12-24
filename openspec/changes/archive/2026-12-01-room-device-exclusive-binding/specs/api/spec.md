# Spec Delta: api

## MODIFIED Requirements

### Requirement: Exam Room Binding Validation

Room create SHALL require `oid`, `did`, `name`, and `enable`; `devId` and the
叫号 fields are optional. The room carries no type (诊室类型 dissolved, ruling
2026-11-12). `devId` MUST identify a live device of the same org; `oid`
and `did` MUST identify live parent rows, with `did` in the same org. A violation
SHALL reject `"A0400"` with no row created. The room stores only the device
reference; no device access field is copied onto the room. A device binds to at
most ONE live room (user ruling 2026-12-01): a `devId` already bound by another
live room SHALL reject `"A0400"` on create and on update; the room's own current
binding does not block its update (exclude-self). Binding occupies regardless of
the binding room's enable status; logically-deleted rooms never occupy.

#### Scenario: Create room binds a device by reference

- **WHEN** a create body carries the required room fields, an optional `devId`, and
  the optional 叫号 block `callIp/callPort/callMac`
- **THEN** the room is created with the device bound by `dev_id` (no device field is
  copied onto the room row) and `code: "200"` returns the new room id

#### Scenario: Room create rejects dead or foreign references

- **WHEN** the create body carries a `devId` from another org, a deleted device, a
  missing `oid`, a missing `did`, or a `did` outside the org
- **THEN** the envelope rejects with `code: "A0400"` and `data` null
- **AND** no room row is created

#### Scenario: Room create rejects a device bound to another room

- **WHEN** the create body carries a `devId` that another live room (any department,
  any enable status) already binds
- **THEN** the envelope rejects with `code: "A0400"` and `data` null
- **AND** no room row is created

#### Scenario: Room update rejects rebinding to an occupied device

- **WHEN** the update body rebinds the room to a `devId` that another live room
  (any department, any enable status) already binds
- **THEN** the envelope rejects with `code: "A0400"` and the room's stored binding
  is unchanged
- **AND** an update that keeps or restores the room's OWN bound device succeeds
  (exclude-self), and a device freed by an update rebinds successfully afterwards
