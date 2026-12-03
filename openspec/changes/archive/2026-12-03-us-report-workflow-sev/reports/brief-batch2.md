# Batch 2 Brief: 生命周期 HTTP 面（tasks 2.1–2.6）

You are implementing Batch 2 of `us-report-workflow-sev`. Read THIS brief + pointed files; do NOT load the full contract.

## Tasks（全部 TDD 红→绿）
2.1 enter 抢占锁：`POST /api/v1/us/reports/{orderId}/enter`——REGISTERED/IN_EXAM → IN_DIAGNOSIS（同事务写检查开始时刻到 order）；报告实例不存在则按 exam-item 模板链初始化骨架（content sections 空值）；锁谓词条件更新（design.md 决策 1：`UPDATE us_report SET lock_owner_uid=:me, lock_at=now WHERE order_id=:id AND (lock_owner_uid IS NULL OR lock_owner_uid=:me)`——插行与抢锁幂等合并）。响应：实例（content/贴图列表 numberNo 升序/临时池列表）
2.2 第二 enter 锁冲突：非 owner → 锁冲突错误（HTTP 409 形态、body 带 owner 身份与持锁时刻；错误码落点核对 errors spec 家族——读 `openspec/specs/errors/spec.md` 对应段，勿发明新码）
2.3 draft：`PUT /us/reports/{orderId}/draft`——owner 校验 + version 检查（≠1 拒绝）+ 全量 content 落库 + 响应 envelope 带 per-measure over-range 标记（Batch 1 的 ReportContentValidator）
2.4 submit：`POST …/submit`——owner 校验 → 同事务 IN_DIAGNOSIS → COMPLETED + signed_by=当前操作者、signed_at=now；非 owner 拒绝（同 2.2 错误形态）
2.5 abandon：`POST …/abandon`——解锁回 REGISTERED；报告实例与临时池存活；贴图保留
2.6 控制器薄胶水：`org.birdbro.lumen.us.report` 包 controller + service 胶水；DTO 显式字段（BeanUtil.copyProperties(src,dest,true) 房规、换名/转换显式）；统一错误响应形态照同服务既有 controller

## Authoritative files
- `openspec/changes/us-report-workflow-sev/specs/exam-report/spec.md`（Requirement: Report Instance Lifecycle——五个 Scenario 是验收原文）
- `openspec/changes/us-report-workflow-sev/design.md`（决策 1/2/3）
- `openspec/changes/us-report-workflow-sev/reports/batch1-report.md`（Batch 1 产出：entity/mapper/validator 清单与用法）
- 既有 controller 形态：`lumen-sev/lumen-us/src/main/java/org/birdbro/lumen/us/`（照抄同族注解/响应包装/错误抛出惯例）

## House conventions (hard)
- 同 Batch 1 brief 的构建/测试库/Entity/工具铁律（`lumen-sev/CLAUDE.md` + naming.md）
- 测试：锁竞争用**双操作者上下文**（A enter → B enter 断言 409 → A submit）；非 owner submit/abandon 拒绝；abandon 后实例/池存活断言；检查开始时刻写入断言
- service 薄胶水也走接口+impl（naming.md service-package-layout）

## Out of scope (YAGNI)
贴图/池端点（Batch 3）、Feign（Batch 4）、打印、管理员强解（未裁决，不做）。

## Deliverables
- 全生命周期端点 + 测试绿（双上下文竞争用例必含）
- Report: `openspec/changes/us-report-workflow-sev/reports/batch2-report.md`（RED 轮数/测试计数/偏离及理由）
- Commit: `feat(sev): the report lifecycle http surface (us-report-workflow-sev batch 2)`
