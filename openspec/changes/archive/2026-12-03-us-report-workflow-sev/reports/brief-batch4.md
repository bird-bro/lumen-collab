# Batch 4 Brief: 模板汇聚与跨单历史（tasks 4.1–4.4）

You are implementing Batch 4 of `us-report-workflow-sev`. Read THIS brief + pointed files; do NOT load the full contract.

## Tasks（全部 TDD 红→绿）
4.1 模板汇聚：Feign client 调 lumen-system 检查设置域（模板树 + 模板 content）——先查 `lumen-sev/lumen-feign/`（或 lumen-system 对外 API）既有模板读端点与 Feign client 惯例；`GET /api/v1/us/report-templates?modality=US` 返回树（folders + leaves + content 摘要 节计数）；套用端点 `GET /api/v1/us/report-templates/{id}/content` 出骨架（sections 空值）。**Feign 消费方测试 = @MockBean 桩**（套件基座先例：`@MockBean` the Feign interface；FeignAutoConfiguration classpath 陷阱见记忆/既有测试）。降级：Feign 失败 → 模板树端点返回空树 + 警告（进页骨架=空 content，Batch 2 事实——勿按旧说法「已按 exam-item 模板链初始化」实现）；**flags 归源对齐**：draft over-range 计算改用模板 normals（当前按提交文档 normals 的过渡实现在此对齐 design 决策 3，batch2-review Minor#3）
4.2 历史检查：`GET /api/v1/us/reports/history?patUid=`——该患者全部 COMPLETED 报告（跨科室单，按 exam_order 关联），最新在前；list 字段：患者身份、检查项目、报告医生（signed_by 名）、诊断时刻、检查号
4.3 同名检查：同端点 `?name=`——同名**他人**的 COMPLETED 报告（排除本人），最新在前
4.4 历史 detail：`GET /api/v1/us/reports/history/{reportId}`——content + 贴图列表，无锁、无状态副作用；不存在/非 COMPLETED → 404 形态
   - 跨单读取 = 只读查询（JOIN exam_order/exam_patient 或经既有查询服务；勿复制患者数据——patient-domain 决策：无冗余快照）

## Authoritative files
- `openspec/changes/us-report-workflow-sev/specs/exam-report/spec.md`（Requirement: Cross-Order History Read / Template Aggregation——四个 Scenario 是验收原文）
- `openspec/changes/us-report-workflow-sev/design.md`（决策 4/6）
- `openspec/changes/us-report-workflow-sev/reports/batch1-report.md`…`batch3-report.md`（惯例延续）
- Feign 先例：`lumen-sev/lumen-feign/` 模块 + 既有消费方测试（@MockBean 缝桩）

## House conventions (hard)
- 同前批（显式 JDK 11、DELETE 硬删、Lombok、Hutool、naming.md service-package-layout 接口+impl）
- Feign 测试桩断言：modality=US 过滤、降级空树、content 骨架 shape（sections code/label/unit/normal 空值）
- 历史查询断言：本人 COMPLETED 全量最新在前；同名排除本人；detail 404 形态

## Out of scope (YAGNI)
知识库、合并报告、打印、模板写侧（lumen-system 只读被消费）。

## Deliverables
- 模板汇聚 + 历史端点全绿
- Report: `openspec/changes/us-report-workflow-sev/reports/batch4-report.md`（RED 轮数/测试计数/Feign 端点落点/偏离及理由）
- Commit: `feat(sev): template aggregation and cross-order history (us-report-workflow-sev batch 4)`
