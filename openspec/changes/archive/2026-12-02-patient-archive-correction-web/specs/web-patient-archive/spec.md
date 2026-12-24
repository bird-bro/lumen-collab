# Spec Delta — web-patient-archive

## Purpose

患者档案修正页（/system/patients）：受权查询档案、修正人口学字段、证件号变更的重复
检测确认流，以及修改登记单抽屉的"档案纠错"深链入口。走真后端（无 mock 层——页面
请求按后端实况呈现）。

## ADDED Requirements

### Requirement: Patient Archive Page

The page SHALL render a query band (证件号 / 就诊卡号 mono inputs + 姓名) driving the
paged archive list (姓名/性别/年龄/证件号/联系电话/档案状态/更新时间/操作 —
the WIRE-truth columns: 渠道/在途单据/卡号 live in other domains and stay off the
list, 2026-12-02),
with 查询/重置. Number columns SHALL read in the mono audit family at the 16px scale; the
建档渠道 SHALL ride the settled source-tag palette; the list SHALL ride the console page chrome
(ConsolePage). Rows SHALL gate behind `patient:archive:list` — a perm-less session renders
the perm-less degrade, never a fabricated empty result.

#### Scenario: The query band drives the paged list

- **WHEN** the operator fills 证件号 or 就诊卡号 or 姓名 and runs 查询
- **THEN** the page calls the patient archive page endpoint with the typed filters
  (mono values verbatim) and renders the returned rows with the reset affordance
  clearing the band

#### Scenario: A perm-less session degrades honestly

- **WHEN** the session lacks `patient:archive:list`
- **THEN** the page renders without the actionable surface (the deny envelope data
  shows as-is on request) — no fabricated rows, no mock layer

### Requirement: Archive Correction Drawer

点"修正档案" SHALL open the correction drawer (house drawer rulings: closable end /
平铺单列 / 控件同高 / 16px 回显): the LOCKED strip SHALL read 档案号 / 建档 / 最近修正 /
就诊卡号 (read-only — the card lives in the IDENTIFIER rows, a separate write surface
the correction page does not own), and the editable fields SHALL be exactly
姓名(required)/性别/出生日期/证件号/联系电话. Saving SHALL ride `patient:archive:update` through the archive
update endpoint; the drawer SHALL pin the hint stating the outbox auto-refresh (保存后
PATIENT_CHANGED 自动刷新该患者在途单据快照).

#### Scenario: A correction saves the six editable fields

- **WHEN** the operator edits any of the six fields and saves with
  `patient:archive:update`
- **THEN** the update posts the demographic block to the archive update endpoint and
  the list row re-reads reflecting the saved archive

#### Scenario: A merged archive surfaces the refusal verbatim

- **WHEN** the archive row is already merged and the operator saves
- **THEN** the backend guard refusal surfaces verbatim in the drawer and nothing
  pretends success

#### Scenario: 证件号变更 triggers the duplicate-archive confirmation

- **WHEN** the operator saves with a 证件号 DIFFERENT from the stored one
- **THEN** the drawer confirms before posting (the prototype's field-warning affordance
  becomes a save-time confirm) — a detected duplicate converts the save into the
  merge confirmation flow (resolve-or-merge), NEVER a silent overwrite; without
  `patient:archive:update` the save affordance is absent

### Requirement: Amendment Drawer Deep-Link Entry

The shared registration amendment surface (修改登记单, both hosts — wide drawer and
compact bench) SHALL render an "档案纠错 ↗" affordance in the identity locked row riding
`patient:archive:update` visibility (the surface stays read-only about identity —
the LINK navigates, the fields stay unwritable). The link SHALL navigate to
`/system/patients?patUid=<id>`; the archive page SHALL open WITH that patient's
correction drawer expanded (deep-link selection).

#### Scenario: The deep link opens the patient's drawer pre-selected

- **WHEN** the operator clicks 档案纠错 in the amendment drawer
- **THEN** the page navigates to /system/patients with the patient's uid and the
  archive page auto-opens that patient's correction drawer on arrival

#### Scenario: The amendment surface stays identity-unwritable

- **WHEN** the amendment surface renders with the new link
- **THEN** no identity field becomes editable there — the locked-identity ruling
  holds (us-station coordination ruling 4); the link is the ONLY identity-correction
  affordance
