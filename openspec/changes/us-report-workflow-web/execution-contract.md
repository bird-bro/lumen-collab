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

- **Change name**: us-report-workflow-web
- **Problem to solve**:
报告域后端（`us-report-workflow-sev`，verify PASS 后启动本 change）提供了报告实例/锁/临时池/贴图/历史的真后端，web 侧还没有任何诊断面——US 工作站的收尾环节（登记→检查→**报告**）缺书写工作台。原型权威 `docs/prototypes/us-diagnosis-workbench.html` v2 已经 2026-12-02 二十余轮评审拍板收口，本 change 把它对真后端落地。

<!-- REVIEWED: summarize the above into 1-2 sentences -->
- **Intent summary**: 把已拍板的 US 诊断工作台原型对真后端落地——诊断页 `/us/report/:orderId` 三栏工作台（队列 rail + 报告纸面三段书写 + 模板库/影像），共享队列组件字节保真提取，采集浮窗/两段式贴图/模板套用回填/历史对比/动作条全量实现。
- **In scope**: 共享 QueueRail/QueueOrderCard 提取 + 诊断队列宿主（1.x）；路由 + 三栏壳 + 锁冲突遮罩 + api 客户端（2.x）；三大段渲染/测值控件/患者条/自动保存（3.x）；采集浮窗/F7/两段式贴图/模板套用回填（4.x）；图标列弹层/对比抽屉/动作条/操作记录（5.x）；全量验证（6.x）。
- **Out of scope**: 打印机制（tile 入口保留，归打印提案）；报告域后端（us-report-workflow-sev 已交付）；登记面视觉行为变化（字节保真）；多人对比面板内容（占位）；纸面段落式排版选项（后续）。
<!-- REVIEWED: extract 'Out of scope' items from the scope section above -->

## Approved Behavior

<!-- REVIEWED: review and confirm these verification scenarios -->
- `specs/web-us-station/spec.md`
5:### Requirement: Diagnosis Page Shell
14:#### Scenario: Entering from a queue card opens the locked workbench
20:#### Scenario: A foreign lock renders the frosted mask
26:### Requirement: Diagnosis Queue Rail
39:#### Scenario: Queue cards render with report-status slots
46:### Requirement: Report Paper Three-Block Writing
62:#### Scenario: The paper renders the three blocks from the applied template
69:#### Scenario: Prose typed on the paper lands in findingsText
74:### Requirement: Measure Input Control
84:#### Scenario: Measure rows flow two-per-row with unit suffixes
91:### Requirement: Capture Float Window
102:#### Scenario: F7 grabs a frame into the staging pool
108:#### Scenario: Minimized window keeps capturing from the queue
114:### Requirement: Staging Pool and Paste
123:#### Scenario: Drag reorder renumbers both surfaces
129:#### Scenario: Pasting a staged frame promotes it to a numbered image
135:### Requirement: Template Tree and Apply
142:#### Scenario: Applying a template rebuilds the section area after confirm
149:### Requirement: History Compare Side Rail
158:#### Scenario: Checking history rows enables the compare drawer
163:### Requirement: Action Bar and Autosave
174:#### Scenario: Autosave fires on findings edits in 诊断中
180:#### Scenario: Submit signs and the exit tile stays leftmost


## Design Constraints

