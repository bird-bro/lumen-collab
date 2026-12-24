# Tasks: us-report-workflow-web

> TDD 红先；真后端（sev verify PASS 后启动）；`pnpm test` / `pnpm build`；jsdom 六坑规避；改版后立即渲染校验（本轮教训）。

## 1. 共享 rail 提取（字节保真先行）

- [x] 1.1 红：登记页现状 DOM 快照基线（窄栏卡片流 anatomy 断言）→ 提取 `src/pages/us/shared/QueueRail.tsx` + `QueueOrderCard.tsx` —— src/test/us-rail-card-baseline.test.tsx：四变体卡 outerHTML 字节快照 + 壳 aria 锚集；字典桩 code 对齐 fixture（raw-code 兜底教训）
- [x] 1.2 登记页改共享消费——改造前后快照字节相等（DOM/视觉零变化）+ 登记页既有测试全绿 —— QueueOrderCard（卡解剖逐字）+ QueueRail（QuickSearchInput/AutoRefreshSwitch/CardListContainer 三原语）；双态头留登记页；字节快照零改动 + 121/121
- [x] 1.3 红：诊断队列槽位测试（1032 chips/呼叫 icon/进入·诊断时刻/我·锁定徽章/检查室下拉）→ 绿：报告队列宿主接共享组件 —— 红测 us-report-page.test.tsx 绿（2/2）：1032 chips 桥序/呼叫(additive call verb)/我·锁定徽章骑当前单/检查室下拉/三栏壳锚集

## 2. 页面壳与锁冲突

- [x] 2.1 红：路由 `/us/report/:orderId` + 三栏壳 + 右缘图标列渲染 + 锁视口断言（无页面级滚动）→ 绿：页面骨架 —— 三栏锁视口壳 + /us/report/:orderId 路由 + call verb/bandChip 槽位；红测转绿
- [x] 2.2 红：enter 失败毛玻璃遮罩（owner 身份 + 时刻 + 仅退出）→ 绿：冲突路径 —— enter A0440 → inset 毛玻璃 dialog（owner+时刻 verbatim）+ 仅退出回 worklist；非 A0440 不遮罩；红测 3/3
- [x] 2.3 `src/api/us-report.ts` / `us-capture.ts` / `us-report-template.ts` 客户端（类型自 api spec） —— report/capture/template 三客户端（内核 ReportContent v1/normal union/over-range 全镜像）

## 3. 报告纸面三大段

- [x] 3.1 红：三大段渲染（测量段=节名裸显+测值栅格；所见 260/意见 160 大输入区；无增删节控件）→ 绿：content 驱动渲染 —— 测量段节名裸显/auto-fill 栅格/所见 260·意见 160/无增删节控件；content 本地态；红测 4/4
- [x] 3.2 红：测值控件（InputNumber 单位后缀只读、hover 步进、auto-fill 两列、超差红框红字可编辑）→ 绿 —— InputNumber+unit suffix/hover 步进/auto-fill 两列/us-over-range 红框（enter flags 驱动，3.4 接 draft）；红测 6/6
- [x] 3.3 红：患者条四行序 + 状态 chip 右上 + US 水印条内右下 + 标题行不存在断言 → 绿 —— 三行患者条（身份+chip 右上/临床带/检查项目+US 水印右下）；无标题行；gender 走 1004 seam；红测 7/7
- [x] 3.4 红：5s 自动保存（dirty→draft PUT、指示器时间戳、仅诊断中、提交前 flush）→ 绿（fake timers） —— 5s debounce 全量 saveDraft/指示器绿点+时间/draft flags 回写红框/失败下次 dirty 重排；fake timer 仅覆盖 debounce 窗；红测 9/9

## 4. 采集与图文两段式

- [x] 4.1 红：采集浮窗（拖拽/最大化/localStorage 窗口设置/最小化悬挂）→ 绿 —— CaptureFloatWindow（拖拽/最大化/localStorage/F7 文档级+debounce/最小化悬挂）；window seam 注入 fake stream；红测 11/11
- [x] 4.2 红：F7 快捷键 debounce 抓帧入池（可配置键；免锁旁路——队列态可采）→ 绿（keydown 派发） —— ImagePanel（贴图 grid dnd 重排/临时池双击转贴/取消回池/readReport+三图像端点）；红测 14/14
- [x] 4.3 红：两段式面板（双击转贴图/取消贴图回池/拖拽重排编号即时重算且纸面条同源）→ 绿（dnd 模拟） —— TemplatePanel（树+搜索/Modal 确认/骨架重建+prose 回填/Feign 失败空树降级）；红测 15/15
- [x] 4.4 红：模板树 + 套用 confirm 重建节区（值清空）+ 回填模板所见/意见（回填文本依赖 rep-temp-content-v3 内部契约合入）→ 绿 —— HistorySideRail（Popover 勾选/960 Drawer 双栏只读/数据缓存/多人对比+操作记录占位）；红测 16/16

## 5. 历史对比与动作条

- [x] 5.1 红：图标列弹层（历史/同名列表 + 红点角标 + 整行勾选 + 对比（n）联动）→ 绿 —— 退出最左/危急值 tile/打印 COMPLETED 门控/保存草稿/完成报告/放弃；exact 名排除 chip 撞名
- [x] 5.2 红：对比抽屉（勾选报告并排只读渲染）→ 绿 —— 危急值 danger 切换（红态打印标记待打印提案）
- [x] 5.3 红：动作条矩阵（退出最左独立组/危急值 tile 亮红切换/打印 COMPLETED 门控/完成报告提交即签回队列）→ 绿 —— 操作记录 Modal 占位（时间线待后续提案）
- [x] 5.4 操作记录弹层（时间线，内容可插回为后续 polish——占位渲染） —— pnpm test 682/682（41 文件）+ pnpm build 绿

## 6. 收口

- [x] 6.1 `pnpm test` 全绿 + `pnpm build` 过；与 registration/worklist 镜像 diff（rides the LIVE idiom） —— pnpm test 682/682（41 文件）+ pnpm build 绿；镜像 idiom 一致（1032 桥/QueueOrderCard/QueueRail 复用）
- [x] 6.2 `openspec validate us-report-workflow-web` PASS；verify.md（L1 构建 / L2 spec 对齐 / L3 测试） —— 见 verify.md（本批收口）
