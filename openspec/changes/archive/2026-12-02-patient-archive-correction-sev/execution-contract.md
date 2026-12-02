# Execution Contract

> Auto-generated compact bridge from planning artifacts.
> Do not duplicate full proposal/spec/design/tasks content here; cite source paths and line refs.
> Review AI-marked sections before applying. guard.sh checks contract existence + freshness.

## Source Map

- Proposal: `proposal.md`
- Specs: `specs/*/spec.md`
- Design: `design.md`
- Tasks: `tasks.md`

## Intent Lock

- **Change name**: patient-archive-correction-sev
- **Problem to solve**:
登记单的修改面被裁决**永不可写患者身份字段**（us-station spec Registration Order
Amendment，coordination ruling 4）：身份真相只有一份（患者档案/EMPI），在登记单上改身份
会分叉。前台发现档案错录（姓名/证件/电话等）时今天没有自助入口，只能找管理员改库。
患者域后端的修正端点（`PUT /patients/{id}`）、分页列表、详情、合并端点均已存在但
（a）公共面无权限门控、（b）没有菜单挂载点——前台到不了。本变更补齐服务端两块：
菜单树挂载（数据 → 档案 → 患者档案）+ `patient:archive:*` 权限族（种子 + 门控），
让 web 侧的档案修正页（patient-archive-correction-web）落在受控的门后面。
菜单结构为用户裁决 A 案一步到位（2026-12-02）：`数据`(L1 根) → `档案`(L2 分组) →

<!-- AI: summarize the above into 1-2 sentences -->
- **In scope**:

- **Out of scope**:
<!-- AI: extract 'Out of scope' items from the scope section above -->

## Approved Behavior

<!-- AI: review and confirm these verification scenarios -->
- `specs/patient-archive/spec.md`
11:### Requirement: Patient Archive Menu Seed
21:#### Scenario: A fresh install converges to the three-level tree
28:#### Scenario: Re-execution is a row-count no-op
33:#### Scenario: The parallel report-status seed is not disturbed
41:### Requirement: Patient Archive Access Control
51:#### Scenario: The page list and detail require the list perm
57:#### Scenario: The update and merge require the update perm
63:#### Scenario: Existing department flows are untouched
70:### Requirement: Patient Archive Correction Semantics
78:#### Scenario: A merged archive refuses correction
84:#### Scenario: Correction propagates through the outbox


## Design Constraints

- **Architecture/Decisions**:
- **D1 菜单种子走 lumen-system 账本**：菜单/权限行在 system schema；版本号实现时取
  下一空号（V59 被并行线占用）。内容锚定键：L1 根 = type M + title 数据 + up_id 0；
  L2 组 = type M + title 档案 + 父锚；页 = type C + component `system/patients/index`
  （组件键即唯一内容身份，V58 惯例）。admin 自动授权 = role 1 对每个新行 insert
  （V28 语句形态），幂等 by row-count no-op。
- **D2 门控注解位置**：`PatientController` 方法级 `@PreAuthorize("hasAuthority(...)")`
  —— RegistrationController 惯例；list 家族两读端点用 `patient:archive:list`，
  写端点（PUT 修正 + resolve-or-merge）用 `patient:archive:update`。不收紧
  `/internal/**`（InternalPatientController 不动）。
- **D3 修正页所需端点复用**：分页列表 `GET /patients`（PatientArchivePageQuery
  多号+姓名/拼音过滤）、详情 `GET /{id}`、修正 `PUT /{id}`、合并
  `POST /{id}/resolve-or-merge`。实现时核对 query/request 字段是否满足原型页面
- **Technical constraints**:
<!-- AI: fill from proposal Constraints -->

## Task Batches

<!-- AI: review task batching; adjust goals/inputs/outputs per batch -->
5:- [ ] 1.1 种子测试（lumen-system 测试树，UsWorklistMenuSeedTests 形态）：三级树内容
7:- [ ] 1.2 门控测试：分页/详情无 `patient:archive:list` → A0301 deny envelope；修正/
13:- [ ] 2.1 lumen-system 种子迁移（实现时取下一空号）：数据/档案/患者档案三行 + admin
15:- [ ] 2.2 `PatientController` 方法级 `@PreAuthorize` 门控（D2 矩阵）
16:- [ ] 2.3 核对 `PatientArchivePageQuery` / `PatientArchiveUpdateRequest` 字段 vs
21:- [ ] 3.1 `./mvnw -pl lumen-system -am test -q` + `-pl lumen-patient -am test -q`
23:- [ ] 3.2 verify.md L1/L2/L3 写证

## Test Obligations

<!-- AI: identify behaviors requiring failing-test-first from scenarios above -->
- **Behaviors requiring failing-test-first**: 
- **Required edge cases**: 
- **Regression-sensitive areas**: 

## Execution Mode

- **Mode**: `Inline` | `Batch Inline` | `SDD`
- **Selection rationale**: <!-- AI: choose based on task count and complexity -->

## Verification Dimensions

| Dimension | Status | Findings |
|:--|:--|:--|
| Completeness | Pending | - |
| Correctness | Pending | - |
| Coherence | Pending | - |

**Overall**: Pending

## Review Gates

- **Mandatory review points**: 
- **Blocking categories**: 

## Escalation Rules

- **When to rewind to proposing**: new scope appears; key design assumption wrong; interfaces change materially
- **When NOT to continue**: contract intent lock no longer matches proposal scope
