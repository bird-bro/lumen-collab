# 报告页按钮全状态矩阵（US 工作站基准实现）

> 2026-12-08 用户裁决定稿。放射/内镜工作站做按钮面时照此模式复用（状态集合按科室
> 报告流调整——放射有双签，内镜待定）；本文以超声单签流为基准。

## 一、状态机（六态 + 签后召回边）

```
REGISTERED(待诊断) → IN_EXAM(检查中) → IN_DIAGNOSIS(诊断中) → COMPLETED(已诊断) → PRINTED(已打印)
任意存活态 → CANCELLED(已取消, 终态)
签后召回边: COMPLETED → IN_DIAGNOSIS、PRINTED → IN_DIAGNOSIS   ← 已诊断/已打印可重开修改
```

- 六态机是状态列的唯一写者（内核 `ExamOrderStateMachineService`，非法迁移 A0400 拒绝）。
- 放弃（IN_DIAGNOSIS → REGISTERED）是唯一 sanctioned 的机外直写（读-守-改同事务）。

## 二、锁模型（状态键控，参照 RCP/EIS 对齐）

| 事件 | 锁行为 |
|---|---|
| 进入 待诊断/检查中 的单 | 领取：状态翻诊断中 + 抓 enter 锁（`lock_owner_uid/lock_at`） |
| 进入 **已诊断/已打印** 的单 | **只读查看**：状态不动、锁对不动，留 ENTER 日志行 |
| 提交（完成报告） | 签署落库后**同事务释放锁对**（`releaseOnSubmit`） |
| 放弃 | 释放锁对 + 实例回 REGISTERED（`releaseOnAbandon`） |
| 修改报告（显式撤签） | 召回边翻状态 + `grabOnReopen` 抓锁（仅此动词可抓签后行） |
| 抢锁谓词 | 已签行永不被 enter 抓（`status IN ('IN_DIAGNOSIS','REGISTERED')`） |

存量清扫：`V67` 把历史已签署行的残留锁对清空。

## 三、按钮矩阵

进入即翻状态：待诊断/检查中的单从队列进入 → 自动变诊断中。
页面实际只有三种形态：**诊断中 / 已诊断·已打印（同列）/ 已取消（进不去，拒绝横幅）**。

| 按钮 | 诊断中 | 已诊断 / 已打印 | 已取消 |
|---|---|---|---|
| 退出诊断 | ✅ | ✅ | ✅（横幅内含出口） |
| 修改报告 | — 不显示 | ✅ 唯一亮着的写入口 | — |
| 保存（草稿） | ✅ | 灰置 | 灰置 |
| 完成报告 | ✅ | 灰置 | 灰置 |
| 放弃 | ✅ | 灰置 | 灰置 |
| 预览 | 灰置（占位，随打印模板提案启用） | 灰置 | 灰置 |
| 打印 | 灰置（同上，与预览同批启用） | 灰置 | 灰置 |
| 危急值 | ✅ | ✅ | ✅ |
| 申请单 | ✅ | ✅ | ✅ |
| 存为模板 | ✅ | 灰置 | 灰置 |
| 信息修改（铅笔） | ✅ | — 隐藏 | — |
| 贴图（池勾选/双击） | ✅ | — 隐藏（池仍可浏览放大） | — |
| 贴图条拖动 / 取消贴图 × | ✅ | — 隐藏 | — |
| 单击放大（池 + 贴图条） | ✅ | ✅（只读浏览） | — |
| 采集浮窗（开关 / F7 / 最小化） | ✅ | ✅（免锁旁路，设计如此） | ✅ |
| 历史 / 同名 / 对比 / 操作记录（侧栏） | ✅ | ✅ | ✅ |
| 队列卡「我·锁定」标记 | ✅ 显示 | — 消失 | — |

## 四、不变式（两条）

1. **修改报告 XOR（保存/完成/放弃）**：修改报告只在 `COMPLETED/PRINTED` 渲染；
   保存/完成/放弃的 `disabled` 绑定 `status !== 'IN_DIAGNOSIS'`——条件互补，永不同时可用。
