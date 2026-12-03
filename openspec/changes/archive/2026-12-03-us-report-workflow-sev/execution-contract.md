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

- **Change name**: us-report-workflow-sev
- **Problem to solve**:
US 工作站止步于登记/工作台/改单（us-station spec 现有 Requirement 全部止于登记面）——检查之后的报告环节没有任何后端能力：报告实例、抢占锁、采图临时池、贴图排版、跨单历史均不存在，web 诊断页（原型 `docs/prototypes/us-diagnosis-workbench.html` v2）无真后端可依。模板侧（rep-template 已归档）只定义了 content 骨架，实例侧的填写/校验/签发是它兑现价值的最后一环。内核 exam-workflow-kernel 的 booking→registration→exam→report 四段中 report 尚为空白。

<!-- REVIEWED: summarize the above into 1-2 sentences -->
- **In scope**:

- **Out of scope**:
<!-- REVIEWED: extract 'Out of scope' items from the scope section above -->

## Approved Behavior

<!-- REVIEWED: review and confirm these verification scenarios -->
- `specs/exam-report/spec.md`
5:### Requirement: Report Instance Lifecycle
22:#### Scenario: Entering the report page acquires the lock and starts the exam
31:#### Scenario: A second enter on a locked report is refused with owner identity
38:#### Scenario: Draft autosave persists content and returns over-range flags
46:#### Scenario: Submit signs the report and completes the order
53:#### Scenario: Abandon releases the lock back to the queue
59:### Requirement: Report Content Model
73:#### Scenario: Content document round-trips with findingsText
80:#### Scenario: Unknown content version is rejected
85:### Requirement: Capture Staging Pool
96:#### Scenario: Staging capture bypasses the report lock
103:#### Scenario: Staging files survive abandon and re-enter
108:### Requirement: Report Image Paste and Ordering
119:#### Scenario: Pasting is idempotent per staging file
124:#### Scenario: Drag reorder persists the batch sequence
130:#### Scenario: Deleting a pasted staging file cascades
136:### Requirement: Cross-Order History Read
145:#### Scenario: History lists this patient's completed reports
151:#### Scenario: Same-name query returns other patients sharing the name
157:### Requirement: Template Aggregation for the Writing Surface
167:#### Scenario: Template list aggregates from the setting domain
173:#### Scenario: Applying a template yields the section skeleton
180:### Requirement: Report Perms Seed
190:#### Scenario: Seed grants the report family to admin and re-runs clean


## Design Constraints

- **Architecture/Decisions**:
1. **锁实现** = `us_report.lock_owner_uid` + DB 条件更新（`UPDATE … WHERE lock_owner_uid IS NULL OR = :me`），抢占/校验一条 SQL，无额外锁表。放弃/提交用同一谓词；非拥有者拿 0 行 → 锁冲突错误（带 owner 身份，NOTES §2.1 语义）。
2. **状态流转** = 复用内核 exam-order 状态列，进页/提交/放弃在同事务内改 order token + 写报告行（REGISTERED/IN_EXAM → IN_DIAGNOSIS → COMPLETED；放弃回 REGISTERED）。检查开始时刻 = 进页时刻（EIS「首次进报告页置位」同构）。
3. **content 校验** = 只做 version 检查 + normal v2 超范围计算（读模板 normals，逐 measure 出 over-range 标记附在响应 envelope；不落库、不拦截）。sections 结构不做服务端突变（书写面不增删节——structure 归模板）。
4. **模板汇聚** = Feign `lumen-system` 检查设置域（模板树 + content 读取）；失败降级：模板树不可用时报告实例仍可用（骨架来自进页时缓存的 exam-item 模板链），Feign 桩走 @MockBean 套件基座先例。
5. **贴图编号** = numberNo 批量重排接口（一次事务按提交序列回写 1..N）；贴图幂等键 = (capture_file_id, report_id) 唯一索引；级联 = 删临时池行时删已贴行并重排补洞。
6. **跨单历史** = 只读查询：按 patUid 拉本人 COMPLETED 报告 + 按 name 拉同名他人 COMPLETED 报告；无锁、无状态副作用；detail 端点按报告 id 出 content + 贴图。
7. **perms 种子** = `us:report:*` 家族挂 诊断 菜单（component 已归档），admin 自动授权走 RoleService 家族（menu-manage-service-merge-into-role 备忘若届时未并入则沿现状调用点）。
8. **范围外锚点**：打印接口不建（打印 tile 由 COMPLETED 前端控制可用性）；视频/录像表不建；审核字段不建（签名=提交即签）。
- **Technical constraints**:
<!-- REVIEWED: fill from proposal Constraints -->

