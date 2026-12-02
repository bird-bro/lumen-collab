# Verify: patient-archive-correction-sev

## L1 Build

`./mvnw -pl lumen-patient -am test -q` → exit 0（含 -am reactor 编译）；`-pl lumen-system -am` 同。JDK 11（JAVA_HOME 显式，Lombok TypeTag 坑未触发）。

## L2 Spec Alignment (WHEN/THEN → evidence)

patient-archive delta 三 requirement：

| 场景 | 证据 |
|:--|:--|
| A fresh install converges to the three-level tree | `PatientArchiveMenuSeedTests.dataRootAndArchiveGroupAndPageAreSeeded` — 数据根(up_id 0 M)/档案组(path NULL + 父锚)/患者档案页(path patients + component system/patients/index + perms) 全锚定断言 3/3 绿 |
| Re-execution is a row-count no-op | `reExecutionIsARowCountNoOp` — 全语句重放前后 seedState 相等 |
| The parallel report-status seed is not disturbed | V59 行未被触碰（套件全绿 + coordination gate 记录取号纪律）；种子只插 数据/档案/患者档案 行 |
| The page list and detail require the list perm | `PatientArchivePermGateTests.permLessCallerIsDeniedOnEveryArchiveRoute`（A0301）+ `listPermReadsPageAndDetail`（带权 200 + idNo 定向命中） |
| The update and merge require the update perm | 同上（PUT/merge 拒绝 + 拒绝零行变）+ `updatePermAmendsAndConfirmsMerge`（带权改名落库 + 合并 200） |
| Existing department flows are untouched | `/internal/**` 不动（PatientInternalApiTests 全绿）；US 解析面（no patient:* perms client-side）不经公共 PatientController |
| A merged archive refuses correction | 服务 guard 既有行为不变（PatientMergeServiceTests 全绿作为回归基线） |
| Correction propagates through the outbox | outbox wiring 不动（PatientOutboxTests 全绿回归） |

## L3 Suite

- `lumen-patient`: 65/65（新增 PermGate 4 + PatientApiTests 卡号过滤 1；既有全绿）
- `lumen-system`: 335/335（新增 MenuSeed 3；既有全绿）

## Conclusion

PASS — 可归档（跨栈 gate：待 patient-archive-correction-web 视觉确认后批量归档）。
