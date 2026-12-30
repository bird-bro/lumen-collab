# Spec Delta

## MODIFIED Requirements

### Requirement: Station Room Directory

The module SHALL expose the station's exam-room directory over
`GET /api/v1/us/rooms` behind `us:order:create` (the room pick is a create-time
decision). The directory SHALL resolve the station's department rooms through the
`lumen-feign` system room adapter (`org.birdbro.lumen.feign.system`) calling the
provider's INTERNAL rooms read (`GET /api/v1/system/internal/org-rooms/list` — the
X-Internal-Key family, the NumberIssueController precedent) with the department resolved
from the station's configured department code (`lumen.us.department-code`), returning the
ENABLED rooms as slim rows (`id` + `name` only). A legacy `station-dept-id` MAY be used only
when no department code is configured; the code wins when both are present. The Sentinel
fallback SHALL return an empty list with the load error surfaced — a required field with no
options blocks the desk honestly.

#### Scenario: Station rooms list the department's enabled rooms

- **WHEN** the workbench requests `GET /api/v1/us/rooms`
- **THEN** the response lists the configured department code's enabled rooms as
  `{id, name}` rows, ordered by id

#### Scenario: Room service unavailability degrades to an honest empty list

- **WHEN** the department-code resolution or lumen-system room read fails (Sentinel fallback)
- **THEN** the endpoint returns an empty list and the station surfaces the load
  failure — the desk cannot submit a roomless order (the requirement is enforced at
  create time regardless)
