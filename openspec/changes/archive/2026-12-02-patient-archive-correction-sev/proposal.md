# Proposal

## Why

登记单的修改面被裁决**永不可写患者身份字段**（us-station spec Registration Order
Amendment，coordination ruling 4）：身份真相只有一份（患者档案/EMPI），在登记单上改身份
会分叉。前台发现档案错录（姓名/证件/电话等）时今天没有自助入口，只能找管理员改库。
患者域后端的修正端点（`PUT /patients/{id}`）、分页列表、详情、合并端点均已存在但
（a）公共面无权限门控、（b）没有菜单挂载点——前台到不了。本变更补齐服务端两块：
菜单树挂载（数据 → 档案 → 患者档案）+ `patient:archive:*` 权限族（种子 + 门控），
让 web 侧的档案修正页（patient-archive-correction-web）落在受控的门后面。

菜单结构为用户裁决 A 案一步到位（2026-12-02）：`数据`(L1 根) → `档案`(L2 分组) →
`患者档案`(L3 页面)——产品叙事选择，记录在 coordination 文档（驳回 B 案渐进路径；
V28→V30 升根契约留档）。

## What Changes

- **Stack: lumen-sev（lumen-system + lumen-patient，2 个模块；无 API 契约变更）**
  - `lumen-system` 新种子迁移（实现时取账本下一空号，V59 已被并行线占用）：
    1. 新 L1 根目录 `数据`（type M，up_id 0）；
    2. 其下 L2 分组 `档案`（type M，path NULL——V5 分组惯例）；
    3. 其下 L3 页面 `患者档案`（type C，path `patients`，component
       `system/patients/index`，perms `patient:archive:list`）；
    4. 权限按钮/语义沿用页面级 perms（修正动作 rides `patient:archive:update`，
       不设 F 节点——V58 的 no-F 惯例）；
    5. admin（role 1）自动授权全部新行（V28 惯例）；
    6. 全语句内容锚定 + 幂等可重放（V22/V58 纪律）。
  - `lumen-patient` `PatientController` 加 `@PreAuthorize` 门控（RegistrationController
    惯例）：`GET /patients`（分页）与 `GET /{id}`（详情）→ `patient:archive:list`；
    `PUT /{id}`（修正）与 `POST /{id}/resolve-or-merge`（合并确认）→
    `patient:archive:update`。现有前端从不直呼 `/api/v1/patient/**`（身份解析走
    US 内部面 `POST /us/patients/resolve`，RegistrationController 注释明示 no
    patient:* perms client-side），加门控不破坏既有流；内部 Feign 面
    (`/internal/**`) 不动。
  - 端点复用盘点（不重建）：分页/详情/修正/合并端点均已存在（见 coordination
    文档决策 5）；若实现时核对 `PatientArchiveUpdateRequest` / `PatientArchivePageQuery`
    发现字段或过滤不满足页面需要，按 never-modify → 重载惯例补，不修改既有签名。
- **Spec sync**：新增能力 `patient-archive`（见 specs/）；us-station / api 主 spec
  不动（修正端点行为不变，只加门控——门控是部署面而非契约面，权限族在
  patient-archive delta 内声明）。

## Capabilities

### New Capabilities
- `patient-archive`: 患者档案治理面——档案分页查询 / 详情 / 人口学修正 / 重复合并
  的权限门控与菜单挂载；修正保存后经既有 PATIENT_CHANGED outbox 自动刷新在途单据
  快照（管道已落地，本能力只声明门控与种子）。

### Modified Capabilities
<!-- 无：既有患者端点行为不变，仅加权限门控（部署面）。 -->

## Impact

- 无 API 契约变更、无 schema 变更（种子只插菜单/权限行）；lumen-patient 控制器加注解。
- 既有调用方零破坏（US 内部面不经公共 PatientController）。
- web 侧配套 = patient-archive-correction-web（页面 + 跳转入口）；跨栈 gate 见
  coordination 文档。
- 归档前需两栈 verify 全 PASS（coordination gate）。
