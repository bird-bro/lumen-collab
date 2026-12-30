# Spec Delta — exam-setting

## MODIFIED Requirements

### Requirement: Body Map Menu and Perms Seed

The `system` ledger SHALL seed the `setting:bodymap:*` permission anchors under the
检查部位 menu (the C row whose component column is `setting/exam-body/index`) — NOT
under a standalone 部位示意图配置 C page — by re-parenting the existing
`setting:bodymap:{create,update,delete}` F rows there AND inserting one new F row
(示意图配置, perms `setting:bodymap:list`) to carry the `list` gate the retiring C row
anchored; the merge migration SHALL ALSO retire the historical 部位示意图配置 C row
(component `setting/body-map/index`) and its role_menu rows, with admin auto-grant
covering the new F row. Perm strings, the `/api/v1/setting/body-maps|lesion-tags`
contract and both config tables' schemas are unchanged — the F buttons remain the
grantable vehicle for the API-side `setting:bodymap:*` gates. Everything follows the
established seed discipline: content-only anchors (type/perms — never ids), explicit
`system.` qualification, grant carry-over, setval tails, and every statement
re-running as a row-count no-op on a fresh or migrated database.

#### Scenario: Seed applies to a fresh database and re-runs as a no-op

- **WHEN** the `system` ledger migrates a fresh database and then re-runs the seed
  migration
- **THEN** the four bodymap F buttons exist exactly once under the 检查部位 menu with
  their perms, no 部位示意图配置 C row exists, role 1 holds the whole chain, and the
  second run inserts nothing

#### Scenario: Perm grant path survives the merge

- **WHEN** an administrator grants the re-homed bodymap buttons to a role through the
  检查部位 menu's button list
- **THEN** the API-side `setting:bodymap:*` gates accept that role's requests exactly
  as before the merge
