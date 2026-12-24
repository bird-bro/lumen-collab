# Batch 2 Brief — us-worklist-web（路由 + 映射 + 占位）

## Tasks（tasks.md 2.1-2.2）
2.1 `lumen-web/src/routes/menu-paths.ts`：CONSOLE_ROUTE_BY_COMPONENT 增加
    `'us/worklist/index': '/us/worklist'`
2.2 `lumen-web/src/router.tsx`：注册 `us/worklist` 路由（lazy 懒加载
    `@/pages/us/worklist`）+ `/us/diagnosis` 占位路由

## 事实
- 先例（router.tsx）：`UsRegistrationPage = lazy(() => import('@/pages/us/registration'))`
  （L49）+ `{ path: 'us/registration', element: <UsRegistrationPage /> }`（L105）——
  worklist 逐条镜像；占位路由：
  `{ path: 'us/diagnosis', element: <AntD Result status="info" title="诊断工作台建设中" subTitle="报告书写工作台将在后续提案落地（us-worklist-web 占位）" /> }`
  —— 内联元素不建文件（design 决策 4）；Result 从 antd import。
- 先例（menu-paths.ts）：L43-45 的注释形态（「US 工作站 ... fixture-verbatim」）——
  worklist 行注释指向 V58 种子（component key 逐字来自种子，种子由 Batch 1 产出：
  component `us/worklist/index`）。若 Batch 1 已完成，读种子文件核对 key 逐字一致；
  若 Batch 1 尚未合入，按简报值写（种子尚未存在时以本简报为契约）。
- 测试：`src/test/menu-paths.test.ts` / `workstations.test.ts` 既有断言——若它们对
  CONSOLE_ROUTE_BY_COMPONENT 做穷举断言，按其手法补 worklist 行（新文件不算；只允许
  在既有测试文件追加断言用例，不修改既有断言）。

## 纪律
- TDD：菜单映射是纯数据——先在 menu-paths.test.ts 追加「resolveMenuRoute('us/worklist/index')
  === '/us/worklist'」用例（RED），再改映射（GREEN）。
- L1：`cd lumen-web && pnpm build`（exit code）+ `pnpm test -- menu-paths`
- 不 commit；只允许改：menu-paths.ts、router.tsx、menu-paths.test.ts（追加用例）
- 停止条件：路由树结构与先例不符 / 占位要求与简报冲突 → BLOCKED

## 报告
`openspec/sdd/reports/us-worklist-web-batch2-report.md`（≤60 行）：RED/GREEN、build exit、
改动文件、menu-paths.test 追加的用例名。
