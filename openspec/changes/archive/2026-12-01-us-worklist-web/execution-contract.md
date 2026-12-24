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

- **Change name**: us-worklist-web
- **Problem to solve**:
US 工作站目前只有登记台一个页面：登记完成后，医生没有任何列表面能看到检查单的全生命周期
（待诊断 → 诊断中 → 已完成），未来诊断工作台也没有进入口。EIS 参照系统在工作站里是
列表页 + 报告页双页形态（/ultrasonic/list + /ultrasonic/report），lumen 已裁决沿用该形态
（登记页固定 rail 不伸缩、worklist 独立保留，两入口并存各管一段——见
us-worklist 原型评审结论）。诊断页自身的书写工作台是下一个独立提案；本提案先落列表页
与其进入口。

<!-- AI: summarize the above into 1-2 sentences -->
- **In scope**: US 工作站新增「诊断列表」页（route `us/worklist`）：六状态 chips（dict-1031）+ 登记页宽态同款查询带 + 我的查询 + us-otable 九列宽表 + icon-only 诊断动作（跳 `/us/diagnosis` 占位）+ lumen-us V58 菜单种子。
- **Out of scope**: 报告预览/打印、解锁强解、呼叫/排队列、列设置 popover、诊断工作台本体（占位路由而已）、登记/取消等单据动作、在途 us-order-query-extend-2 的任何文件改动。
<!-- AI: extract 'Out of scope' items from the scope section above -->

## Approved Behavior

<!-- AI: review and confirm these verification scenarios -->
- `specs/us-station/spec.md`
5:### Requirement: Menu and Perms Seed
19:#### Scenario: Registration page joins the US workstation tree
27:#### Scenario: Worklist page joins the US workstation tree
- `specs/web-us-station/spec.md`
5:### Requirement: Worklist Page
45:#### Scenario: Worklist opens on today's pending queue
52:#### Scenario: Diagnosis action navigates to the workbench placeholder
58:#### Scenario: Status chips filter the list
64:#### Scenario: Menu wiring


## Design Constraints

- **Architecture/Decisions**:
1. **chips/状态标签走 dict-1031 id-anchored lookup，不复制登记页的私有映射** —— 在途提案已
   把 hard-coded 标签地图判了退役，新页从第一天就按新约定长；备选（复制 statusLabels 数组）
   会在归档同步后立刻变成第二处漂移源。
2. **种子版本 V58（接 us 台账现役 V57 尾），不用 V3 式小号** —— Flyway 按版本序执行，
   V8 插在 V56/V57 之前会以 out-of-order 拒迁移（flyway-duplicate/陈旧 target 教训族）。
3. **「诊断」动作 = 纯前端导航到 `/us/diagnosis?orderId=`**，不改单据状态 —— 检查开始/抢占锁
   属报告内核语义（EIS 的「首次进报告页置 1100」同构），本提案不偷跑。
4. **诊断页占位 = router 内联 stub（AntD Result 建设中）** —— 一个路由条目，零新文件；
   工作台提案整体替换该条目。备选（跳过占位、诊断按钮禁用）会让导航链路无法页测。
5. **worklist 页是登记页 idiom 的镜像实现，不抽公共组件** —— 登记页 4000+ 行属冻结面，
   never-modify 纪律下不做抽取重构；小段纯逻辑（hue 映射、标签解析）按登记页先例
   「重复而非上提」，等报告内核提案时若出现第三个消费方再议共享层。
- **Technical constraints**:
<!-- AI: fill from proposal Constraints -->
- 只接现有 wire 参数（`UsOrderPageQuery` 现役字段 + statusCounts + search-filters）；无契约的入口不渲染（挂起六查询字段、打印/解锁/呼叫一律不出现）。
- 样式逐 idiom 镜像登记页宽态（qFieldStyle/qLabelStyle/thStyle/chipsRow/us-otable/280 RangePicker/180 输入/token.fontSize 表头），不改登记页任何文件；小段纯逻辑重复不抽取（design D5）。
- 种子语句形态硬约束：内容锚点（up_id 0 + type W + title 超声工作站）、NOT-EXISTS 幂等、显式 `system.` 限定、注释行无分号、setval 尾；版本 V58（>现役 V57）。
- 权限族复用 `us:order:list`，无新 F 节点；页 affordances 随 `us:order:*`。

