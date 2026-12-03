# Spec Delta

## ADDED Requirements

### Requirement: Dict Items Batch Map

`lumen-system` SHALL expose a read-only batch lookup
`GET /api/v1/system/dicts/detail/map` (no parameters) that resolves EVERY live+enabled dict
catalog in ONE call: the response `data` is a JSON object keyed by catalog id (the
`Map<Integer, List<DictItemDto>>` integer keys serialize as decimal strings) whose values carry
the SAME slim `{code, value}[]` projection (plus the OPTIONAL `tag` display-metadata key,
`@JsonInclude(NON_NULL)`) as the `items-by-id/{catalId}` twin, ordered by `sort` ascending
within each catalog. A catalog with no live+enabled details - unknown, deleted, or disabled
catalog, or zero enabled detail rows - is ABSENT from the map (the caller normalizes an absent
key to an empty vocabulary). The endpoint is for page-vocabulary consumers such as the
workbenches and is authenticated-only (no permission string - see auth-rbac). The
single-catalog lookups (`GET /api/v1/system/dicts/detail/items-by-id/{catalId}`,
`GET .../items/{catalogName}`) remain live and unchanged.

#### Scenario: Every live catalog resolved in one call

- **WHEN** an authenticated client calls `GET /api/v1/system/dicts/detail/map`
- **THEN** the envelope carries `code: "200"` with a `data` object carrying a key per live+
  enabled catalog (e.g. `"1004"`), each value the catalog's live enabled details as
  `{code, value}[]` (plus the optional `tag` key where configured) ordered by `sort` ascending

#### Scenario: Catalog without enabled details is absent, not an error

- **WHEN** the live catalog set includes one whose details are all disabled, or a catalog is
  disabled/deleted outright
- **THEN** the envelope still carries `code: "200"` and that catalog id has NO key in `data`
  (the absent key is the caller's empty-vocabulary signal, mirroring the single lookup's
  empty-array degradation)

#### Scenario: Batch lookup requires authentication but no permission string

- **WHEN** an authenticated user WITHOUT `system:dict:list` calls the endpoint
- **THEN** the request succeeds (`code: "200"`) - the dict page gate does not apply
- **AND** an unauthenticated call is rejected like every other endpoint

#### Scenario: Single-catalog lookups stay live

- **WHEN** any client calls `GET /api/v1/system/dicts/detail/items-by-id/1004`
- **THEN** the response is unchanged from the existing contract (the batch endpoint is additive)
