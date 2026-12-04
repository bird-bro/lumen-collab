# Design: us-report-workflow-web

## Context

React 18 + TS + Vite + AntD 5（pnpm 单 SPA，科室懒加载路由）；诊断队列/登记页现状在 `src/pages/us/registration|worklist|report`；真后端经 vite 代理（`VITE_API_ENTRY_URL`），无 mock 层。原型权威 `docs/prototypes/us-diagnosis-workbench.html` v2；coordination doc `us-report-workflow.md` 持 17 条裁决与共享 API 契约。

## Layout / Modules

- `src/pages/us/report/`（新）：`index.tsx`（页面壳 + 锁视口三栏）、`queue/`（诊断队列 rail 宿主）、`paper/`（患者条 + 三大段书写）、`capture/`（浮窗 + 悬挂 chip）、`history/`（图标列弹层 + 对比抽屉）。
- `src/pages/us/shared/`（提取）：`QueueRail.tsx`（壳：datenav+chips+快搜行+卡片流+分页脚）+ `QueueOrderCard.tsx`（卡框：首行/发丝线/项目行/号码行/底行时间带/色条）——登记页窄栏改为此消费（**字节保真对照**：DOM/视觉零变化验收，console-table scrollX 共享层先例）；诊断页换槽位。
- `src/api/`：`us-report.ts`（enter/draft/submit/abandon/history）、`us-capture.ts`（staging）、`us-report-template.ts`（树/套用）——类型从 api spec 出，不发明端点。
- 状态：页面局部 state + 少量 context（锁/报告实例）；不引全局 store。

## Decisions

1. **锁冲突优先**：enter 失败即渲染毛玻璃遮罩（只留退出）——先做冲突路径再写书写路径（TDD 顺序）。
2. **自动保存** = 5s debounce（节区/测值/所见/意见任何变更置 dirty）；`PUT draft` 全量 content；仅诊断中生效；动作条右端绿点+时间指示。提交前 flush。
3. **测值控件** = 受控 InputNumber（AntD `InputNumber` + `suffix` slot（addon 后缀形态），单位只读；hover 出步进钮=AntD 默认）；栅格 = CSS `repeat(auto-fill, minmax(300px,1fr))`；超差态由 draft 响应 envelope 驱动红框红字。
4. **拖拽** = HTML5 dnd（原型同款逻辑：insertBefore + 编号即时重算），落 `PUT images/order` 批量回写；纸面条与面板同一列表 state。
5. **浮窗** = 固定定位 div（非 AntD Modal）：拖拽（pointer events）、最大化 600×480（localStorage 键 `us-capture.window`）、最小化悬挂 chip；getUserMedia 流生命周期挂窗口开关；F7 = `document.onkeydown` + debounce(300ms) + canvas 抓帧（EIS YmCamera 同构）；快捷键可配置（localStorage `us-capture.shortcutKey` 默认 F7）。
6. **图标列** = 44px 竖列（页面最右 flex item）；弹层 absolute 向左（298px 宽）；勾选态驱动 对比（n）；对比抽屉 = AntD Drawer 960px 双栏报告 mini 纸面（只读 content 渲染 + 贴图）。
7. **三大段渲染** = content 驱动纯函数：sections → 测量段（节名 lead + m-grid），findingsText/impression → 两个大 textarea；套用模板 = confirm 后重建 sections 骨架（值清空）+ 回填模板所见/意见（rep-temp-content-v3 2026-12-03：模板 finding/impression 两列固定文本随套用写入 findingsText/impression；回填字段来自该变更的内部契约 `/internal/rep-temps/{id}/content`，任务 4.4 实现排在其合入之后）。
8. **4px 节奏 + 锁视口** = 页面级 CSS 变量（`--wb-gap: 4px`）；workbench 高度 `calc(100vh - shell)`，滚动吞进卡内（worklist 同款断言：`[aria-label]` closest 圈控件）。
9. **测试缝**：api 模块 `vi.mock('@/api/us-report')`（runtime 真后端不受影响）；拖拽用 dnd 事件模拟；F7 用 keydown 派发；autosave 用 fake timers；验证 vitest-jsdom 六坑（picker Enter 提交/overlay 断行为/Select textContent 子串/带载抖动按静机全量重跑）。

## Test Strategy (TDD)

- 红先：每 Requirement 至少一 WHEN/THEN 组件测试；共享 rail 提取先做登记页**字节保真对照**（改造前后 DOM 快照相等）再接诊断页槽位测试。
- 锁遮罩/提交即签/自动保存/拖拽重排/浮窗 F7 为五个核心红测；历史勾选→对比（n）联动一测。
- `pnpm test` 绿 + `pnpm build` 过（类型严格）。
