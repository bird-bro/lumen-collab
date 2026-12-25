# station-kernel Specification

## Purpose
Provides the department-neutral registration-station application kernel in `lumen-core`, so each
department executable can host the same registration behavior while owning only its HTTP surface,
permissions, deployment binding, and department extension.

## Requirements

### Requirement: Shared Station Kernel Ownership

The registration-station application domain — registration order orchestration, slot
configuration, station room resolution, patient snapshot refresh, and the port adapters for
patient/number transport — SHALL live once in `org.birdbro.lumen.core.station`. The shared kernel
SHALL remain a non-executable library, MUST NOT contain controllers, and MUST NOT contain an
application entry point.

#### Scenario: Station logic has one owner

- **WHEN** a department host needs registration, slot, room, or snapshot-refresh behavior
- **THEN** it consumes `org.birdbro.lumen.core.station`
- **AND** no executable department module retains its own duplicate implementation of that domain

#### Scenario: Kernel boundary stays controller-free

- **WHEN** the station kernel is compiled
- **THEN** `lumen-core` remains non-executable and contains no department HTTP controller

### Requirement: Department Registration Descriptor

Each executable station host SHALL supply a department descriptor containing its station code,
department id, and declared modality token. A missing department binding SHALL fail closed rather
than select an implicit department. The descriptor SHALL NOT override a setting-catalog item's
modality token for accession issuance.

#### Scenario: Descriptor binds the station

- **WHEN** a host boots the shared station kernel
- **THEN** room scope and registration validation use that host's descriptor department id

#### Scenario: Missing binding refuses instead of guessing

- **WHEN** the descriptor has no department id
- **THEN** room resolution returns nothing and order creation is refused
- **AND** no default department is substituted

### Requirement: Department Extension Boundary

Department-specific registration extensions SHALL remain owned by the department module and reach
the shared flow only through the registration extension seam. The shared kernel MUST NOT import or
reference a department extension table, entity, mapper, or UI field.

#### Scenario: US extension stays US-owned

- **WHEN** the US host creates or amends an order carrying the US extension
- **THEN** the US module persists and loads `us_registration_ext` through the seam
- **AND** `lumen-core` contains no `us_registration_ext` reference

#### Scenario: A department without extensions omits the seam

- **WHEN** a station host registers no extension implementation
- **THEN** the shared registration flow completes with no extension row or view enrichment

### Requirement: Registration Behavior Parity

Moving station logic into the kernel SHALL preserve the US API contracts, state-machine refusals,
accession issuance, slot-capacity rules, room validation, status counts, query semantics, snapshot
refresh behavior, and extension behavior. No US-visible behavior MAY change in this stage.

#### Scenario: Existing US registration suite remains green

- **WHEN** the full backend test suite runs after the extraction
- **THEN** it exits successfully with the current US registration behavior intact
- **AND** the moved kernel tests cover the same transport-independent behaviors
