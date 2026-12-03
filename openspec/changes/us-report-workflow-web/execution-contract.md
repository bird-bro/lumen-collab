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
- **In scope**:

- **Out of scope**:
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
- **Technical constraints**:
<!-- REVIEWED: fill from proposal Constraints -->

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
29:- [ ] 4.4 红：模板树 + 套用 confirm 重建节区（值清空、下次自动保存持久化）→ 绿
33:- [ ] 5.1 红：图标列弹层（历史/同名列表 + 红点角标 + 整行勾选 + 对比（n）联动）→ 绿
34:- [ ] 5.2 红：对比抽屉（勾选报告并排只读渲染）→ 绿
35:- [ ] 5.3 红：动作条矩阵（退出最左独立组/危急值 tile 亮红切换/打印 COMPLETED 门控/完成报告提交即签回队列）→ 绿
36:- [ ] 5.4 操作记录弹层（时间线，内容可插回为后续 polish——占位渲染）
40:- [ ] 6.1 `pnpm test` 全绿 + `pnpm build` 过；与 registration/worklist 镜像 diff（rides the LIVE idiom）
41:- [ ] 6.2 `openspec validate us-report-workflow-web` PASS；verify.md（L1 构建 / L2 spec 对齐 / L3 测试）

## Test Obligations

<!-- REVIEWED: identify behaviors requiring failing-test-first from scenarios above -->
- **Behaviors requiring failing-test-first**: 
- **Required edge cases**: 
- **Regression-sensitive areas**: 

## Execution Mode

- **Mode**: `Inline` | `Batch Inline` | `SDD`
- **Selection rationale**: <!-- REVIEWED: choose based on task count and complexity -->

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
