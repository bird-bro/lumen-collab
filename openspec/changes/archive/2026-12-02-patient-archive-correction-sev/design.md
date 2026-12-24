# Design

## Context

患者域公共面（PatientController：分页/详情/修正/合并）已存在但无权限门控、无菜单
挂载；前端从不直呼 `/api/v1/patient/**`（身份解析走 US 内部面）。菜单树是内容锚定
种子驱动（V22/V58 纪律），console 三级结构 V5 已定；A 案菜单（数据→档案→患者档案）
为用户裁决 2026-12-02。并行线 us-report-status-dict 占用 lumen-system V59。

## Goals / Non-Goals

**Goals:**
- 菜单种子：数据(L1 M) → 档案(L2 M group) → 患者档案(L3 C, path `patients`,
  component `system/patients/index`, perms `patient:archive:list`)，admin 自动授权
- 权限族种子 + PatientController 公共面 `@PreAuthorize` 门控
  （list → 分页/详情；update → 修正/合并）
- 内部 Feign 面与既有调用流零破坏

**Non-Goals:**
- 不新建/修改任何患者端点行为（修正/合并语义照旧，spec 把守）
- 不做合并管理 UI 的细化（resolve-or-merge 确认 UI 属 web 变更的后续迭代）
- 不动报告域文件与 us-report-status-dict 的任何行
- 不设 F 按钮节点（V58 no-F 惯例）

## Decisions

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
  （证件号/就诊卡号/姓名过滤；六字段修正）；不满足按 never-modify → 重载补。
- **D4 测试缝**：门控测试用 @MockBean 套件基座先例（feign-consumer-test 缝桩）；
  种子测试照 UsWorklistMenuSeedTests 形态（JdbcTemplate 内容断言 + 重放 no-op），
  放 lumen-system 测试树。

## Risks / Trade-offs

- 门控收紧后若未来某科室前端直呼 `/patient/**` 会拿到 A0301——届时按页面挂对应
  权限，属预期行为（门控本意）。
- 种子与并行线同账本：版本取号冲突靠实现时以账本实况为准 + coordination gate 记录。
