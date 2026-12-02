# Tasks

## 1. Tests first (red)

- [x] 1.1 种子测试（lumen-system 测试树，UsWorklistMenuSeedTests 形态）：三级树内容
      断言（数据根/档案组/患者档案页的锚键 + admin 授权行数）+ 全语句重放 no-op 证明
- [x] 1.2 门控测试：分页/详情无 `patient:archive:list` → A0301 deny envelope；修正/
      合并无 `patient:archive:update` → A0301；带权通过；`/internal/**` 不受影响
      （无 patient 权限的既有内部流照常）

## 2. Implement (green)

- [x] 2.1 lumen-system 种子迁移（实现时取下一空号）：数据/档案/患者档案三行 + admin
      自动授权，全语句内容锚定 + 幂等
- [x] 2.2 `PatientController` 方法级 `@PreAuthorize` 门控（D2 矩阵）
- [x] 2.3 核对结果 + 补齐：`PatientArchivePageQuery` 增 `cardNo`（identifier EXISTS
      探针，type card）+ `page()` 挂 `.exists`（PatientApiTests#pageFiltersByTheCard-
      Identifier 先红）；`PatientArchiveUpdateRequest` 无 cardNo 字段——卡号修正是
      identifier 写面，页面降只读展示（coordination 决策 3 修正）；`fullPermToken`
      扩为 rule+archive 双族（既有套件随门控更新）

## 3. Verify

- [x] 3.1 红→绿实录：种子 2 失败 + 1 错（迁移缺失）→ 3/3；门控 1 失败（perm-less
      200 放行）→ 4/4；`lumen-patient` 65/65 + `lumen-system` 335/335 全绿（JDK 11）
- [x] 3.2 verify.md L1/L2/L3 写证
