# Tasks

## 1. 后端：V58 菜单种子（us 台账）

- [ ] 1.1 写 `lumen-sev/lumen-us/src/main/resources/db/migration/V58__us_worklist_menu_seed.sql`：诊断列表 C 页（component `us/worklist/index`、path `worklist`、perms `us:order:list`、sort 2，无 F 子节点）按 V3 语句形态（W 节点内容锚点 / NOT-EXISTS 幂等 / 显式 system. 限定 / 注释无分号）+ admin auto-grant + W 祖先 carry-over + setval 尾
- [ ] 1.2 种子重跑测试：lumen-us 测试套件覆盖「迁移完成后 W 节点带诊断列表 C 页 + admin 授权 + 幂等重跑零行变更」（对照 V3 种子测试的既有断言形态）

## 2. 前端：路由与映射

- [ ] 2.1 `src/routes/menu-paths.ts`：CONSOLE_ROUTE_BY_COMPONENT 增加 `'us/worklist/index': '/us/worklist'`（fixture-verbatim 注释指向 V58 种子）
- [ ] 2.2 `src/router.tsx`：注册 `us/worklist` 路由（lazy 懒加载 worklist 页）+ `/us/diagnosis` 占位路由（内联 Result「诊断工作台建设中」）

## 3. 前端：诊断列表页（TDD）

- [ ] 3.1 页测先行（`src/test/us-worklist-page.test.tsx`，vi.mock `@/api/us-orders` / `@/api/search-filters` / `@/utils/dict-items` 缝）：默认挂载=今日范围+已登记 chip、chips 六状态渲染+计数、诊断动作导航 /us/diagnosis、查询行字段序与重置、我的查询入口
- [ ] 3.2 `src/pages/us/worklist/index.tsx`：chipsRow（dict-1031 id-anchored，多选叠加）+ 单行查询带（检查时间 280 / 检查室 / 检查号 / 影像号 / 就诊卡号 / 患者姓名 / 来源 / 检查项目 + 查询/重置 + 我的查询 PAGE_KEY `us/worklist`）+ us-otable 九列宽表（sticky 表头 / ops 右钉 / hover 填充 / 两行患者格）+ ConsoleAction icon-only 诊断动作 + ConsolePagination + 空态
- [ ] 3.3 页测全绿：默认口径、chips 过滤联动 status IN、诊断导航带 orderId、重置语义、无死按钮（打印/解锁/呼叫不渲染）

## 4. 验证

- [ ] 4.1 `pnpm build` + 全量 `pnpm test` 绿（redirect 输出到文件，报 exit code + 计数）
- [ ] 4.2 对照 WHEN/THEN：web-us-station「Worklist Page」4 场景 + us-station「Menu and Perms Seed」新增场景逐条核销
