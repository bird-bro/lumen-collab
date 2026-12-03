# Design: rep-temp-content-v3

## Context

模板内容模型现状（已归档 rep-template-structured-content + rep-temp-normal-range）：`content` v2 = `{version:2, sections:[{name, finding, measures}], impression}`，D1 互斥 = 分节行 `finding`/`impression` 两列强制 NULL 且不读（`RepTempServiceImpl` create/update 的 set-null 分支、guardContent 的 version==2 钉）。报告侧（已归档 us-report-workflow-sev，裁决 #9）报告实例文档 = `{version:1, sections:[{name, measures:[...,value]}], findingsText, impression}` —— 逐节文字已撤场，所见/意见各只有一块；报告页套用只重建节区，两段文字医生手写。内部契约 `GET /api/v1/setting/internal/rep-temps/{id}/content`（`RepTempInternalContent`）只暴露 id/name/version/sections。用户裁决 2026-12-03：content 只存分节测量骨架，所见/意见所有模板统一走两列，套用回填。演示数据（共享测试库 id 1286–1301）已手工对齐 v3 目标态。

## Goals / Non-Goals

**Goals**
- content v3 = 纯测量骨架（sections 只剩 name+measures；version 钉 3）；两列承载所有模板的固定所见/意见；写路径撤 set-null 分支；V63 一次性迁移恢复存量 impression；内部契约/套用回填补两列文本；web 编辑器双形态共用两列输入。

**Non-Goals**
- 报告实例文档形状不动（findingsText/impression 的单块语义本就是 v3 的镜像，无需改）。
- 报告纸面三大段渲染、测值控件、自动保存等 us-report-workflow-web 既有任务面不动（套用回填只改任务 4.4 的语义，随该活动变更落地）。
- 正常范围 v2 union（range/text）规则零改动；「N 节 · M 项」右表摘要保留。
- 测量项 code 可选语义、占位符 【左|右】 约定、预览 two-up 表式零改动（仅意见/所见数据源换列）。

## Decisions

1. **版本钉 2 → 3（而非 2 内加/减字段）**：v2→v3 是收缩性形状变更（删键），沿用 V47「版本号即形状契约」先例；guard 拒绝非 3（v1 plain-string normal、v2 残留 finding/impression 键都在拒绝面 naming the field）。迁移 V63 只重建 version=2 行。
2. **迁移把 content.impression 恢复到列，finding 列不动**：v2 行两列本就 NULL（D1 产物），节内所见文字随 v2 形状死亡（无恢复目标）；存量环境的分节模板会丢失节内所见文字（destructive，spec 已声明——产品语义本就裁定逐节文字撤场）。重放幂等（只触 version=2）。
3. **guardContent 保留、只换钉与键检查**：目录拒 content、version==3、normal union 规则原样；新增对 `sections[].finding` 键与顶层 `impression` 键的拒绝（naming the field）——不静默剥离，直写 API 的脏数据当场报错。
4. **内部契约在 `RepTempInternalContent` 上加 `finding`/`impression` 两个可选字段**（add-only Feign 纪律）；简单行内部接口继续答 `data=null`（消费侧 fail-close 不变），套用回填只发生在分节行——简单行的所见/意见回填暂不进本变更（活动变更 4.4 如需简单行回填，另行走聚合树接口的 prose 字段，不在本契约面）。
5. **编辑器双形态共用抽屉顶部的表现/意见输入**：简单模式=原两 textarea；分节模式=同样两个输入置于节卡片上方；底部影像意见块与节内所见 textarea 删除。简单→分节转换不再映射任何文本（两列保持），content 起空 sections 骨架；分节→简单仍拒绝。右表结构化行表现单元格保留「N 节 · M 项」摘要（结构提示仍有价值——记录的假设，若演示后觉得该格应显示所见全文，一行改动的事）；意见单元格统一读列。
6. **实体层撤字段**：`RepTempSection.finding`、`RepTempContent.impression` 删除（契约面随实体序列化——字段在就是契约垃圾）；`RepTempContent.version` 钉 3 校验迁到 service（现 Bean Validation @NotNull 保留 + service 比对）。演示数据已是 v3 形状，迁移在测试库为 no-op（version 已是 2 的行不存在——演示行已手工升 3 形状但 version 仍写 2，见 Risks）。

## Risks / Trade-offs

- [演示数据 version 仍为 2，V63 上线时会被"迁移"（剥键已剥，impression 列已填，重放结果不变但 version 置 3）] → 无害：迁移对该行的全部动作都是幂等收敛（impression 列已同值、键已无、version 2→3 正是目标）。迁移后补一次 `SELECT` 校验。
- [存量环境 v2 分节模板的节内所见文字不可恢复] → spec 声明 destructive；裁决本就逐节文字撤场，实际存量仅开发/测试环境。
- [两变更并行（本变更 + us-report-workflow-web 4.4）的合入顺序耦合] → 本变更先合；4.4 的回填消费内部契约新字段（可选字段，未合入前回填代码拿不到值——任务顺序在 tasks.md 里显式标注依赖）。
- [`RepTempContentJsonbTypeHandler` 反序列化对 v3 文档缺 finding/impression 键] → 实体字段删除后 Jackson 天然忽略未知键，无兼容层（HERO：不加 wrapper）。

## Migration Plan

V63（lumen-system，system schema）：单条 UPDATE — `version=2` 行 → `impression` 列 ← `content->'impression'`、content 重建（sections 按 WITH ORDINALITY 保序、measures 原样、去节 finding 键与顶层 impression 键、version 置 3）；简单/目录行不动；GIN 索引不动。回滚 = 无需（数据不可逆收缩，回滚版本只影响新写入）。

## Open Questions

（无——两个用户裁决已定：模型两列统一、套用回填；其余按上述假设落地，右表表现单元格的最终展示形态留待演示反馈。）
