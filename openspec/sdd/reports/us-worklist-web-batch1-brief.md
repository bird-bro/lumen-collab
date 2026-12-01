# Batch 1 Brief — us-worklist-web（后端 V58 菜单种子）

## Tasks（tasks.md 1.1-1.2）
1.1 写 `lumen-sev/lumen-us/src/main/resources/db/migration/V58__us_worklist_menu_seed.sql`
1.2 种子测试覆盖：W 节点带诊断列表 C 页 + admin 授权 + 幂等重跑零行变更

## 事实（不要重新发现）
- 唯一先例：`lumen-sev/lumen-us/src/main/resources/db/migration/V3__us_menu_seed.sql` ——
  逐条读它，语句形态完全照抄：跨 schema 显式 `system.` 限定（us 表不限定）、W 节点内容锚点
  （up_id 0 + type W + title '超声工作站'，绝不假设 id）、每条 INSERT 包 NOT-EXISTS 幂等守卫、
  注释行**不得含分号**（重跑测试按分号切语句）、尾部 setval 两条。
- 种子内容（无 F 子节点，与 V3 的差异就在这里）：
  - C 页：title `诊断列表`，path `worklist`，component `us/worklist/index`，
    perms `us:order:list`（复用权限族，无新 perm），icon NULL，sort 2。
  - admin auto-grant（role 1）：新 C 页 + W 祖先（V3 第 4 段形态）。
  - W 祖先 carry-over（V3 第 3 段形态，m.perms IN ('us:order:list') 时注意：该 perm 现在挂在
    两条 C 页上，carry-over 的 JOIN 会把持有登记页的角色也带出来——这正是期望行为
    （持有 us:order:list 的角色获得 W 祖先），照抄 V3 形态即可，注释里写明。
- 版本号必须 V58：us 台账现役 V57（V56/V57 已在），插小号 = Flyway out-of-order 拒迁移。
- 测试基座：`UsMenuSeedTests extends UsIntegrationTestBase`（读全文）——CONTENT 断言、
  重跑 no-op 证明。新测试类 `UsWorklistMenuSeedTests`（**新文件**，不动既有类的方法），
  断言：W 锚点下 component=`us/worklist/index` 的 C 页恰一条（title/path/sort）；
  admin role_menu 含该页与 W 祖先；重跑零行变更（照 UsMenuSeedTests 的重跑手法）。

## ⚠ 已知连带（预先裁决，不要上报为新发现）
`UsMenuSeedTests.registrationPageJoinsTheUsWorkstationTree` 断言
「perms='us:order:list' 的 C 页恰一条」——V58 后该断言会变成 2 条而失败。
**处置（设计已定）**：把该断言的筛选条件从 `perms` 改为 `component = 'us/registration/index'`
（保留原意图：登记页恰一条、键内容锚定），注释注明 V58 复用权限族的背景。这是本 batch 内
对既有测试文件的唯一允许改动；其余既有测试若因此失败，同样按「收紧到 component/perm 精确
语义」处理，不放宽、不删除断言。

## 纪律
- TDD：先写 UsWorklistMenuSeedTests（RED——迁移未跑或断言失败），再落迁移，确认 GREEN；
  重跑 no-op 断言单独 @Test。
- 构建/测试命令（JDK 11 前置）：`export JAVA_HOME=/Library/Java/JavaVirtualMachines/jdk-11.jdk/Contents/Home`
  后在 `lumen-sev/` 跑 `./mvnw -pl lumen-us -am test -q`，输出重定向文件，报 exit code + 计数。
  测试依赖共享测试库（.env-test.local），连接失败属于环境问题不是代码问题——如实报告。
- **不 commit**（协调者统一按路径提交）；只改上述两个文件 + 允许的既有测试收紧。
- 停止条件：发现规格矛盾/需要新接口/环境不可达 → BLOCKED 报告，不自行扩权。

## 报告
写到 `openspec/sdd/reports/us-worklist-web-batch1-report.md`（≤80 行）：
RED/GREEN 证据、测试计数、改动文件清单、既有测试收紧点。
