# Design

## Context

原型权威 `docs/prototypes/patient-archive-correction.html`（2026-12-02 用户过目）；
console 壳组件（ConsolePage/ConsoleToolRow）与 usePerm 惯例已在；后端端点已在
（分页/详情/修正/合并），sev 变更补门控。真后端纪律：无 mock 层，A0301 如实呈现。

## Goals / Non-Goals

**Goals:**
- /system/patients 页（查询带 + 列表 + 修正抽屉）+ 类型化 API 客户端 + 路由注册
- 入口②：RegistrationEditForm 身份锁定行"档案纠错 ↗"（双宿主）+ 深链预选
- 房规裁决落页面：抽屉关钮右上/平铺单列/钉底 hint/16px 回显/mono 数字/来源色板

**Non-Goals:**
- 不做合并管理 UI 的完整细化（证件号命中重复 → resolve-or-merge 确认只做保存时
  确认步；完整合并管理后续独立提案）
- 不做 mock 层/静态演示数据（既有页纪律）
- 不动 us-station 主 spec 与报告域文件

## Decisions

- **D1 路由与挂载**：`menu-paths.ts` 增 `system/patients/index → /system/patients`
  （component 键与 sev 种子一致——内容锚定契约）；页面组件
  `src/pages/system/patients/index.tsx` 用 ConsolePage 壳。
- **D2 API 客户端**：新 `src/api/patients.ts`——GET 分页 / GET {id} / PUT {id} /
  POST {id}/resolve-or-merge 四个类型化函数，从既有端点契约直写（无新契约）。
- **D3 证件号变更确认流**：保存时 diff 证件号 → 不同则 Modal.confirm 说明重复检测
  与合并语义 → 确认后先 PUT 更新；后端 resolve-or-merge 由确认流调用（命中检测的
  服务端语义以 sev 实现为准，前端只做确认步 + 结果如实呈现）。
- **D4 入口② 传参**：路由 query `patUid`；页面 mount 时有 patUid → 自动查询并
  展开该患者修正抽屉（详情 GET {id} 补全行数据）；深链对无权用户如实降级。
- **D5 测试缝**：vi.mock('@/api/patients') 套件缝桩（页面测试不假绿——断言走
  closest 就近作用域，vitest-jsdom 惯例）；入口② 回归由既有 us-registration-page
  套件扩展一条断言（链接存在 + 身份字段仍只读）。

## Risks / Trade-offs

- sev 门控未上线期间页面请求按 A0301 如实呈现（真后端纪律——不遮蔽，用户可见即
  提示部署依赖）。
- 证件号变更的合并语义依赖 sev 侧 resolve-or-merge 现状（最小合并幂等）；确认 UI
  与服务端检测的接缝在实现时对齐 design D3。
