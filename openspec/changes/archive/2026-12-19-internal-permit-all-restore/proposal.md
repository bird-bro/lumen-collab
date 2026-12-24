# Proposal: internal-permit-all-restore

## Why

`us-template-personal-sev`'s application.yml edit deleted the batch-4 machine-read
exemptions (`/api/v1/setting/internal/rep-temps/tree`, `/api/v1/setting/internal/rep-temps/*/content`,
`/api/v1/setting/internal/exam-items/list`) while adding the personal family — but added
NO replacement entries for the personal paths either. Every US machine read went
token-guarded (the Feign call carries no user token): the US template panel answered its
honest-empty degrade for BOTH scopes (user report 2026-12-19), the personal
tree/content/create endpoints refused, and the US station's exam-items projection broke.
The existing internal-API tests missed it because they authenticate with a minted user
token (line-426 idiom), satisfying the token guard the deletion introduced.

## Capabilities

Backend config fix only — no delta specs (skip_specs).

## Scope

- `lumen-sev/lumen-system/src/main/resources/application.yml` — restore the three
  batch-4 entries and declare the personal family (`personal`, `personal/tree`,
  `personal/*/content`)
- `lumen-sev/lumen-system/src/test/java/.../InternalPermitAllConfigTests.java` — new
  config pin: the six machine-read paths must stay in `security.permit-all`

## Decision

- 2026-12-19: per-endpoint entries over a `**` wildcard (the list's family-comment
  precedent); the X-Internal-Key interceptor remains the only gate (MVC interceptors
  ride outside `web.ignoring()`).
