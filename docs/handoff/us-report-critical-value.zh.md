# 交接：US 报告页危急值闭环

- 日期：2026-12-18
- 变更：`us-report-critical-value-sev` + `us-report-critical-value-web`
- 当前状态：后端与前端代码均已实现并通过定向测试；等待真实环境用户验收，之后批量归档
- 结论口径：危急值描述由医生手输，不用字典；状态是独立字段，前端不做本地 toggle

## 1. 当前已实现

### 数据模型

新表：`us.us_report_critical_value`

| 字段 | 含义 |
|---|---|
| `critical_text` | 医生手输描述，上报时快照保存，打印/历史用它 |
| `status` | `REPORTED` / `CONFIRMED` / `CANCELLED` |
| `reported_by` / `reported_at` | 上报人和上报时间 |
| `confirmed_by` / `confirmed_at` | 确认人和确认时间 |
| `cancelled_by` / `cancelled_at` | 撤销人和撤销时间 |
| `deleted` | live row 标记；一条报告同时只有一条 live 事件 |

规则：

- 提交后的 `REPORTED` 描述只读；要修改必须先撤销，再重新上报。后端保留的事件替换能力只用于 `CANCELLED → 新上报`
- 已确认事件不允许直接重复上报；必须先显式撤销
- `REPORTED` 和 `CONFIRMED` 都可以撤销；撤销后变为 `CANCELLED`，可重新上报
- 一份报告只允许一条 live 事件
- 状态不是前端布尔值，也不是由描述推断

迁移：

- `lumen-us V75`：创建危急值事件表
- `lumen-us V76`：去掉草稿阶段的 `critical_code`
- `lumen-us V77`：增加撤销人/撤销时间字段，支持第一类 `CANCELLED` 状态
- `lumen-system V69/V70`：草稿阶段短暂建过危急值字典目录，随后按 2026-12-18 口径清理；不要再删除或重写这两个迁移历史

### API

#### 上报 / 更正

```http
POST /api/v1/us/reports/{orderId}/critical-value
Content-Type: application/json

{"criticalText":"门静脉主干内径 16mm，提示危急值"}
```

- 权限：`us:report:draft`
- 描述必填、trim 后非空、最长 255
- 响应返回完整 `ReportInstanceView`，其中 `criticalValue.status = REPORTED`

#### 确认

```http
POST /api/v1/us/reports/{orderId}/critical-value/confirm
```

- 权限：`us:report:enter`
- 响应返回完整 `ReportInstanceView`，其中 `criticalValue.status = CONFIRMED`

#### 撤销

```http
POST /api/v1/us/reports/{orderId}/critical-value/cancel
```

- 权限：`us:report:draft`
- `REPORTED` 和 `CONFIRMED` 均可撤销
- 响应返回完整 `ReportInstanceView`，其中 `criticalValue.status = CANCELLED`

### 前端行为

- `/us/report` 点击「危急值」tile 打开弹窗
- 弹窗为手输 `TextArea`，空白时不可提交
- 上报成功后页面 patch 返回的 instance，弹窗关闭
- 状态：
  - `NONE`：普通灰色样式
  - `REPORTED`：红色实底，描述只读，可「确认」或「撤销」
  - `CONFIRMED`：红色实底，描述只读，显示确认时间，可点「撤销」
  - `CANCELLED`：普通态，显示撤销时间，可重新上报
- 窄屏「更多操作 → 危急值」走同一个弹窗
- 操作记录支持显示：
  - `CRITICAL_REPORT` → 危急值上报
  - `CRITICAL_REPLACE` → 危急值更正
  - `CRITICAL_CONFIRM` → 危急值确认
  - `CRITICAL_CANCEL` → 危急值撤销

### 打印

打印 payload 的 `critical` 来自 live 事件的 `critical_text`：

- `REPORTED`：只显示描述
- `CONFIRMED`：描述 + `—— 已确认临床 yyyy-MM-dd HH:mm:ss`
- `CANCELLED`：保持 null，不在打印上显示
- 无事件：保持 `null`

## 2. 优先接下来做的事

### 2.1 真实环境用户验收

重启 `lumen-us`，让 V75/V76 生效后，走一遍完整 UI：

