# Design: us-report-workflow-sev

## Context

lumen-sev 是 Maven 聚合器（JDK 11 / Spring Boot 2.5.15，reactor 从 lumen-sev/ 构建）。`lumen-core` 是非可执行 jar（无 controller），`lumen-us` 是 US 服务壳（`org.birdbro.lumen.us.UsApplication`，scanBasePackages `org.birdbro`，`@MapperScan org.birdbro.**.mapper`）。模板域（content jsonb v2 tagged-union normals）已归档在 lumen-system 检查设置域；词表 1032 已归档（label 权威，token 仍是内核枚举）。共享测试库基座 127.0.0.1:54329/lumen（pgsql-test-lumen MCP）；Feign 消费方测试缝桩先例 = @MockBean 套件基座。

## Layout / Modules

- `lumen-core`：`org.birdbro.lumen.core.report` — entity / mapper / dto / service（接口 + impl/，命名规则 REVERSED 2026-11-13）；类头 `@author birdbro`；`@Builder` 必配 `@NoArgsConstructor/@AllArgsConstructor`；BeanUtil.copyProperties(src, dest, true) 房规；Hutool 先行。
- `lumen-us`：`org.birdbro.lumen.us.report` — controller（`/api/v1/us/reports/**`、`/api/v1/us/captures/**`）+ 薄 service 胶水 + Feign client（lumen-system 检查设置域：模板树/模板 content）。
- 表（lumen-us schema，Flyway V-next，lumen-us 台账）：
  - `us_report`：orderId 唯一、content jsonb（GIN）、status（内核 token）、lock_owner_uid/lock_at、signed_by/signed_at、create/audit 列。
  - `us_report_image`：reportId、captureFileId、url、numberNo（序驱动打印版式）。
  - `us_capture_file`：orderId、url、mime、create_by/at（免锁旁路——不持锁写）。
- 迁移纪律：确定性种子 id；`ON CONFLICT (id) DO NOTHING`；setval 尾巴避开种子段；注释不含 `);`（icon-guard 教训）。

## Decisions

1. **锁实现** = `us_report.lock_owner_uid` + DB 条件更新（`UPDATE … WHERE lock_owner_uid IS NULL OR = :me`），抢占/校验一条 SQL，无额外锁表。放弃/提交用同一谓词；非拥有者拿 0 行 → 锁冲突错误（带 owner 身份，NOTES §2.1 语义）。
2. **状态流转** = 复用内核 exam-order 状态列，进页/提交/放弃在同事务内改 order token + 写报告行（REGISTERED/IN_EXAM → IN_DIAGNOSIS → COMPLETED；放弃回 REGISTERED）。检查开始时刻 = 进页时刻（EIS「首次进报告页置位」同构）。
3. **content 校验** = 只做 version 检查 + normal v2 超范围计算（读模板 normals，逐 measure 出 over-range 标记附在响应 envelope；不落库、不拦截）。sections 结构不做服务端突变（书写面不增删节——structure 归模板）。
4. **模板汇聚** = Feign `lumen-system` 检查设置域（模板树 + content 读取）；失败降级：模板树不可用时报告实例仍可用（骨架来自进页时缓存的 exam-item 模板链），Feign 桩走 @MockBean 套件基座先例。
5. **贴图编号** = numberNo 批量重排接口（一次事务按提交序列回写 1..N）；贴图幂等键 = (capture_file_id, report_id) 唯一索引；级联 = 删临时池行时删已贴行并重排补洞。
6. **跨单历史** = 只读查询：按 patUid 拉本人 COMPLETED 报告 + 按 name 拉同名他人 COMPLETED 报告；无锁、无状态副作用；detail 端点按报告 id 出 content + 贴图。
7. **perms 种子** = `us:report:*` 家族挂 诊断 菜单（component 已归档），admin 自动授权走 RoleService 家族（menu-manage-service-merge-into-role 备忘若届时未并入则沿现状调用点）。
8. **范围外锚点**：打印接口不建（打印 tile 由 COMPLETED 前端控制可用性）；视频/录像表不建；审核字段不建（签名=提交即签）。

## Test Strategy (TDD)

- 红先：每 Requirement 至少一 WHEN/THEN 落 service/controller 测试（共享测试库，清扫一律 DELETE 硬删；残余失败先查并行 RED）。
- 锁竞争用双上下文测试（两个操作者 id 序列）；幂等贴图用重复提交断言；重排用乱序提交断言 1..N。
- Feign 汇聚 @MockBean 桩（消费方缝桩先例）；jsonb 往返用 pgjsonb 断言 findingsText/impression 保真。
- mvnw 需显式 JDK 11（前台 shell 丢 JAVA_HOME；Lombok TypeTag 崩溃假象——构建命令 `cd lumen-sev && JAVA_HOME=$(/usr/libexec/java_home -v 11) ./mvnw test -q`）。
