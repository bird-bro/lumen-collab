# 工作交接：内镜工作站（lumen-endo）立项

> 交接日期：2026-12-24。本文写给后续接手的对话会话：读完本文 + 自动加载的记忆索引即可继续，无需考古历史对话。
> 执行顺序：先处理"三、待用户确认"，再按"四、下一步"推进。

## 一、背景与目标

- 目标：内镜工作站立项（后端模块 `lumen-endo`，路由 `/endoscopy`），参照 EIS 内镜工作站，但**设计必须与本项目超声工作站统一**（用户核心要求：本项目对 EIS 做了大量设计更新，EIS 只取业务内容，交互/架构一律对齐 lumen 超声）。
- 参照物：EIS 内镜只在本地版（`lumen-reference/code/eis-web/eis-web/src/views/endoscope/` + `eis_scv-single-hospital` 的 `module/ot/`）；云端版没有内镜工作站。
- 立项流程走项目既定工作流（openspec 协调文档 + 分栈提案，brainstorm 已在本会话完成）。

## 二、已定裁决（全部为用户拍板，勿重议）

| # | 事项 | 裁决 |
|:--|:--|:--|
| 1 | 审核链 | 首期一级（提交即签发，同超声）；两级审核后置为独立一步（1033 的 待初审/待终审/审核中/已审核/已拒绝 五态届时启用，放射可复用） |
| 2 | 首期特有内容 | 部位示意图+病灶标签、病理/感染信息段（含独立回填入口）、镜号。喝药呼叫随叫号队列立项（lumen 尚无叫号队列）；麻醉评估/肠道准备/知情同意不进首期 |
| 3 | 前端统一做法 | 把超声三大页面（登记台/工作列表/报告工作台）抽成按模态参数化的共享工作站组件，内镜页面只传配置；分页抽取，与超声在途变更排队 |
| 4 | 后端复用方式 | 共用的登记、报告逻辑**下沉到内核 `lumen-core`**（一份实现，打包进各科室独立部署物），不复制。分步：登记域先下沉，报告域等超声在途变更归档后再下沉；报告表名去 `us` 前缀改中性名 |
| 5 | 登记页 | 与超声同一共享组件换配置（模态 ENDO、权限 `endo:order:*`、路由 `/endoscopy/registration`）；内镜**无登记扩展表**；EIS 的登记三页折成一页；本机条码打印不搬；补录首期不做（待最终确认） |
| 6 | 隔离原则 | 科室级单点隔离是硬约束：独立进程/schema/部署物；三个共享面（system/patient 公共读、共享 PG、nginx）各配护栏；前端发布门禁=双科室测试全绿；分阶段发布。详见记忆 `department-isolation-principle` |
| 7 | 词表与措辞 | 1033 一级链：待诊断/诊断中/已审核/已打印/已取消；签发态沿用"已审核"标签；报告体标题"内镜所见 / 内镜诊断"（EIS 内镜报告措辞） |
| 8 | 推进顺序 | A 共享基础（登记域下沉+登记台/工作列表抽取）→ B 内镜登记台与工作列表 → C 内镜报告工作台（报告域下沉+报告工作台抽取）→ D 内镜特有内容 → 之后（两级审核、叫号队列+喝药、麻醉等）。D 的设置侧配置可与 B/C 并行 |

## 三、待用户确认（阻塞项，从这里开始）

1. **原型视觉确认**：`docs/prototypes/endo-report-workbench.html`（静态演示，浏览器直接打开）。重点三项：部位示意图交互（底图按部位配置、贴图时选标签、点位编号与贴图编号一致）、病理回填语义（独立入口、写操作记录、不退回重签）、词表措辞。
2. **登记页处理**：同组件换配置 + 补录首期不做，是否同意（见上表 #5）。
3. **分支方式**：`dev-endo` 分支已创建（指向提交 484d4f0），检出仍在 `dev-US` 未切换（并行会话共用工作区，切换会影响其他会话的提交落点）。三选一：现在切 / 先留 dev-US / 给 dev-endo 单开 worktree。

## 四、下一步（确认后的执行顺序）

1. 写协调文档 `openspec/coordination/endo-workstation.md`：裁决表（上表 8 条）+ 变更登记表 + **"隔离与发布"固定章节**（独立部署承诺、三个共享面护栏、前端门禁、分阶段发布顺序）。
2. 阶段 A 提案（两案）：
   - `workstation-station-kernel-sev`：lumen-us 的登记域（RegistrationOrderService、SlotConfig、StationRoom、adapter、poller 及 DTO）下沉到 lumen-core（包 `org.birdbro.lumen.core.*`），由科室提供模态/前缀描述符；lumen-us 行为不变，现有测试全绿为验收。
   - `workstation-shell-shared-web`：pages/us 的 registration + worklist 抽共享组件（字节保真重构，US 测试搬迁随组件）。
