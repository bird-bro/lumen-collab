# patient-archive Specification

## Purpose
患者档案治理面：档案的受权查询、人口学修正与重复合并——服务端按 `patient:archive:*`
权限族门控，菜单树在 `数据 → 档案 → 患者档案` 下挂载该面。修正保存后的在途单据快照
刷新走既有 PATIENT_CHANGED outbox wiring（本能力不重建管道，仅声明门控与种子语义）。

## Requirements

### Requirement: Patient Archive Menu Seed

The system ledger SHALL seed the menu tree 数据 → 档案 → 患者档案（user ruling A 案
2026-12-02）: a type-M root 数据（up_id 0）, a type-M group 档案（path NULL）under it,
and a type-C page 患者档案（path `patients`，component `system/patients/index`，
perms `patient:archive:list`，sort within the group）under the group. Every seeded
statement SHALL be content-anchored and re-runnable as a row-count no-op（the V22/V58
纪律），and the seeded rows SHALL be granted to the admin role automatically（the V28
惯例）—— ONE F button node 修正档案（perms `patient:archive:update`）rides under the
page, seeded by V61 in the V15 F-node idiom with the role-1 auto-grant（the
correction-sev no-F non-goal left the update perm UNGRANTABLE — no menu row carried
it and lumen keeps the explicit role_menu model with no wildcard admin — so the PUT
answered A0301; superseded by patient-archive-page-sync, user review 2026-12-03）.

#### Scenario: A fresh install converges to the three-level tree

- **WHEN** the ledger applies the seed migration on a fresh schema
- **THEN** the tree reads 数据 → 档案 → 患者档案 with the page anchored by component
  `system/patients/index` and perms `patient:archive:list` with the 修正档案 F
  node (`patient:archive:update`) under it, and the admin role holds
  every seeded row

#### Scenario: Re-execution is a row-count no-op

- **WHEN** every seed statement re-runs against the live shared schema
- **THEN** no menu or role_menu row is added, removed, or changed

#### Scenario: The parallel report-status seed is not disturbed

- **WHEN** the seed migration runs against a schema that already carries the
  us-report-status-dict rows
- **THEN** only the new 数据/档案/患者档案 rows join — the ledger version is taken at
  implementation time as the next free lumen-system number（V59 occupied by the
  parallel line）

### Requirement: Patient Archive Access Control

The patient archive HTTP surface SHALL gate behind the `patient:archive:*` permission
family（user ruling 2026-12-02）: the paged archive list and the archive detail read
`patient:archive:list`; the demographics update and the merge confirmation
`patient:archive:update`. The internal Feign surface（resolve-or-register / lookup /
outbox）is UNCHANGED — department services keep their server-side identity chain
without patient perms. Tokenless requests answer the entry point's "203" and an
authenticated perm-less caller the A0301 deny envelope（the house deny semantics）.

#### Scenario: The page list and detail require the list perm

- **WHEN** an authorized client calls the paged archive list or the archive detail
- **THEN** the call passes only with `patient:archive:list`; a perm-less authenticated
  caller receives the A0301 deny envelope and nothing leaks

#### Scenario: The update and merge require the update perm

- **WHEN** a client puts a demographics update or confirms a merge
- **THEN** the call passes only with `patient:archive:update`; without it the deny
  envelope surfaces with nothing persisted

#### Scenario: Existing department flows are untouched

- **WHEN** the registration UI resolves a patient identity through the US internal
  surface（riding `us:order:create`）
- **THEN** no `patient:archive:*` perm is needed — the public archive surface gating
  does not reach the internal Feign paths

### Requirement: Patient Archive Correction Semantics

The archive update SHALL remain the demographics-only surface it is today（merged
rows immutable by the service guard）; the merge confirmation SHALL stay idempotent
(an already-merged row replays to the existing survivor). The correction page's
demographics write flows through the SAME endpoints — no new write semantics; the
post-save in-flight snapshot refresh rides the existing PATIENT_CHANGED outbox wiring.

#### Scenario: A merged archive refuses correction

- **WHEN** an update targets an already-merged archive row
- **THEN** the service guard refuses with nothing persisted (the observed guard
  behavior, unchanged)

#### Scenario: Correction propagates through the outbox

- **WHEN** an authorized correction saves
- **THEN** the archive row updates and the existing PATIENT_CHANGED outbox wiring
  fans the refreshed demographics to the patient's live order snapshots — no new
  propagation code in this capability
