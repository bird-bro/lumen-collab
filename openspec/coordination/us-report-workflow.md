# us-report-workflow — US 报告工作流（诊断页 + 报告域）

> US 工作站最后一环：登记→检查→**报告**。书写工作台（诊断页）+ lumen-core 报告域。
> 原型权威：`docs/prototypes/us-diagnosis-workbench.html` v2（2026-12-02 二十余轮评审定稿）。
> 参照系：EIS 超声报告页骨架（lumen-reference/NOTES-us-workstation.md §2）+ rep-template 已归档模板侧。

## Rulings Ledger（2026-12-02 全收口，proposal 阶段勿重议）

| # | 事项 | 裁决 |
|:--|:--|:--|
| 1 | 审核链 | US 一级维持：提交=已诊断=签发（1032 词表裁决顺延）；签名区无审核医师 |
| 2 | 状态机 | 进报告页即锁：REGISTERED/IN_EXAM → IN_DIAGNOSIS；提交 → COMPLETED；打印 → PRINTED（打印动作不在本提案） |
| 3 | 采集端 | web 摄像头（getUserMedia）悬浮浮窗：可拖拽避让、最大化 600×480、窗口设置 localStorage、最小化悬挂承接预采（免锁旁路）；采集动作 = 「采集影像」按钮 + 可配置快捷键（EIS YmCamera：shortcutKey 默认 F7、document.onkeydown、debounce canvas 抓帧）；三轮定位史：浮窗→固定取景区→浮窗回归（固定被否：画面小且挤压缩略图） |
| 4 | 图文链 | 临时池+贴图两段式；视频收藏 v2 后置（webm 录像不进 v1） |
| 5 | 贴图排版 | 拖拽重排编号（numberNo），打印按最终编号注入版式；纸面贴图条与面板同一数据源 |
| 6 | 记录医生 | 保留：必填下拉默认登录医生、记住上次 |
| 7 | 历史对比 | v1 就要：历史检查/同名检查 + 勾选对比抽屉——报告域补跨单读取接口（按患者拉历史已诊断报告） |
| 8 | 打印 | 机制剥离归打印单独提案；本提案打印 tile 只保留入口（COMPLETED 后可用），不建打印接口、无打印预览 |
| 9 | 报告体三大段 | 节 / 影像学所见 / 影像学意见。节=测量节段落（节名裸显 lead、无「节 N」序号、无卡片 chrome），**书写面不增删节**（模板编辑器专属）；逐节文字输入撤场——描述统一写所见；模型侧需所见级文本字段 |
| 10 | 测值输入 | InputNumber 式控件、单位=只读后缀内嵌（模板 measures[].unit）；一行多项 auto-fill 栅格 ≥300px；超差红框标红（normal v2 只作校验不上屏，参考范围列保留在打印纸面） |
| 11 | 所见/意见输入区 | 大输入区且所见 > 意见（260px / 160px） |
| 12 | 患者条行序 | 身份行（姓名/性别·年龄/影像号/检查号）→ 检查室·设备 + 申请医生（科室 · 医生）+ 临床诊断（HIS 带出）同行 → 检查项目独占末行；纸面标题行删除省高度，状态 chip 融入患者条右上（贴 ✎ 左侧），US 水印融入患者条右下（right 10/bottom 4） |
| 13 | 卡片共用 | 诊断队列卡与登记页窄栏卡片流（us-ocard）同源共用组件：提取共享 rail 组件家族，登记页字节保真重构消费，诊断页换槽位（1032 chips/呼叫动作/进入·诊断时刻/我·锁定徽章）；宽度定标 400/480/780 同源 |
| 14 | 右缘图标列 | RCP 报告页 side-list 同构，页面最右定位：历史检查/同名检查（红点角标）/多人对比（范围随提案定，面板占位）/操作记录；点开向左弹出面板；操作记录移出动作条 tile |
| 15 | 动作条 | 退出 tile 最左（导航类动作独立成组）；危急值=顶部 tile 开关（默认中性、上报态亮红）；保存草稿/完成报告/放弃=诊断中可用；打印=已诊断可用 |
| 16 | 左栏过滤 | 快搜行 = OR 快搜框（姓名/检查号/影像号）+ 检查室下拉（Station Room Directory） |
| 17 | 4px 节奏 | workbench 列 gap / bench-top padding / bench-body padding / paper padding 统一 4px；paper 满宽（max-width 撤，与 bench-top 对齐）；纸面锁视口（2026-11-25 ruling） |