3. 阶段 B 提案：`endo-station-sev`（lumen-endo 模块落地：pom/聚合器声明、端口顺延、endo schema + Flyway 台账 vendoring 内核 DDL、登记接口层、`endo:order:*` 权限、菜单种子）+ `endo-station-web`（/endoscopy/registration、/endoscopy/worklist 挂共享组件）。
4. 并行可做：设置侧"部位底图与标签点位"配置页原型（控制台形态，参考 exam-setting 原型）。
5. 阶段 C/D 提案（C 须等超声在途变更归档；报告表改名迁移随 C1）。
6. 提案用 `/opsx:propose`；后端 TDD、后端先行、前端对真后端；verify 全 PASS 后批量归档。

## 五、EIS 内镜考古关键结论（浓缩，完整报告在历史会话）

**反面教材（设计要避开）**：内镜在 EIS 是放射模块的整份拷贝（`ot_*` 8 张表、ot_order_info 78 字段零专科化）；病理结果无回填接口，只能退回报告补录。

**特有面与实现机制**：

| 特有面 | EIS 实现 |
|:--|:--|
| 部位示意图 | 底图按**检查部位**配置（`dict_bodypart.file_url`，非按检查类型）+ 配置表 `ot_tag_image`（部位/标签名/颜色/坐标）+ 报告贴图选标签（贴图带 tag 五字段）；报告页 canvas 只读合成，提交时拍平 base64 上传存 `showPictureUrl`；打印 ES-{N}.pdf 当普通图 |
| 贴图病灶标签 | tagCode/tagName/tagColor/tagCoordX/Y/tagId；带色时服务端另合成水印图 |
| 病理/感染 | OtReport 24 个专属字段（病理号/活检部位/病理所见与意见/HP/感染四项/置入术等）；需新增独立回填入口 |
| 镜号 | mirrorNo 字段 + 独立字典（lumen 改为取设备字典的内镜设备） |
| 两级审核 | 复用放射状态链（lumen 用 1033，一级先行已裁决） |
| 喝药呼叫 | ot_order_queue.callDrinkStatus（lumen 无叫号队列，随队列立项） |
| 检查类型 | 无独立模型，就是检查项目字典按模态 ES 过滤（lumen 同理用 ENDO） |
| EIS 没有 | 麻醉评估、肠道准备、知情同意（净新增，不进首期） |

**可直接复用超声的**：报告工作台骨架、报告锁、模板、采集影像、打印机制、患者/登记/叫号内核。

## 六、项目现状速查（已核实）

- **已预留、无需重做**：菜单 W 节点"内镜工作站"（V22，icon endo）；路由 `/endoscopy` → `pages/endoscopy/index.tsx`（20 行占位）；`endo` schema 与设备类型 6 ENDO、房间分类 7 内镜室；字典 `1033 内镜报告状态` 八态（5 态休眠）。
- **需新增**：`exam_body` 加底图字段（现无，`org.birdbro.lumen.system.setting.entity.ExamBody`）+ 标签点位配置表；`lumen-endo` 模块；前端内镜页面。
- **代码规模**：lumen-us main 77 文件（station 3287 行 / report 5780 行）；lumen-core main 67 文件 3793 行。报告域实体已在 lumen-core（`core/report/entity`）但 `@TableName` 带 `us_` 前缀（`us_report`、`us_report_image`、`us_capture_file` 等）——下沉时改中性名，超声侧一条迁移改名。
- **内核 DDL vendoring 先例**：内核源 `lumen-core/src/main/resources/db/kernel/V1..V5`，us 台账 V1 原样复制；endo 台账照做。内核预登记按模态容量校验，ENDO 需在设置里配槽容量（opt-in）。
- **超声登记页现状**（pages/us/registration/index.tsx 4560 行）：解析/建档/预约/预登记/取消/修改登记；**无补录、无条码、无叫号**。
- **原型**：`endo-report-workbench.html` 是 `us-diagnosis-workbench.html` 的编辑副本（改动点见文件头注释）；内镜登记台/工作列表**不单独出原型**（与超声同构）。

## 七、注意事项

- 并行会话共写工作区：dev-US 上有超声在途工作，不动它们的文件；提交一律路径隔离；分支切换影响其他会话，见"三、3"。
- 对话用中文；代码/文档/commit 英文（本文档是给人看的工作交接，中文）。
- 原型不自动截图，靠用户浏览器自看；新页面 UI 原型先行、用户确认后再进实施。
- 相关记忆：`endo-workstation-rulings`（裁决全文）、`department-isolation-principle`（隔离原则）、`eis-endo-sketchmap-pattern`（示意图机制）、`us-worklist-ui-rulings` / `us-report-workbench-rulings`（超声 UI 裁决，内镜对齐的基准）、`reference-systems-map`（参照系）。
