# Spec Delta

## MODIFIED Requirements

### Requirement: Versioned PDF Archive

Every report instance SHALL keep a versioned PDF archive chain: each sign (submit,
including the compound-print sign) inserts one version row — 1-based version per
instance, archive status (PENDING / ARCHIVED / FAILED), pdf url, trigger source
(SUBMIT / COMPOUND_PRINT), operator and generated time — in the department schema,
sibling of the print log. The after-commit pipeline renders the report through the
print pipeline and settles the row ARCHIVED with its url, or FAILED on any degrade
(null template config, null shell, sidecar unreachable, storage error) — a degrade
never fails the sign transaction. Prior versions are immutable history: a re-sign
after 修改报告 (recall → edit → complete) appends version N+1 and never rewrites or
deletes earlier rows. The newest version row of ANY archive status is readable via
`GET /api/v1/us/reports/{orderId}/pdf-archive/latest` (newest by version desc; null
only when the report has no version rows at all — never signed): the face carries
the row's version, archive status and generated time, and `pdfUrl` only when that
row is ARCHIVED — a PENDING or FAILED newest row answers a null url and never
substitutes an older archived version's url (the download entry treats the absence
as no current PDF; user ruling 2026-12-10). The read requires the report perms
family and carries no side effects.

#### Scenario: Re-completion appends a new version and keeps history

- **WHEN** a signed report is recalled via 修改报告, edited, and completed again
- **THEN** a new version row N+1 is inserted and archived after commit, and version N
  and all earlier rows remain unchanged with their original urls

#### Scenario: Latest archive read answers the newest archived version

- **WHEN** `GET /api/v1/us/reports/{orderId}/pdf-archive/latest` is called for a report
  whose newest version row is ARCHIVED
- **THEN** the response carries that row's version number, pdf url, status ARCHIVED and
  generated time, and nothing is written

#### Scenario: A pending newest row answers a null url and never an older url

- **WHEN** the newest version row is PENDING (the after-commit render is still in
  flight) while an older version of the same report is ARCHIVED
- **THEN** the response carries the newest row's version number, status PENDING and
  generated time with a null pdf url — the older archived version's url is never
  returned as a substitute

#### Scenario: A failed newest row answers a null url with no fallback

- **WHEN** the newest version row settled FAILED while an older version of the same
  report is ARCHIVED
- **THEN** the response carries the newest row's version number, status FAILED and
  generated time with a null pdf url — the older archived version's url is never
  returned as a substitute

#### Scenario: Nothing archived answers null

- **WHEN** the latest-version read is called for a report with no version rows at all
  (never signed)
- **THEN** the response is null (没有数据不要显示) with no error

#### Scenario: Version rows are per instance and ordered

- **WHEN** a report's version rows are listed by version
- **THEN** versions are consecutive from 1 with one row per sign event, each carrying
  its trigger source, operator and generated time