1. 进入 `/us/report/{orderId}`
2. 点击「危急值」
3. 手输描述并上报
4. 确认弹窗关闭，按钮变红
5. 重新打开弹窗，状态应为「待确认」，描述回显
6. 点击「确认」
7. 再打开弹窗，状态应为「已确认」，描述只读
8. 点击「撤销」，状态应为「已撤销」，按钮回到普通态
9. 再次上报或重新进入报告，状态不能丢
10. 查看打印预览，确认 `critical` 有值
11. 查看操作记录，确认上报/更正/确认/撤销都有记录
12. 刷新页面或切换到另一检查再切回，危急值状态必须保留

数据库抽查：

```sql
SELECT critical_text, status, reported_by, reported_at,
       confirmed_by, confirmed_at, deleted
FROM us.us_report_critical_value
WHERE order_id = :orderId
ORDER BY id DESC;
```

### 2.2 独立 stack verification

后端和前端已经各有 OpenSpec verify 文件：

- `openspec/changes/us-report-critical-value-sev/verify.md`
- `openspec/changes/us-report-critical-value-web/verify.md`

真实环境验收通过后，确认两个 `verify.md` 都保持 `Overall: PASS`。

### 2.3 跑最终回归

后端：

```bash
cd lumen-sev
JAVA_HOME=/Library/Java/JavaVirtualMachines/jdk-11.jdk/Contents/Home \
  ./mvnw -pl lumen-us -am test \
  -Dtest='UsReportCriticalValueApiTests,UsReportPrintApiTests,UsReportLifecycleApiTests,UsApplicationFeignRegistrationTests' \
  -DfailIfNoTests=false -q
```

前端：

```bash
cd lumen-web
pnpm vitest run src/test/api-clients.test.ts src/test/us-report-page.test.tsx --reporter=dot
pnpm build
```

### 2.4 批量归档

满足下面条件后归档：

- 用户验收通过
- 后端 verify PASS
- 前端 verify PASS
- 工作区关键改动不混入无关变更

注意：当前工作区还有其他未提交改动（例如 personal template 相关文件）。归档前的提交要分开检查，不要无脑 `git add -A`。按项目流程归档后可执行：

```text
/opsx:archive
```

两个 change 一起归档，并同步更新 coordination。

## 3. 已知/注意点

- 确认权限目前复用 `us:report:enter`。如果以后需要“临床确认人”和“报告上报人”分离，需要单独提权限方案。
- 本期不做 HIS 推送；事件表已经留好后续订阅/对接的形态。
- 字典方案已经废弃，不要再把 `critical_code` 或字典选择加回来。
- 报告页按钮状态必须来自 `instance.criticalValue`，不要恢复本地 `criticalReported` state。
- 如果前端点击仍无响应，先确认浏览器已加载最新前端代码；如果提交报接口不存在，先确认 `lumen-us` 已重启并应用 V75/V76。
- 2026-12-18 修复：普通进入/读取报告的 `ReportInstanceView` 现在也会带出 live `criticalValue`，刷新和切换检查不再丢状态。

## 4. 关键文件

### Backend

- `lumen-sev/lumen-core/src/main/java/org/birdbro/lumen/core/report/entity/ReportCriticalValue.java`
- `lumen-sev/lumen-core/src/main/java/org/birdbro/lumen/core/report/mapper/ReportCriticalValueMapper.java`
- `lumen-sev/lumen-us/src/main/java/org/birdbro/lumen/us/report/service/UsReportCriticalValueService.java`
- `lumen-sev/lumen-us/src/main/java/org/birdbro/lumen/us/report/service/impl/UsReportCriticalValueServiceImpl.java`
- `lumen-sev/lumen-us/src/main/java/org/birdbro/lumen/us/report/controller/UsReportController.java`
- `lumen-sev/lumen-us/src/main/resources/db/migration/V75__us_report_critical_value.sql`
- `lumen-sev/lumen-us/src/main/resources/db/migration/V76__us_report_critical_value_free_text.sql`
- `lumen-sev/lumen-system/src/main/resources/db/migration/V70__critical_value_dict_cleanup.sql`

### Frontend

- `lumen-web/src/api/us-report.ts`
- `lumen-web/src/pages/us/report/CriticalValueDialog.tsx`
- `lumen-web/src/pages/us/report/index.tsx`
- `lumen-web/src/pages/us/report/HistorySideRail.tsx`

### OpenSpec / Coordination

- `openspec/coordination/us-report-critical-value.md`
- `openspec/changes/us-report-critical-value-sev/`
- `openspec/changes/us-report-critical-value-web/`