2. **前端灰置只是第一道**：重复完成/放弃被服务端谓词拒绝
   （`signOnSubmit`/`releaseOnAbandon` 要求 `owner=本人 AND status=IN_DIAGNOSIS`），
   返回「报告已由操作员 X 签发，不可重复操作」。

## 五、前端门控实现（报告页 `editable` 旗）

```ts
const editable = instance?.status === 'IN_DIAGNOSIS'
```

| 面 | 门控 |
|---|---|
| 保存/存为模板 tile | `disabled={!editable}` + `tile off` |
| 完成/放弃 tile | `disabled={instance?.status !== 'IN_DIAGNOSIS'}` |
| 修改报告 tile | `instance.status ∈ {COMPLETED, PRINTED}` 才渲染 |
| 预览/打印 tile | 永远灰置（占位） |
| 信息修改铅笔 | `display: editable ? undefined : 'none'` |
| 所见/意见 textarea | `readOnly={!editable}` |
| 测值 InputNumber | `disabled={!editable}` |
| 模板替换/追加动词 | `readOnly` 传入 `TemplatePanel`，动词隐藏 |
| 池贴图 affordance | `readOnly` 传入 `ImagePanel`（浏览保留、贴图隐藏） |
| 贴图条拖动/取消贴图 | `draggable={editable}` / `{editable && <button>}` |
| 自动保存 | `scheduleAutosave` 头部 `if (!editable) return` |
| 我·锁定标记 | `instance?.status === 'IN_DIAGNOSIS'` 才渲染 |
| enter 拒绝横幅 | 任何 `ApiError` 上屏（签后进入永不挂页） |

## 六、后端第二道谓词清单

| 操作 | 守卫 |
|---|---|
| enter | `acquireEnterLock`（幂等插行+抓锁；签后行 0 行 → 状态感知拒绝「已由操作员 X 签发」） |
| 保存草稿 | `saveDraftLocked`（owner + IN_DIAGNOSIS） |
| 贴图/取消贴图/排序 | `requireOwnerInDiagnosis` + 序列化行锁 |
| 提交 | `signOnSubmit`（owner + IN_DIAGNOSIS）→ 机翻 COMPLETED → `releaseOnSubmit` |
| 放弃 | `releaseOnAbandon`（owner + IN_DIAGNOSIS）→ 机外直写 REGISTERED |
| 修改报告 | 机召回边 → `grabOnReopen`（status ∈ {COMPLETED, PRINTED}，无主——任何医生可重开） |
| 信息修改 | 改单门（REGISTERED/**IN_DIAGNOSIS**）+ 类型化快照补丁（字段级 NULL 忽略） |
| 删除采图 | 免锁旁路（级联贴图 + 无洞重排），行锁只做序列化 |

## 七、操作日志（`us_order_operation_log`，追加式）

动作全集：REGISTER / AMEND / CANCEL（登记家族）· ENTER / REOPEN / SAVE_DRAFT /
SUBMIT / ABANDON（生命周期）· PASTE / UNPIN / REORDER（贴图家族）·
CAPTURE / DELETE_CAPTURE（采集家族）。

- 操作人走 `create_by` 审计填充，显示名经系统用户目录批量解析（读时 join，不落库）。
- 拒绝的操作随事务回滚——**拒绝永不留痕**。
- 读端 `GET /us/reports/{orderId}/operations`（`us:report:enter` 门控），前端侧栏
  「操作记录」弹窗消费（动作中文词表见报告页 `OPERATION_LABELS`）。

## 八、其他工作站复用提示

1. 状态集合替换后重推矩阵（放射双签：待初审/待终审/审核中各有自己的锁与召回边）。
2. `editable` 旗是唯一前端门——新增写面必须挂它，禁止按 status 散写判断。
3. 每个写面服务端必须有第二道谓词（owner + stage），前端灰置只是体验层。
4. 按钮与 (权限, 状态) 的映射在 EIS 里走字典（`getButsMapByReportStatusAndAuditCode`），
   lumen v1 用代码内联门控；按钮面膨胀后再考虑字典化。
