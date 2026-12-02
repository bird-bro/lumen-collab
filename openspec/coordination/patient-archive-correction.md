# Coordination: patient-archive-correction（患者档案修正）

跨栈特性（sev + web），本协作文档追踪两个登记变更 + 共享裁决。原型权威：
`docs/prototypes/patient-archive-correction.html`（2026-12-02 用户过目）。

## Why

登记单的修改面被裁决**永不可写患者身份字段**（coordination ruling 4，us-station spec
Registration Order Amendment 原文）——身份真相只有一份（患者档案/EMPI），在登记单上改
身份会分叉。前台发现档案错录时需要自助纠错入口；同时菜单树需要一个"数据治理面"的家。

## Settled decisions（用户裁决 2026-12-02）

1. **菜单结构 = A 案一步到位**：新 L1 根 `数据`（type M）→ L2 分组 `档案`（type M，
   path NULL）→ L3 页面 `患者档案`（type C，path `patients`，component
   `system/patients/index`，路由 `/system/patients`）。产品叙事选择（用户知情拍板，
   驳回 B 案"先 L2 后升根"的 V28→V30 渐进路径——升根契约仍留档：数据族 ≥2 家族时
   可照 V30 升 L1）。
1b. **列表列 wire 修正**：原型里的 建档渠道/在途单据/就诊卡号 列不在档案 wire 上
   （渠道/单据属单据域、卡号属 identifier 域）——列表按 wire 真相收敛，查询带的
   cardNo 过滤保留（EXISTS 探针已实现）；卡号/单据展示随 identifier 域提案补。
2. **入口②**：修改登记单抽屉身份锁定区放"档案纠错 ↗"跳转（spec 已钉的 the
   amendment UI links）——带 patUid 到 `/system/patients` 并自动展开该患者的修正
   抽屉；compact 台面的横条身份区同样带入口（双宿主都在）。
3. **修正抽屉形态**（原型钉死）：锁定条（档案号/建档/最近修正）+ 可改字段
   姓名*/性别/出生日期/证件号/联系电话/就诊卡号；**证件号变更触发重复档案检测**
   （命中 → 合并确认 resolve-or-merge，绝不静默覆盖）；抽屉钉底 hint 说明 outbox
   自动刷新（PATIENT_CHANGED → refreshPatientSnapshot，wiring 已在 spec 落地，
   本特性不重建管道）。
4. **权限族**：`patient:archive:list`（分页/详情）+ `patient:archive:update`
   （修正）。后端用 `@PreAuthorize(hasAuthority(...))`（RegistrationController
   惯例）加到 PatientController 公共面；既有前端从不直呼 `/api/v1/patient/**`
   （身份解析走 US 内部面，RegistrationController 注释明示 no patient:* perms
   client-side），加门控不影响既有流。菜单种子照 V28 惯例内容锚定 + admin 自动授权；
   lumen-system 账本下一个空号在实现时取（V59 已被并行线 us-report-status-dict 占用）。
5. **后端端点已存在的盘点**（实现时复用，不重建）：`GET /patients`（分页，多号 +
   姓名/拼音过滤）、`GET /{id}`（详情，合并行仍可查）、`PUT /{id}`（人口学更新，
   合并行不可改由 service guard 把守）、`POST /{id}/resolve-or-merge`（最小合并幂等）。
   sev 侧新增面预计只有：门控注解 + 权限/菜单种子；若 PUT 缺字段或分页过滤不满足
   页面需要（以实现时核对 PatientArchiveUpdateRequest / PatientArchivePageQuery 为准），
   按"never modify → 重载"惯例补。

## Change registry

| Change | Stack | Scope |
|:--|:--|:--|
| `patient-archive-correction-sev` | lumen-sev | 菜单种子迁移（数据→档案→患者档案）+ patient:archive:* 权限种子与门控 + admin 自动授权 |
| `patient-archive-correction-web` | lumen-web | /system/patients 页（查询带/列表/修正抽屉）+ menu-paths 路由 + 修改登记单抽屉"档案纠错"跳转（双宿主） |

## Dependencies（实现期新增 2026-12-02）

- web 列表滚动依赖并行线 us-report-status-dict-web 的**共享层**改动（console-shell
  ConsoleTable scrollX/fill + basic-layout.css + PAGER_HEIGHT 48）——页面自身已迁移
  （患者列表七列定宽 + scrollX 1015）。**归档排序：并行线先归档/提交共享层，本对
  变更随后**；若并行线先归档，其 console-shell 提交需在两变更归档前落库。

## Gates

- 每栈独立 verify；**两个变更全部 PASS 后批量归档**（跨栈 gate）。
- 并行线 us-report-status-dict 占用了 lumen-system V59 与报告域——本特性不碰报告
  域文件，种子版本取号在实现时以账本实况为准。