## Task Batches

<!-- AI: review task batching; adjust goals/inputs/outputs per batch -->
5:- [ ] 1.1 写 `lumen-sev/lumen-us/src/main/resources/db/migration/V58__us_worklist_menu_seed.sql`：诊断列表 C 页（component `us/worklist/index`、path `worklist`、perms `us:order:list`、sort 2，无 F 子节点）按 V3 语句形态（W 节点内容锚点 / NOT-EXISTS 幂等 / 显式 system. 限定 / 注释无分号）+ admin auto-grant + W 祖先 carry-over + setval 尾
6:- [ ] 1.2 种子重跑测试：lumen-us 测试套件覆盖「迁移完成后 W 节点带诊断列表 C 页 + admin 授权 + 幂等重跑零行变更」（对照 V3 种子测试的既有断言形态）
10:- [ ] 2.1 `src/routes/menu-paths.ts`：CONSOLE_ROUTE_BY_COMPONENT 增加 `'us/worklist/index': '/us/worklist'`（fixture-verbatim 注释指向 V58 种子）
11:- [ ] 2.2 `src/router.tsx`：注册 `us/worklist` 路由（lazy 懒加载 worklist 页）+ `/us/diagnosis` 占位路由（内联 Result「诊断工作台建设中」）
15:- [ ] 3.1 页测先行（`src/test/us-worklist-page.test.tsx`，vi.mock `@/api/us-orders` / `@/api/search-filters` / `@/utils/dict-items` 缝）：默认挂载=今日范围+已登记 chip、chips 六状态渲染+计数、诊断动作导航 /us/diagnosis、查询行字段序与重置、我的查询入口
16:- [ ] 3.2 `src/pages/us/worklist/index.tsx`：chipsRow（dict-1031 id-anchored，多选叠加）+ 单行查询带（检查时间 280 / 检查室 / 检查号 / 影像号 / 就诊卡号 / 患者姓名 / 来源 / 检查项目 + 查询/重置 + 我的查询 PAGE_KEY `us/worklist`）+ us-otable 九列宽表（sticky 表头 / ops 右钉 / hover 填充 / 两行患者格）+ ConsoleAction icon-only 诊断动作 + ConsolePagination + 空态
17:- [ ] 3.3 页测全绿：默认口径、chips 过滤联动 status IN、诊断导航带 orderId、重置语义、无死按钮（打印/解锁/呼叫不渲染）
21:- [ ] 4.1 `pnpm build` + 全量 `pnpm test` 绿（redirect 输出到文件，报 exit code + 计数）
22:- [ ] 4.2 对照 WHEN/THEN：web-us-station「Worklist Page」4 场景 + us-station「Menu and Perms Seed」新增场景逐条核销

## Test Obligations

<!-- AI: identify behaviors requiring failing-test-first from scenarios above -->
- **Behaviors requiring failing-test-first**: 页测先行（task 3.1 先于 3.2）：默认挂载=今日+已登记 chip；chips 六状态渲染+计数；诊断动作导航 `/us/diagnosis?orderId=`；chips 多选 → status IN 重查；重置语义；无死按钮（打印/解锁/呼叫不渲染）。种子重跑测试（task 1.2 先于迁移合入验证）：W 节点带诊断列表 C 页 + admin 授权 + 幂等重跑零行变更。
- **Required edge cases**: 空态（当日无单）；dict-1031 缺配时的 neutral fill + 枚举名兜底；诊断列空置 '—'（报告域未建的真实空态）；PAGE_KEY `us/worklist` 的我的查询存取隔离。
- **Regression-sensitive areas**: 登记页零改动（本提案不触碰其任何文件）——全量 `pnpm test` 守住；router/menu-paths 既有映射不动，仅追加。

## Execution Mode

- **Mode**: `SDD`
- **Selection rationale**: 9 tasks、跨两模块（lumen-us 种子 + lumen-web 页面）——超出 Batch Inline 的「同模块」条件，按机械规则落 SDD；两模块间无运行时依赖（页测 vi.mock 缝桩），progress.md 单槽账本按批次推进。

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