- **Architecture/Decisions**:
1. **锁冲突优先**：enter 失败即渲染毛玻璃遮罩（只留退出）——先做冲突路径再写书写路径（TDD 顺序）。
2. **自动保存** = 5s debounce（节区/测值/所见/意见任何变更置 dirty）；`PUT draft` 全量 content；仅诊断中生效；动作条右端绿点+时间指示。提交前 flush。
3. **测值控件** = 受控 InputNumber（AntD `InputNumber` + `suffix` slot（addon 后缀形态），单位只读；hover 出步进钮=AntD 默认）；栅格 = CSS `repeat(auto-fill, minmax(300px,1fr))`；超差态由 draft 响应 envelope 驱动红框红字。
4. **拖拽** = HTML5 dnd（原型同款逻辑：insertBefore + 编号即时重算），落 `PUT images/order` 批量回写；纸面条与面板同一列表 state。
5. **浮窗** = 固定定位 div（非 AntD Modal）：拖拽（pointer events）、最大化 600×480（localStorage 键 `us-capture.window`）、最小化悬挂 chip；getUserMedia 流生命周期挂窗口开关；F7 = `document.onkeydown` + debounce(300ms) + canvas 抓帧（EIS YmCamera 同构）；快捷键可配置（localStorage `us-capture.shortcutKey` 默认 F7）。
6. **图标列** = 44px 竖列（页面最右 flex item）；弹层 absolute 向左（298px 宽）；勾选态驱动 对比（n）；对比抽屉 = AntD Drawer 960px 双栏报告 mini 纸面（只读 content 渲染 + 贴图）。
7. **三大段渲染** = content 驱动纯函数：sections → 测量段（节名 lead + m-grid），findingsText/impression → 两个大 textarea；套用模板 = confirm 后重建 sections 骨架（值清空）+ 回填模板所见/意见（rep-temp-content-v3 2026-12-03：模板 finding/impression 两列固定文本随套用写入 findingsText/impression；回填字段来自该变更的内部契约 `/internal/rep-temps/{id}/content`，任务 4.4 实现排在其合入之后）。
8. **4px 节奏 + 锁视口** = 页面级 CSS 变量（`--wb-gap: 4px`）；workbench 高度 `calc(100vh - shell)`，滚动吞进卡内（worklist 同款断言：`[aria-label]` closest 圈控件）。
9. **测试缝**：api 模块 `vi.mock('@/api/us-report')`（runtime 真后端不受影响）；拖拽用 dnd 事件模拟；F7 用 keydown 派发；autosave 用 fake timers；验证 vitest-jsdom 六坑（picker Enter 提交/overlay 断行为/Select textContent 子串/带载抖动按静机全量重跑）。
- **Technical constraints**: React 18 + TS strict + AntD 5（design tokens，禁红主色外随意 hex）；类型自 api spec、不发明端点；真后端无 mock 层（运行时直连，`pnpm dev` 需 `VITE_API_ENTRY_URL`），单测缝 `vi.mock('@/api/...')`；锁视口无页面级滚动（worklist 同款 `[aria-label]` closest 断言）；vitest jsdom 六坑纪律；跨域禁令（不动 Java、不动 openspec/specs/）。

## Task Batches

<!-- REVIEWED: review task batching; adjust goals/inputs/outputs per batch -->
7:- [ ] 1.1 红：登记页现状 DOM 快照基线（窄栏卡片流 anatomy 断言）→ 提取 `src/pages/us/shared/QueueRail.tsx` + `QueueOrderCard.tsx`
8:- [ ] 1.2 登记页改共享消费——改造前后快照字节相等（DOM/视觉零变化）+ 登记页既有测试全绿
9:- [ ] 1.3 红：诊断队列槽位测试（1032 chips/呼叫 icon/进入·诊断时刻/我·锁定徽章/检查室下拉）→ 绿：报告队列宿主接共享组件
13:- [ ] 2.1 红：路由 `/us/report/:orderId` + 三栏壳 + 右缘图标列渲染 + 锁视口断言（无页面级滚动）→ 绿：页面骨架
14:- [ ] 2.2 红：enter 失败毛玻璃遮罩（owner 身份 + 时刻 + 仅退出）→ 绿：冲突路径
15:- [ ] 2.3 `src/api/us-report.ts` / `us-capture.ts` / `us-report-template.ts` 客户端（类型自 api spec）
19:- [ ] 3.1 红：三大段渲染（测量段=节名裸显+测值栅格；所见 260/意见 160 大输入区；无增删节控件）→ 绿：content 驱动渲染
20:- [ ] 3.2 红：测值控件（InputNumber 单位后缀只读、hover 步进、auto-fill 两列、超差红框红字可编辑）→ 绿
21:- [ ] 3.3 红：患者条四行序 + 状态 chip 右上 + US 水印条内右下 + 标题行不存在断言 → 绿
22:- [ ] 3.4 红：5s 自动保存（dirty→draft PUT、指示器时间戳、仅诊断中、提交前 flush）→ 绿（fake timers）
26:- [ ] 4.1 红：采集浮窗（拖拽/最大化/localStorage 窗口设置/最小化悬挂）→ 绿
27:- [ ] 4.2 红：F7 快捷键 debounce 抓帧入池（可配置键；免锁旁路——队列态可采）→ 绿（keydown 派发）
28:- [ ] 4.3 红：两段式面板（双击转贴图/取消贴图回池/拖拽重排编号即时重算且纸面条同源）→ 绿（dnd 模拟）
29:- [ ] 4.4 红：模板树 + 套用 confirm 重建节区（值清空）+ 回填模板所见/意见（回填文本依赖 rep-temp-content-v3 内部契约合入）→ 绿
33:- [ ] 5.1 红：图标列弹层（历史/同名列表 + 红点角标 + 整行勾选 + 对比（n）联动）→ 绿
34:- [ ] 5.2 红：对比抽屉（勾选报告并排只读渲染）→ 绿
35:- [ ] 5.3 红：动作条矩阵（退出最左独立组/危急值 tile 亮红切换/打印 COMPLETED 门控/完成报告提交即签回队列）→ 绿
36:- [ ] 5.4 操作记录弹层（时间线，内容可插回为后续 polish——占位渲染）
40:- [ ] 6.1 `pnpm test` 全绿 + `pnpm build` 过；与 registration/worklist 镜像 diff（rides the LIVE idiom）
41:- [ ] 6.2 `openspec validate us-report-workflow-web` PASS；verify.md（L1 构建 / L2 spec 对齐 / L3 测试）

