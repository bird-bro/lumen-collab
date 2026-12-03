# Tasks: us-report-workflow-sev

> TDD 全程红先；共享测试库（54329/lumen）；清扫一律 DELETE 硬删；构建 `cd lumen-sev && JAVA_HOME=$(/usr/libexec/java_home -v 11) ./mvnw test -q`。

## 1. 报告域地基（lumen-core + 表）

- [x] 1.1 Flyway 迁移（lumen-us 台账）：`us_report` / `us_report_image` / `us_capture_file` 三表 + 索引（orderId 唯一、(capture_file_id, report_id) 唯一、numberNo、patUid/name 历史查询复合索引）；注释不含 `);`；确定性种子仅 perms（任务 1.5）
- [x] 1.2 红：content jsonb v1 往返测试（findingsText/impression 保真、unknown version 拒绝）→ 绿：`org.birdbro.lumen.core.report` entity/mapper（ReportInstance/ReportImage/CaptureFile）+ content envelope
- [x] 1.3 红：normal v2 超范围计算测试（range/单边/text 各形态、over-range 标记不落库）→ 绿：测值校验服务
- [x] 1.4 红：报告域 service 接口 + impl 命名与 javadoc（REVERSED 2026-11-13 形态）编译通过
- [x] 1.5 perms 种子迁移：`us:report:*` 家族挂 诊断 菜单 + admin 授权；重跑 no-op 断言

## 2. 生命周期 HTTP 面（lumen-us）

- [x] 2.1 红：enter 抢占锁（REGISTERED/IN_EXAM → IN_DIAGNOSIS + 检查开始时刻 + 骨架初始化）→ 绿：`POST /us/reports/{orderId}/enter`（锁谓词条件更新）
- [x] 2.2 红：第二 enter 锁冲突（携带 owner 身份与持锁时刻）→ 绿：冲突错误形态
- [x] 2.3 红：draft 全量保存（owner 校验、version 检查、over-range envelope 回执）→ 绿：`PUT /us/reports/{orderId}/draft`
- [x] 2.4 红：submit 提交即签（owner 校验、COMPLETED + signed_by/signed_at 同事务）与非拥有者拒绝 → 绿：`POST …/submit`
- [x] 2.5 红：abandon 解锁回 REGISTERED（实例与临时池存活）→ 绿：`POST …/abandon`
- [x] 2.6 控制器薄胶水 + 统一错误码（errors spec 家族落点核对）

## 3. 临时池与贴图

- [x] 3.1 红：临时池上传/列表/删除（免锁旁路断言：他人持锁时仍可写池）→ 绿：`/api/v1/us/captures`
- [x] 3.2 红：贴图幂等（同 capture 文件重复贴图 no-op）→ 绿：`POST …/images`
- [x] 3.3 红：取消贴图不删池文件；删池文件级联删贴图并重排补洞 → 绿：`DELETE /{imageId}`、池删除
- [x] 3.4 红：拖拽重排批量回写（乱序提交断言 1..N 一事务）→ 绿：`PUT …/images/order`

## 4. 模板汇聚与跨单历史

- [x] 4.1 红：Feign 模板树/模板 content 汇聚（@MockBean 桩；US modality 过滤）→ 绿：`GET /us/report-templates`；降级路径（Feign 不可用回退进页骨架）
- [x] 4.2 红：历史检查（按 patUid 拉 COMPLETED，最新在前）→ 绿：`GET /us/reports/history?patUid=`（索引随查询落点补——tasks 1.1 的 patUid/name 复合索引挂账至此，batch1-review Minor#1）
- [x] 4.3 红：同名检查（同名他人 COMPLETED，排除本人）→ 绿：同端点 name 参数
- [x] 4.4 红：历史 detail（content + 贴图，无锁）→ 绿：detail 端点

## 5. 收口

- [x] 5.1 `mvnw test` 全绿（lumen-us + lumen-core 反应堆）；并行会话残余失败先单跑+查 mtime —— 715/0/0/0 exit 0（common 4 / core 77 / system 345 / patient 65 / us 224）
- [x] 5.2 `openspec validate us-report-workflow-sev` PASS；verify.md（L1 构建 / L2 spec 对齐 / L3 测试）——validate PASS（prose 长度 warning 为 house 风格）；verify.md 由 /opsx:verify 三层流程落盘
- [x] 5.3 归档前 hand-sync：主 spec `us-station/spec.md` 的「诊断页 no F children」不变式已被 V63（us:report:* 八子节点挂 诊断 页）事实取代——归档时随 delta 一并修订该段（batch1-review Important#1）—— 已按终审精确改文提前落（NO new F → no `us:order` F + V63 取代注记 + synced-from 行）
- [x] 5.4 归档前 hand-sync：exam-report「lifecycle enter 骨架」措辞对齐——进页骨架=空 content `{version:1, sections:[]}`（数据模型无 exam-item→模板绑定，套用=客户端驱动，batch2-report #1）；归档时把骨架语义并入 Template Aggregation requirement（batch2-report 协调点 #1）—— 已按终审精确改文落 delta 两处 + coordination 契约表 enter 行
