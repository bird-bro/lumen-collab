# Spec Delta

## MODIFIED Requirements

### Requirement: US Service Host

The US workstation SHALL be served by a new executable module `lumen-us` (`org.birdbro.lumen.us`,
app class `UsApplication`, port 8083 per the coordination port table, own `us` schema and Flyway
ledger) behind the unified `/api/v1/us/**` entry. The module SHALL adopt the kernel registration
DDL by vendoring the canonical statements verbatim into its own ledger (D2 contract), consume the
shared station-kernel registration domain as a library, and retain no department-specific duplicate
copy of that domain.

#### Scenario: Endpoints are reachable under the unified entry

- **WHEN** a client calls any US-station endpoint
- **THEN** the path is `/api/v1/us/**` behind the unified nginx entry and the kernel tables
  resolve in the `us` schema through the module's own ledger

#### Scenario: Kernel DDL is vendored verbatim

- **WHEN** the us ledger applies its registration migration
- **THEN** the statements match the canonical kernel DDL (`exam_order` / `exam_execution` /
  `exam_report` / `exam_apply_cache`, audit column set intact, no department columns added)

<!-- synced from: us-registration-redesign-api 2026-11-24 -->

<!-- synced from: us-order-exam-room-sev 2026-11-26 (the Registration Surface superset carries the post-status-dict text; archived main verified layering-clean) -->