## Test Obligations

<!-- REVIEWED: identify behaviors requiring failing-test-first from scenarios above -->
- **Behaviors requiring failing-test-first**: ①锁冲突毛玻璃遮罩（foreign lock → owner 身份+时刻+仅退出）②三大段 content 驱动渲染（无增删节控件、findingsText 落 content 字段）③测值控件超差红框由 draft envelope 驱动 ④自动保存 dirty→PUT draft（仅诊断中、提交前 flush、指示器时间戳）⑤采集浮窗（拖拽/最大化/localStorage/F7 debounce 抓帧）⑥两段式贴图（双击转贴图/取消回池/拖拽重排双面同源编号重算）⑦模板套用 confirm 重建节区 + 回填所见/意见（rep-temp-content-v3 契约字段）⑧动作条矩阵（退出最左/危急值亮红/打印 COMPLETED 门控/提交即签）。
- **Required edge cases**: enter 双 token 路径（REGISTERED/IN_EXAM）；锁冲突 owner 展示；enter 空 sections 文档 skeleton；重排后贴图编号连续；localStorage 键（us-capture.window/shortcutKey）；50+ 测值行渲染不塌。
- **Regression-sensitive areas**: 登记页 DOM 字节快照（1.2 共享消费前后字节相等——快照测试先行）+ 登记页既有套件全绿；worklist 镜像 idiom diff（6.1）；vitest-jsdom 六坑（picker Enter/overlay/Select textContent/带载抖动）。

## Execution Mode

- **Mode**: `SDD`
- **Selection rationale**: 20 任务跨 6 组、组间强依赖链（1.x 组件提取 → 2.x 页壳 → 3.x 书写面 → 4.x 采集/模板 → 5.x 收尾 → 6.x 验证），且 1.2 字节保真、4.4 依赖已归档契约字段——按组派 implementer（批 1=1.2+1.3；批 2=2.1-2.3；批 3=3.1-3.4；批 4=4.1-4.4；批 5=5.1-5.4；批 6=6.1+6.2 验证）。

## Verification Dimensions

| Dimension | Status | Findings |
|:--|:--|:--|
| Completeness | Pass | 20 任务全覆盖 proposal 面；Approved Behavior 14 scenario 全映射到任务组 |
| Correctness | Pass | 决策 1-9 与原型拍板一致；4.4 回填依赖已归档 rep-temp-content-v3 契约（字段已入库） |
| Coherence | Pass | delta（web-us-station 8 Requirement）↔ 任务组一一对应；任务 4.4 引用已同步回填语义 |

**Overall**: Pass（2026-12-04 接手会话补审）

## Review Gates

- **Mandatory review points**: ①1.2 动登记页前，字节相等快照测试必须已存在且绿（改造前后同快照）②4.4 回填只消费 rep-temp-content-v3 已归档契约（`/internal/rep-temps/{id}/content` 的 finding/impression 字段），不得重定义形状 ③6.1 全量 `pnpm test`+`pnpm build` 在真后端 E2E 前完成。
- **Blocking categories**: 登记面视觉/DOM 变化（字节保真破约）；绕过锁视口断言；发明端点/绕过 api spec 类型；跨域写码。

## Escalation Rules

- **When to rewind to proposing**: new scope appears; key design assumption wrong; interfaces change materially
- **When NOT to continue**: contract intent lock no longer matches proposal scope
