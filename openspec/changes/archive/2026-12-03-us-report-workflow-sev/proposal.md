# Proposal: us-report-workflow-sev

## Why

US 工作站止步于登记/工作台/改单（us-station spec 现有 Requirement 全部止于登记面）——检查之后的报告环节没有任何后端能力：报告实例、抢占锁、采图临时池、贴图排版、跨单历史均不存在，web 诊断页（原型 `docs/prototypes/us-diagnosis-workbench.html` v2）无真后端可依。模板侧（rep-template 已归档）只定义了 content 骨架，实例侧的填写/校验/签发是它兑现价值的最后一环。内核 exam-workflow-kernel 的 booking→registration→exam→report 四段中 report 尚为空白。

## What Changes

- 新增内核报告域 `lumen-core/org.birdbro.lumen.core.report`（entity/mapper/service，无 controller）：报告实例、抢占锁、状态流转、测值校验、贴图排版、采图临时池、跨单历史——放射/内镜工作站后续复用。
- 新增 `lumen-us` HTTP 面（`/api/v1/us/reports/**`、`/api/v1/us/captures/**`）：进页抢占锁、5s 草稿自动保存、提交即签（US 一级，COMPLETED=签发）、放弃回待诊断、贴图/取消贴图/拖拽重排（numberNo 批量回写）、临时池上传/删除、历史检查/同名检查跨单读取。
- 状态机承接内核 token：进报告页 REGISTERED/IN_EXAM → IN_DIAGNOSIS（记检查开始）；提交 → COMPLETED（签发=登录人+时刻）；放弃 → 解锁回待诊断。词表 1032 已归档（us-report-status-dict），本提案只做 token 流转。
- 报告体 content jsonb v1：`{version:1, sections:[{name, measures:[{code,label,unit,normal,value}]}], findingsText, impression}`——新增**所见级自由文本字段 findingsText**（三大段裁决：描述统一写所见，逐节文字输入撤场）；服务端按模板 measures[].normal（v2 tagged union）做超范围校验，回 over-range 标记（不拦截提交）。
- 模板汇聚：报告页模板树/套用经 Feign 读取 lumen-system 检查设置域（rep-template 已归档的 content 模型），套用 = 按模板 content 重建节区（覆盖前确认由前端负责）。
- 采图临时池（EIS order_file 等价物）：浮窗抓帧/上传先落池（免锁旁路），报告页勾选转正式贴图；贴图表带 numberNo 驱动打印版式（打印机制另立提案，本提案不建打印接口）。
- 表入 lumen-us schema + Flyway 台账（报告域类在 lumen-core jar，表随 hosting service）。
- 范围外：打印（版式/机制/预览——打印单独提案）、视频收藏（v2）、审核链（US 一级维持，将来配审核级=1032 加行）、叫号联动（内核叫号域立项时接）。

## Capabilities

### New Capabilities

- `exam-report`：内核报告域——报告实例生命周期（抢占锁/草稿/提交即签/放弃）、测值 normal 校验、贴图排版（numberNo）、采图临时池、跨单历史读取、模板汇聚、perms 种子。落 `specs/exam-report/spec.md`。

### Modified Capabilities

- 无。us-station 既有 Requirement 不动（登记面/工作台/词表均已归档）；本提案全部新增面进 `exam-report`。

## Impact

- 影响 spec：`exam-report`（新建）。
- 影响代码：`lumen-core`（新增 report 域包）、`lumen-us`（controller/service 胶水 + Feign client + Flyway 迁移）、`lumen-system` 零改动（只被读）。
- 数据：lumen-us schema 新增 报告实例表 / 报告贴图表 / 采图临时池表（Flyway V-next，确定性种子 id 沿用 dict-lookup-by-id 惯例）。
- 依赖前置：rep-template（已归档）、us-report-status-dict（已归档）、us-station（已归档）——全部就绪，无阻塞。
- 上游协作：`us-report-workflow-web` 对真后端开发，本 change verify PASS 后启动（coordination doc `us-report-workflow.md`）。
