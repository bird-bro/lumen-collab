# Batch 1 Brief: 报告域地基（tasks 1.1–1.5）

You are implementing Batch 1 of `us-report-workflow-sev`. Read THIS brief + the files it
points to; do NOT load the full execution contract or unrelated specs.

## Tasks
1.1 Flyway 迁移（lumen-us 台账，V-next 顺延现有最大 V 号）：三表
  - `us_report`：id、order_id（唯一）、content jsonb（GIN 索引）、status（内核 token 文本：REGISTERED/IN_EXAM/IN_DIAGNOSIS/COMPLETED/PRINTED——报告实例自身不冗余存取消；token 取值见 specs/exam-report）、lock_owner_uid、lock_at、signed_by、signed_at、create_by/create_time/update_by/update_time
  - `us_report_image`：id、report_id、capture_file_id（FK 逻辑关联）、url、number_no、create_time；唯一键 (capture_file_id, report_id)
  - `us_capture_file`：id、order_id、url、mime、file_name、create_by/create_time
  - 索引：us_capture_file(order_id)；us_report_image(report_id, number_no)；content GIN
  - **注释不含 `);`**（icon-guard 教训）；无确定性数据种子（perms 见 1.5）
1.2 TDD 红→绿：content jsonb v1 往返（`{version:1, sections:[{name, measures:[{code,label,unit,normal,value}]}], findingsText, impression}`——findingsText/impression 保真；version≠1 拒绝）→ entity/mapper：`org.birdbro.lumen.core.report`（ReportInstance/ReportImage/CaptureFile + 各自 mapper）。**jsonb 列配 typed handler**（MyBatis-Plus 集合 jsonb 坑：mapper 同名"重载"静默走旧 SQL——新方法勿与既有同名）
1.3 TDD 红→绿：normal v2 超范围计算——模板 measures[].normal 是 tagged union（`{kind:"range",min,max}` / `{kind:"range",max}` 单边 / `{kind:"range",min}` / `{kind:"text",raw}`；解析规则见归档 rep-temp-normal-range：trim 后 `19-40`/`-`/`~` 分隔→range、`<5|≤5`→max 单边、`>3|≥3`→min 单边、不可解析→text verbatim）。对每个 measure value 计算 over-range 布尔标记（响应 envelope 附带，**不落库**、不拦截）。value 非数字/空 → 不标红
1.4 service 层：接口 + `impl/`（命名规则 REVERSED 2026-11-13：接口裸名无 I 前缀；`@Service/@Transactional` 在 impl；接口 javadoc；`@author birdbro` 类头）。本批先落 `ReportContentValidator`（1.3 的宿主）与三个 mapper 的编译级骨架，行为测试集中在 1.2/1.3
1.5 TDD 红→绿：perms 种子迁移——`us:report:*` 家族（enter/draft/submit/abandon/capture/paste/order/history 读）挂既有 **诊断** 菜单（component `/us/worklist`，见 us-station spec Menu and Perms Seed 形态）+ admin 角色授权；确定性 id（沿 catalId/id 惯例查同库既有 perms 种子取号段，避开应用序列）；重跑 no-op（`ON CONFLICT (id) DO NOTHING`）；setval 尾巴避开种子段

## Authoritative files (read first)
- `openspec/changes/us-report-workflow-sev/specs/exam-report/spec.md`（Requirement: Report Content Model / Report Perms Seed）
- `openspec/changes/us-report-workflow-sev/design.md`（表结构/锁/迁移纪律段）
- `lumen-sev/CLAUDE.md`、`.claude/rules/naming.md`（包/命名/作者铁律）
- 既有迁移参考：`lumen-sev/lumen-us/src/main/resources/db/migration/`（现有 V 号与 perms 种子形态——照抄同族 id 惯例）
- 归档先例：`openspec/changes/archive/2026-11-19-rep-temp-normal-range-sev/`（normal v2 解析规则正则与迁移写法）

## House conventions (hard)
- 构建/测试：`cd lumen-sev && JAVA_HOME=$(/usr/libexec/java_home -v 11) ./mvnw test -q`（单测可 `-pl lumen-us -am` 或 -Dtest 收窄；**前台 shell 丢 JAVA_HOME 必显式**）
- 共享测试库 127.0.0.1:54329/lumen（基座 docker）；测试清扫一律 **DELETE 硬删**（禁软删）；残余失败先单跑+查 mtime（并行会话）
- Entity：`@Builder` 必配 `@NoArgsConstructor/@AllArgsConstructor`；工具 Hutool 先行（StrUtil/CollUtil/BeanUtil）
- MyBatis-Plus jsonb：集合字段配 typed handler；`@TableLogic` 字段 updateById SET 静默剔除（软删空操作返回 true）——断言勿踩
- 新文件英文、`@author birdbro`；每文件 Apache-2.0 头按同包既有类抄

## TDD discipline
RED 先行（每任务至少一 WHEN/THEN 测试，先跑确认 FAIL）→ 最小实现 → GREEN → 精简。测试落 `lumen-us/src/test/java/org/birdbro/lumen/us/report/`（@SpringBootTest 向上走找 UsApplication；Feign 本批不涉及）。

## Out of scope (YAGNI)
controller/HTTP（Batch 2）、锁与状态流转（Batch 2）、贴图/池行为服务（Batch 3）、Feign（Batch 4）、打印/视频/审核。

## Deliverables
- 迁移文件 + entity/mapper + validator + perms 种子，全部测试绿
- Report: `openspec/changes/us-report-workflow-sev/reports/batch1-report.md`（做了什么/RED 轮数/测试计数/偏离 brief 的点及理由）
- Commit message: `feat(sev): the report domain foundation (us-report-workflow-sev batch 1)`
