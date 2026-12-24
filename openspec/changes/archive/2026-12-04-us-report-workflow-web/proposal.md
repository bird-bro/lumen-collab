# Proposal: us-report-workflow-web

## Why

报告域后端（`us-report-workflow-sev`，verify PASS 后启动本 change）提供了报告实例/锁/临时池/贴图/历史的真后端，web 侧还没有任何诊断面——US 工作站的收尾环节（登记→检查→**报告**）缺书写工作台。原型权威 `docs/prototypes/us-diagnosis-workbench.html` v2 已经 2026-12-02 二十余轮评审拍板收口，本 change 把它对真后端落地。

## What Changes

- 新增 **诊断页**（`/us/report/:orderId`，从诊断队列卡点入）：整页锁视口三栏工作台——左 完整检查队列卡片区（+检查室下拉）、中 报告纸面（三大段书写）、右 模板库+影像，页面最右 RCP side-list 同构图标列。
- **共享 rail 组件提取**：诊断队列卡与登记页窄栏卡片流（us-ocard）同源共用——提取 rail 组件家族到 `src/pages/us/shared/`，登记页**字节保真**重构消费（既有纪律），诊断页换槽位（1032 chips / 呼叫动作 / 进入·诊断时刻 / 我·锁定徽章）。
- **报告纸面三大段**：节（测量节段落，节名裸显、测值行 auto-fill ≥300px 两列、超差红框、单位=只读后缀 InputNumber 控件）/ 影像学所见（260px 大输入区）/ 影像学意见（160px）——书写面不增删节（模板编辑器专属）；患者条四行序 + 状态 chip 融入右上 + US 水印条内右下；纸面标题行删除省高度。
- **采集浮窗**：getUserMedia 摄像头（可拖拽避让、最大化 600×480、窗口设置 localStorage、最小化悬挂承接预采免锁旁路）；采集动作 = 「采集影像」按钮 + 可配置快捷键（默认 F7，document.onkeydown + debounce）。
- **图文两段式**：临时池 ↔ 报告贴图；双击/＋转贴图、取消贴图、拖拽重排编号（与纸面贴图条同一数据源）；删除级联提示。
- **模板树套用**（右栏）：套用 = 按模板 content 重建节区 + 回填模板所见/意见（覆盖前确认弹层；回填文本来自 rep-temp-content-v3 内部契约，任务 4.4 排在其合入后）；5s 自动保存（节区/所见/意见变更落草稿，仅诊断中生效，动作条右端指示）。
- **历史对比**：右缘图标列（历史检查/同名检查带角标/多人对比占位/操作记录）→ 点开左弹面板勾选 → 对比抽屉（跨报告回看）。
- **动作条**：退出最左；保存草稿/完成报告/放弃=诊断中可用；危急值 tile 开关（上报态亮红）；打印 tile=已诊断可用（入口保留，版式/机制归打印提案）；完成报告=提交即签（US 一级）。
- **锁冲突毛玻璃遮罩**：他人持锁整页毛玻璃 + owner 身份 + 退出。
- 范围外：打印预览（打印提案）、视频收藏（v2）、审核面（一级维持）、叫号（内核叫号域）。

## Capabilities

### New Capabilities

- 无。

### Modified Capabilities

- `web-us-station`：新增诊断页 Requirement 群（页面壳/队列 rail/三大段书写/测值控件/患者条/采集浮窗/两段式贴图/模板套用/历史对比/动作条/锁遮罩）——落 `specs/web-us-station/spec.md` delta；登记面既有 Requirement 不动（共享组件提取走字节保真，不改登记面外部行为）。

## Impact

- 影响 spec：`web-us-station`（MODIFIED：ADDED 诊断页 Requirement 群）。
- 影响代码：`src/pages/us/report/`（新页面）、`src/pages/us/shared/`（共享 rail 家族提取）、`src/pages/us/registration/index.tsx`（字节保真重构为共享组件消费）、`src/api/`（按 api spec 新增 report/capture/history client）。
- 依赖：`us-report-workflow-sev` verify PASS（真后端开发，无 mock 层——2026-11-05 裁决）。
- 测试：Vitest（jsdom 六坑规避——picker Enter 提交/overlay 断行为/Select textContent 子串等）。
