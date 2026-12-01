# Design

## Context

- 登记页宽态已确立全部所需 idiom（今日刚落，用户点名对齐）：`qFieldStyle/qLabelStyle/thStyle`
  （`token.fontSize` 表头、2026-11-30 居中裁决）、RCP auto-fill 栅格查询带（2026-12-01
  裁决：默认六键字段行 + 更多条件折叠 extras、IN-set 多选、登记时间对接管日默认）、
  small 控件密度、`chipsRow`（schip 多选 + 计数 + hue）、
  `us-otable`（sticky 表头 / ops 右钉 + 左阴影 / 注入式 hover 填充）、`ConsoleAction`
  icon-only、`ConsolePage` + `ConsolePagination` 壳、dict-1031 id-anchored chips。
- 在途 `us-order-query-extend-2`（未归档）已把六状态机器模型 + status-counts 六状态零填充
  + dict-1031 chips 写进规格，工作树已实现（`UsOrderStatus` 六值、V56 remap 已在 us 台账）。
  本页是它的**消费方**：跟随约定，不改它的任何文件。
- 后端种子先例 `lumen-us V3__us_menu_seed.sql`：跨 schema 写 `system.menu_info/role_menu`、
  内容锚点（W 节点只认 up_id 0 + type W + title）、NOT-EXISTS 幂等守卫、setval 尾、
  注释不带分号（重跑测试按分号切语句）。
- 页测惯例：`us-registration-page.test.tsx` 家族——在 API client 模块缝上 vi.mock，
  组件/页级断言走 DOM 文本与 role 查询。

## Goals / Non-Goals

**Goals:**
- 新页在视觉与交互语法上与登记页宽态**逐 idiom 同构**（用户裁决 2026-11-30：统一样式）。
- 操作列 RCP 同款 icon-only（glyph + Tooltip，`ConsoleAction` 壳）。
- 只接现有 wire 参数；无契约的入口一律不渲染死按钮/死输入。
- 种子迁移对现役库与全新库都幂等可重跑。

**Non-Goals:**
- 报告预览/打印、解锁、呼叫（报告内核 / 叫号域提案各带各的）。
- 列设置 popover（列清单 v1 固定九列；登记页那套显隐+拖拽要复用时另提）。
- 诊断工作台本体（`/us/diagnosis` 只落 inline 占位路由）。
- 登记/取消等单据动作（登记页已有；worklist 不重复承载）。

## Decisions

1. **chips/状态标签走 dict-1031 id-anchored lookup，不复制登记页的私有映射** —— 在途提案已
   把 hard-coded 标签地图判了退役，新页从第一天就按新约定长；备选（复制 statusLabels 数组）
   会在归档同步后立刻变成第二处漂移源。
2. **种子版本 V58（接 us 台账现役 V57 尾），不用 V3 式小号** —— Flyway 按版本序执行，
   V8 插在 V56/V57 之前会以 out-of-order 拒迁移（flyway-duplicate/陈旧 target 教训族）。
3. **「诊断」动作 = 纯前端导航到 `/us/diagnosis?orderId=`**，不改单据状态 —— 检查开始/抢占锁
   属报告内核语义（EIS 的「首次进报告页置 1100」同构），本提案不偷跑。
4. **诊断页占位 = router 内联 stub（AntD Result 建设中）** —— 一个路由条目，零新文件；
   工作台提案整体替换该条目。备选（跳过占位、诊断按钮禁用）会让导航链路无法页测。
5. **worklist 页是登记页 idiom 的镜像实现，不抽公共组件** —— 登记页 4000+ 行属冻结面，
   never-modify 纪律下不做抽取重构；小段纯逻辑（hue 映射、标签解析）按登记页先例
   「重复而非上提」，等报告内核提案时若出现第三个消费方再议共享层。
6. **列清单固定九列**：患者信息 / 检查项目 / 检查号 / 检查室 / 来源 / 登记时间 / 诊断医生 /
   状态 / 操作。诊断医生/登记时间骑现役 `pageOrders` 返回（create_by→登记、无报告域时
   诊断列空置 '—'——真实空态，不是造数）。

## Risks / Trade-offs

- [在途 us-order-query-extend-2 归档时同步主规格，本页 delta 与它先后归档顺序] → 本页
  delta 是纯 ADDED requirement，无块级冲突；归档顺序无依赖，谁先都合法。
- [诊断列数据源缺失（报告域未建）渲染 '—'] → 规格/页测明确空态语义；报告内核落地后由
  其提案补列内容，本页结构不变。
- [六状态 chips 的 dict-1031 lookup 在 dict 未配时退化] → 沿用在途提案的 neutral fill
  fallback + 原始枚举名兜底，不新增防错面。
- [种子跨 schema 写 system.* 需要 us 连接角色权限] → V3 头注已记录 GRANT 前置
  （docs/deployment/pg-init.sql 文档化），V58 沿用同一前置，无新动作。

## Migration Plan

- 部署顺序无跨服务依赖：V58 随 lumen-us 下一次启动自迁移；前端路由/映射随包发布。
- 回滚：种子迁移幂等（NOT-EXISTS 守卫），回滚即停用前端菜单（role_menu 删除即可让
  菜单项消失，页面路由无害残留在包内）；不写任何业务数据。

## Open Questions

<!-- 无：默认口径/列清单/占位路由均已在提案内记录为建议值或裁决值。 -->
