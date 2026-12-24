# web-patient-archive Specification

## Purpose
患者档案修正页（/system/patients）：受权查询档案、修正人口学字段、证件号变更的重复
检测确认流，以及修改登记单抽屉的"档案纠错"深链入口。走真后端（无 mock 层——页面
请求按后端实况呈现）。

## Requirements

### Requirement: Patient Archive Page

The page SHALL render a query band (证件号 / 就诊卡号 mono inputs + 姓名 — the
inputs' allowClear covers clearing, NO 重置 button, the 2026-12-02 users-page
parity ruling) driving the paged archive list (患者/性别/出生日期/档案状态/更新时间/
操作 — the WIRE-truth columns: 证件号/联系电话/渠道/在途单据/卡号 stay OFF the
list, user ruling 2026-12-03 不要显示). patient-archive-page-sync (user rulings
2026-12-03, 项目级统一): the list SHALL ride the station table grammar (the
/us/worklist `us-otable` mirror) — the two-line pinned patient cell (L1 name
20px/500 ellipsis, L2 the computed age alone), 性别 in its own narrow centered
column reading the dict-1004 word (the stored gender IS the dict CODE — 100401 男 /
100402 女 / 100403 未知), 出生日期 in its own centered stamp column (the stored
YYYY-MM-DD), the RCP status pill (PROVISIONAL → amber 预建档, RESOLVED → blue
已建档; merged rows never render — the query returns live-unmerged rows only), the
sticky header + the injected row-hover fill + fixed width+minWidth columns with the
horizontal scrollbar as the release valve; NO row stripe (one hue on every row
carries no data — user ruling 2026-12-03). 没有数据不要显示 (project rule
2026-12-03): absent values render BLANK — never an em-dash filler, never a
placeholder word (the stale mono audit family and the flat 0/1/2 gender ints are
superseded). The list SHALL ride the console page chrome (ConsolePage — the query
band and the pager keep the console chrome). Rows SHALL gate behind
`patient:archive:list` — a perm-less session renders the perm-less degrade, never
a fabricated empty result; the 修正档案 affordance SHALL gate behind
`patient:archive:update` (the V61-seeded F button node).

#### Scenario: The query band drives the paged list

- **WHEN** the operator fills 证件号 or 就诊卡号 or 姓名 and runs 查询
- **THEN** the page calls the patient archive page endpoint with the typed filters
  (mono values verbatim) and renders the returned rows

#### Scenario: A perm-less session degrades honestly

- **WHEN** the session lacks `patient:archive:list`
- **THEN** the page renders without the actionable surface (the deny envelope data
  shows as-is on request) — no fabricated rows, no mock layer

### Requirement: Archive Correction Drawer

点"修正档案" SHALL open the correction drawer in the house drawer rulings (closable
end / the vertical `Form` fields / the footer save button — the 2026-12-03 与其他
抽屉页统一 ruling; the hand-rolled left-label grid retired): the drawer TITLE SHALL
carry the 档案号 (the patId mono echo) and the BOTTOM pinned strip SHALL read 建档 /
最近修正 (the 2026-11-24 sticky slot above the footer, user ruling 2026-12-03;
the cardNo lives in the IDENTIFIER rows, a separate write surface the correction
page does not own). The editable fields SHALL be exactly
姓名(required)/性别/出生日期/证件号/联系电话 — the 性别 radio rides the dict-1004
codes verbatim (value = the stored code; the stale 0/1/2 ints superseded); 证件类型
never edits and posts back verbatim. Saving SHALL ride `patient:archive:update`
through the archive update endpoint (the outbox hint DELETED — user ruling
2026-12-03 删除不需要).

#### Scenario: A correction saves the five editable fields

- **WHEN** the operator edits any of the five fields and saves with
  `patient:archive:update`
- **THEN** the update posts the demographic block (证件类型 echoed verbatim) to the
  archive update endpoint and the list row re-reads reflecting the saved archive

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
