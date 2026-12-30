# Spec Delta

## MODIFIED Requirements

### Requirement: Department Registration Descriptor

Each executable station host SHALL supply a department descriptor containing its station
code, stable department code, and declared modality token. The department code SHALL be the
canonical binding and SHALL be resolved to the current enabled department before room scope
or registration validation. A legacy department ID MAY be supplied only when no code is
configured. A missing department code and ID SHALL fail closed rather than select an implicit
department. The descriptor SHALL NOT override a setting-catalog item's modality token for
accession issuance.

#### Scenario: Descriptor binds the station

- **WHEN** a host boots the shared station kernel with a configured department code
- **THEN** room scope and registration validation use that host's current enabled department
  resolved from the code

#### Scenario: Missing binding refuses instead of guessing

- **WHEN** the descriptor has neither a resolvable department code nor a legacy department ID
- **THEN** room resolution returns nothing and order creation is refused
- **AND** no default department is substituted