## Stack Split / Sequencing

- **sev 先行**（契约 + 报告域落地）；web 对真后端开发（无 mock 层，2026-11-05 裁决），在 sev verify PASS 后实施。
- 后端落位：报告域类在 `lumen-core`（`org.birdbro.lumen.core.report`，无 controller）；HTTP 面在 `lumen-us`（`/api/v1/us/**`）；表入 lumen-us schema + Flyway 台账；模板内容读取走对 lumen-system 的 Feign（检查设置域）。
- Capability 落点：新能力 **`exam-report`**（内核报告域，放射/内镜后续复用）；web 侧 delta 落 `web-us-station`。
- 提交即签的签名链：报告医师=登录人（COMPLETED 写入）；诊断时间=提交时刻。

## Shared API Contract（web 依赖面，细节以 sev spec 为准）

| 端点 | 形态 |
|:--|:--|
| `POST /api/v1/us/reports/{orderId}/enter` | 进页抢占锁，置 IN_DIAGNOSIS；返回报告实例（不存在则以空 content `{version:1, sections:[]}` 初始化——节区仅经客户端套用重建） |
| `GET /api/v1/us/reports/{orderId}` | 读实例（含贴图列表 numberNo 升序、临时池列表） |
| `PUT /api/v1/us/reports/{orderId}/draft` | 5s 自动保存（content jsonb 全量提交，服务端 normal v2 校验回 over-range 标记） |
| `POST /api/v1/us/reports/{orderId}/submit` | 提交即签：校验锁归属 → COMPLETED + 签发字段 |
| `POST /api/v1/us/reports/{orderId}/abandon` | 放弃：清锁回待诊断 |
| `POST /api/v1/us/captures` / `GET …?orderId=` / `DELETE /{id}` | 采图临时池（PNG/JPG 上传；浮窗抓帧与上传同源） |
| `POST /api/v1/us/reports/{orderId}/images` / `DELETE /{imageId}` / `PUT …/images/order` | 贴图 / 取消贴图 / 拖拽重排（numberNo 批量回写） |
| `GET /api/v1/us/reports/history?patUid=&name=` | 历史检查（该患者已诊断报告）+ 同名检查（同名他人） |
| `GET /api/v1/us/report-templates?modality=US` | 模板列表（Feign 汇聚 lumen-system 检查设置域；套用=按 content 重建节区） |

content jsonb v1：`{version:1, sections:[{name, measures:[{code,label,unit,normal,value}]}], findingsText, impression}`——`findingsText` = 所见级自由文本（新增字段，承接「其他所见」裁决）。

## Change Registry

| Change | Stack | Scope | Status |
|:--|:--|:--|:--|
| `us-report-workflow-sev` | lumen-sev（lumen-core 报告域 + lumen-us HTTP） | 报告域模型/状态机/锁/临时池/贴图/跨单历史/模板汇聚 | planned |
| `us-report-workflow-web` | lumen-web | 诊断页工作台（三栏+图标列+浮窗+三大段书写） | planned |

## Decisions Log

- 2026-12-10：bench-top tile 悬停提示（`title`）全部移除（用户裁决，仅留 `aria-label`），其承载的产品语义落此账本：**修改**=撤签重开，报告回诊断中可修改，REOPEN 留痕；**完成**=提交即已诊断并签发（US 一级）；**打印**=诊断中一键「签发+打印+归档」终态已打印，已签发=预览弹框+调起打印（记打印日志，首打印已诊断转已打印）；**危急值**=上报态亮红，红只给临床警示；**放弃**=解锁回待诊断；存模板=当前节区存为个人模板。
- 2026-12-03：个人模板在书写面结构性不可达（us-report-workflow-sev batch-4 review Minor#4 记录）：报告书写面的模板汇聚只服务公共模板——lumen-system 内部读（X-Internal-Key 机器读）无会话身份，个人域 owner-bound 结构性不可达；书写面无个人模板入口为 v1 终态，产品级后续（若要个人模板上书写面，需内部读携带用户上下文或走用户代理读）。
- 2026-12-02：原型 v2 二十余轮评审拍板全收口（上表 17 条；改判史详见条目内注记）。
- 2026-12-02：打印机制剥离（用户裁决）——打印 tile 入口保留，版式/机制/预览归打印单独提案。
- 2026-12-02：报告体三轮收敛——「分节所见平铺」→「所见含分节+其他所见」→「三大段：节/影像学所见/影像学意见」终态。
