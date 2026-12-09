# system-data Specification (DELTA)

## ADDED Requirements

### Requirement: User Preference Storage

The system schema SHALL own a generic per-user preference store: `user_pref` (id,
user_id, pref_key, pref_value, unique on (user_id, pref_key), plus the standard audit
columns) with endpoints under `/api/v1/system/user-prefs/{key}` (GET reads the current
authenticated user's value, PUT writes it; the user always derives from the token — no
cross-user access). Keys are a server-side registry: PUT rejects unregistered keys and
values outside the key's allowed set. The first registered key is
`us.report.editorFontSize` with allowed values 13 / 15 / 16 / 18 (the editor font-size
ladder); an absent row means the default 14. The store is generic so later
preferences (window layout, defaults) reuse it without new tables.

#### Scenario: Preference persists per user

- **WHEN** the current user PUTs 16 for key `us.report.editorFontSize` and later GETs
  the same key
- **THEN** the value 16 is returned; another user's GET of the same key still returns
  their own row (or default)

#### Scenario: Unregistered key is rejected

- **WHEN** a PUT targets a key that is not in the server-side registry
- **THEN** the write is rejected with a validation error and nothing is stored

#### Scenario: Out-of-ladder value is rejected

- **WHEN** a PUT sets `us.report.editorFontSize` to 14 (not on the 13/15/16/18 ladder)
- **THEN** the write is rejected; a subsequent GET returns the previously stored value
  (or the default when none)

#### Scenario: Absent preference reads as default

- **WHEN** a GET targets a registered key with no row for the current user
- **THEN** the response carries the null value (client applies the key's documented
  default, 14 for the editor font size)