## Task Batches

<!-- REVIEWED: review task batching; adjust goals/inputs/outputs per batch -->
7:- [ ] 1.1 Flyway 迁移（lumen-us 台账）：`us_report` / `us_report_image` / `us_capture_file` 三表 + 索引（orderId 唯一、(capture_file_id, report_id) 唯一、numberNo、patUid/name 历史查询复合索引）；注释不含 `);`；确定性种子仅 perms（任务 1.5）
8:- [ ] 1.2 红：content jsonb v1 往返测试（findingsText/impression 保真、unknown version 拒绝）→ 绿：`org.birdbro.lumen.core.report` entity/mapper（ReportInstance/ReportImage/CaptureFile）+ content envelope
9:- [ ] 1.3 红：normal v2 超范围计算测试（range/单边/text 各形态、over-range 标记不落库）→ 绿：测值校验服务
10:- [ ] 1.4 红：报告域 service 接口 + impl 命名与 javadoc（REVERSED 2026-11-13 形态）编译通过
11:- [ ] 1.5 perms 种子迁移：`us:report:*` 家族挂 诊断 菜单 + admin 授权；重跑 no-op 断言
15:- [ ] 2.1 红：enter 抢占锁（REGISTERED/IN_EXAM → IN_DIAGNOSIS + 检查开始时刻 + 骨架初始化）→ 绿：`POST /us/reports/{orderId}/enter`（锁谓词条件更新）
16:- [ ] 2.2 红：第二 enter 锁冲突（携带 owner 身份与持锁时刻）→ 绿：冲突错误形态
17:- [ ] 2.3 红：draft 全量保存（owner 校验、version 检查、over-range envelope 回执）→ 绿：`PUT /us/reports/{orderId}/draft`
18:- [ ] 2.4 红：submit 提交即签（owner 校验、COMPLETED + signed_by/signed_at 同事务）与非拥有者拒绝 → 绿：`POST …/submit`
19:- [ ] 2.5 红：abandon 解锁回 REGISTERED（实例与临时池存活）→ 绿：`POST …/abandon`
20:- [ ] 2.6 控制器薄胶水 + 统一错误码（errors spec 家族落点核对）
24:- [ ] 3.1 红：临时池上传/列表/删除（免锁旁路断言：他人持锁时仍可写池）→ 绿：`/api/v1/us/captures`
25:- [ ] 3.2 红：贴图幂等（同 capture 文件重复贴图 no-op）→ 绿：`POST …/images`
26:- [ ] 3.3 红：取消贴图不删池文件；删池文件级联删贴图并重排补洞 → 绿：`DELETE /{imageId}`、池删除
27:- [ ] 3.4 红：拖拽重排批量回写（乱序提交断言 1..N 一事务）→ 绿：`PUT …/images/order`
31:- [ ] 4.1 红：Feign 模板树/模板 content 汇聚（@MockBean 桩；US modality 过滤）→ 绿：`GET /us/report-templates`；降级路径（Feign 不可用回退进页骨架）
32:- [ ] 4.2 红：历史检查（按 patUid 拉 COMPLETED，最新在前）→ 绿：`GET /us/reports/history?patUid=`
33:- [ ] 4.3 红：同名检查（同名他人 COMPLETED，排除本人）→ 绿：同端点 name 参数
34:- [ ] 4.4 红：历史 detail（content + 贴图，无锁）→ 绿：detail 端点
38:- [ ] 5.1 `mvnw test` 全绿（lumen-us + lumen-core 反应堆）；并行会话残余失败先单跑+查 mtime
39:- [ ] 5.2 `openspec validate us-report-workflow-sev` PASS；verify.md（L1 构建 / L2 spec 对齐 / L3 测试）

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
