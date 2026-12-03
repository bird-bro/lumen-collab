# Tasks: rep-temp-content-v3

## 1. Backend model + migration (lumen-system)

- [x] 1.1 红：`RepTempContentApiTests` 补 v3 用例——content version=3 通过、version=2 拒绝（含 `sections[].finding` 键 / 顶层 `impression` 键拒绝面 naming the field）、分节行写入后 finding/impression 两列保持请求文本（create/update 双路径不再 set-null）、content:null 全替换后两列存活且 sections 丢弃；绿：`RepTempContent` 删 `impression` 字段、`RepTempSection` 删 `finding` 字段、`guardContent` 换钉 version==3 + 新增两键拒绝、`RepTempServiceImpl.create/update` 撤 set-null 分支（update 路径两列改写请求文本）。验证：`./mvnw -pl lumen-system -am test -q` 全绿（重定向日志，报 exit code + 失败计数）。
- [x] 1.2 V63 迁移 `V63__rep_temp_content_v3.sql`：单条 UPDATE 只触 `content->>'version'='2'` 行——`impression` 列 ← `content->'impression'`、content 按 WITH ORDINALITY 重建（sections 保序、measures 原样、去节 finding 键与顶层 impression 键、version 置 3）。红：`RepTempContentV3MigrationTests`（V47 测试先例）——v2 行转换断言（impression 恢复、键剥离、保序、measures 逐字节）+ 重放幂等（二次执行零变化）。验证：迁移测试全绿 + 测试库 Flyway 重放零 diff。
- [x] 1.3 内部契约补两列：`RepTempInternalContent` 加 `finding`/`impression` 可选字段（add-only），`listInternalContent` 装配两列；红：`AuthRepTempInternalApiTests` 补断言——分节行响应携带两列文本、简单行仍答 `data=null`、目录/删除/私有仍 degrade。验证：测试全绿。
- [x] 1.4 Feign 镜像与消费侧同步：`lumen-feign` system 的 `RepTempInternalContent` 镜像加同名字段（add-only）；`lumen-us` 报告域套用响应透传两列（模板内容聚合响应补 finding/impression）。验证：`./mvnw test -q`（全 reactor）exit 0。

## 2. Web editor + preview (lumen-web)

- [x] 2.1 编辑器双形态共用两列输入：`setting/rep-template` 抽屉顶部 影像学表现/影像意见 textarea 双模式常驻（分节模式置于节卡片上方），分节卡片撤节内所见 textarea、底部影像意见块删除，保存体 content 按 v3 序列化（version 3、sections 只剩 name+measures）、两列随请求正常提交。验证：pnpm dev 起真后端——新建分节模板填两列 + 测量项保存后行数据两列非空、重开抽屉回显一致（文本/DOM 检查，无需截图）。
- [x] 2.2 转换与右表单元格：简单→分节撤映射（两列文本不动、content 起空骨架）；分节→简单仍拒绝；右表结构化行 意见 单元格改读 impression 列、表现单元格保留「N 节 · M 项」摘要。验证：页面文本/DOM 检查 + 既有 rep-template 套件回归绿。
- [x] 2.3 报告预览 modal：分节模式渲染顺序 = 各节 节名 + two-up 测量表 → 所见段落 → 意见段落（数据源改两列）；节内所见段落撤。验证：预览 DOM 断言 + 既有预览测试回归绿。

## 3. 活动变更 us-report-workflow-web 修订（artifact 编辑，随本提案提交）

- [x] 3.1 修订 `openspec/changes/us-report-workflow-web`：web-us-station delta 的 Template Tree and Apply requirement 升级为「confirm 后重建节区 + 回填所见/意见」、proposal/design 决策 7 与任务 4.4 描述同步、补依赖注记（回填字段来自 rep-temp-content-v3 内部契约，4.4 实现排在其合入之后）。验证：`openspec status --change us-report-workflow-web` 正常、delta 与本变更 exam-report delta 语义一致。

## 4. Verify

- [x] 4.1 全量验证：`./mvnw test -q`（全 reactor）+ `cd lumen-web && pnpm build` 均 exit 0；`openspec validate rep-temp-content-v3` 通过；共享测试库手工校验——迁移重放后 `SELECT id, finding IS NOT NULL, impression IS NOT NULL, content->>'version' FROM system.rep_temp WHERE content IS NOT NULL` 全行 v3 且两列齐全。（reactor 727/0 @ be98123；pnpm build 修复 TS6133 后 exit 0；validate PASS；库内 4 行 v3 两列齐全；真后端 API 用户实测正常）
