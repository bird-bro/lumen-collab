# Proposal

## Why

患者档案修正的前端面（coordination: patient-archive-correction）：登记台发现档案错录
时需要自助纠错入口，管理侧需要档案治理页的家。原型权威
`docs/prototypes/patient-archive-correction.html`（2026-12-02 用户过目）；菜单 A 案
（数据→档案→患者档案）与入口②（修改登记单抽屉跳转）均为用户裁决。后端端点已存在
（sev 变更只补门控与种子），本变更交付页面与两个入口。

## What Changes

- **Stack: lumen-web only（3 个文件族；无 API 契约变更——走既有 `/api/v1/patient/**`）**
  - 新页 `src/pages/system/patients/index.tsx`（路由 `/system/patients`，挂在
    数据 → 档案 → 患者档案 菜单下）：
    1. 查询带：证件号 / 就诊卡号（mono 输入）/ 姓名 + 查询/重置；
    2. 档案列表：姓名/性别/年龄/证件号/联系电话/档案状态/更新时间/操作（修正档案）
       ——wire 真相列（2026-12-02：渠道/在途单据/卡号不在档案面，各自留在单据域/
       identifier 域）；数字列 mono 16px；
    3. 修正抽屉：锁定条（档案号/建档/最近修正）+ 可改字段 姓名*/性别/出生日期/
       证件号/联系电话（就诊卡号只读展示——identifier 写面，另立提案）；**证件号变更触发重复档案检测提示**（命中合并走
       resolve-or-merge 确认，绝不静默覆盖）；钉底 hint 说明 outbox 自动刷新；
    4. `src/api/patients.ts` 类型化客户端（从既有 patient 端点契约直接写——端点
       已在，sev 侧只补门控，无新契约）。
  - `src/routes/menu-paths.ts`：`system/patients/index → /system/patients`。
  - **入口②**：`src/pages/us/registration/index.tsx` 修改登记单抽屉（双宿主共享的
    RegistrationEditForm 身份锁定区）加"档案纠错 ↗"跳转——带 patUid 到
    `/system/patients` 并自动展开该患者的修正抽屉（路由 query 传 patUid）。
  - 权限：页面挂 `patient:archive:list`，修正保存挂 `patient:archive:update`
    （usePerm 惯例；无权渲染降级，门控在 sev 侧）。
- **Spec sync**：新能力 `web-patient-archive`（页面行为 + 深链入口）；us-station
  主 spec 不动（入口② 是登记面的增量 chrome，行为归本能力声明）。

## Capabilities

### New Capabilities
- `web-patient-archive`: 患者档案修正页——受权查询/列表/人口学修正抽屉/证件号变更
  重复检测确认流/修改登记单深链入口。

### Modified Capabilities
<!-- 无：入口② 是新增 chrome，行为在本能力内声明；us-station 修正面行为不变。 -->

## Impact

- 无 mock 层——页面走真后端（vite 代理 /api/v1/patient/**，sev 门控上线后受
  patient:archive:* 管）；sev 未部署门前页面请求按 A0301 如实呈现（不遮蔽）。
- 修改登记单抽屉的增量：一行跳转 chrome，改正面行为零变化（回归由既有
  us-registration-page 套件把守）。
- 原型已获用户过目（2026-12-02）；页面实现按原型 + 房规抽屉裁决落地。
