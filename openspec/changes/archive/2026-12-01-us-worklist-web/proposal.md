# Proposal

## Why

US 工作站目前只有登记台一个页面：登记完成后，医生没有任何列表面能看到检查单的全生命周期
（待诊断 → 诊断中 → 已完成），未来诊断工作台也没有进入口。EIS 参照系统在工作站里是
列表页 + 报告页双页形态（/ultrasonic/list + /ultrasonic/report），lumen 已裁决沿用该形态
（登记页固定 rail 不伸缩、worklist 独立保留，两入口并存各管一段——见
us-worklist 原型评审结论）。诊断页自身的书写工作台是下一个独立提案；本提案先落列表页
与其进入口。

## What Changes

- **新增 web 页面「诊断列表」**：路由 `us/worklist`（component key `us/worklist/index`），
  挂在 US 工作站 W 节点下，`us:order:list` 可见。页面 = 状态 chips（六状态 多选叠加 +
  statusCounts 计数，标签/颜色走 dict 1031 id-anchored lookup——us-order-query-extend-2
  确立的约定，本页跟随不另起）+ **登记页宽态现行查询带**（2026-12-01 裁决后的 RCP
  auto-fill 栅格 `minmax(380px,1fr)`：默认六键字段行 登记时间·检查室·检查号·患者姓名·
  就诊卡号·患者来源 + 查询/重置占下一空格 + 我的查询右钉；检查时间·检查项目·申请时间·
  申请医生·申请科室·报告医生·报告时间 藏「更多条件」默认折叠，检查室/患者来源为 IN-set
  多选，报告对沿用 truthful-empty 语义——与登记带同词表、全字段有活参数）+ 我的查询
  （search-filters API，PAGE_KEY `us/worklist`，保存载荷含日期对）+ `us-otable` 宽表
  （患者复合列 / 状态胶囊 / 操作列固定右缘）+ ConsolePagination。
- **操作列 = RCP 同款 icon-only**（用户裁决 2026-11-30）：`ConsoleAction` 壳层，icon +
  Tooltip，无文字标签。本提案唯一的行动作 = **诊断**（进 `/us/diagnosis` 占位路由）；
  打印预览 / 解锁 / 呼叫 不在本提案（报告内核 / 抢占锁 / 叫号域未立——报告内核提案时加，
  原型已记位）。
- **`/us/diagnosis` 占位路由**：router 内联占位（诊断工作台建设中），供诊断动作导航；
  诊断工作台提案会整体替换它。
- **默认查询口径**（原型拍板 ③ 建议值，随 2026-12-01 日锚裁决适配）：今日（登记时间对，
  日查询即 create_time）+ 已登记（REGISTERED）chip 默认选中；检查时间锚空置在更多条件里；
  诊断中/已完成/已打印核对走 chips 叠加或我的查询方案。
- **lumen-us V58 菜单种子**（V3 先例形态，跨 schema 写 system.menu_info；版本号接 us
  台账现役 V57 之后——V 号必须单调，插队号会触发 out-of-order 拒迁移）：C 页
  「诊断列表」path `worklist`、component `us/worklist/index`、perms `us:order:list`
  （复用现有权限族，**无新 API 契约、无新 F 按钮**）、sort 2；admin auto-grant +
  W 祖先 carry-over。
- 线上参数只用现役 `UsOrderPageQuery`（us-order-query-extend-2 已归档扩容后的全字段：
  status/roomId/patientSource 三个 IN-set 数组、createTime 对、applyTime 锚、accessionNo/
  patientId/cardNo/patientName/examItemName、hisApply* 三元组、报告对 truthful-empty）——
  带上字段与登记带同词表，全部有活参数，无死输入。

## Capabilities

### New Capabilities

<!-- 无新增 capability：worklist 页归入现有 web-us-station。 -->

### Modified Capabilities

- `web-us-station`：新增「Worklist Page」requirement（诊断列表页的两段结构、chips、查询行、
  icon-only 操作列、诊断导航、默认口径；`/us/diagnosis` 占位路由一并入内）。
- `us-station`：MODIFIED「Menu and Perms Seed」——在原登记页种子之上扩写：US ledger 额外
  种子「诊断列表」C 页（V3 同款 CONTENT-guard 纪律 + admin auto-grant，无 F 按钮）。
  原「Registration page joins the US workstation tree」场景原样保留（超集纪律）。

## Impact

- **前端**（lumen-web，主栈）：新增 `src/pages/us/worklist/index.tsx`；`src/router.tsx`
  加 worklist 路由 + `/us/diagnosis` 占位；`src/routes/menu-paths.ts` 加组件键映射
  （fixture-verbatim 纪律）；新增页测 `src/test/us-worklist-page.test.tsx`。
  另对 `src/pages/system/console-shell.tsx` 做一处**增量**改动：`ACTION_ICONS` 动词表
  增加 `enter`（ArrowRightOutlined，「诊断」的 icon-only 字形——现有动词表无进入/诊断
  语义，ConsoleAction 不允许文字标签，添加动词是壳层的 sanctioned 扩展路径）。
  样式全部复用登记页宽态 idiom（qFieldStyle/qLabelStyle/thStyle/tdStyle/chipsRow/
  us-otable/hue chips/ConsolePage/ConsolePagination/ConsoleAction），不改动登记页任何文件。
- **后端**（lumen-sev）：仅 `lumen-us/src/main/resources/db/migration/V58__us_worklist_menu_seed.sql`
  一个种子迁移（跨 schema 写 system.menu_info/role_menu，V3 逐条守卫形态 + setval 尾）；
  无 Java 代码变更，无新 API 契约。
- **规格**：web-us-station / us-station 两个 delta（见 Capabilities）。
- **不做**（记录边界）：报告预览/打印动作、解锁强解、呼叫/排队列、列设置 popover（列清单
  v1 固定）。已打印（PRINTED）是六状态之一（V56 已落），chips 照常渲染。
- **在途叠加**：`us-order-query-extend-2`（未归档）确立的 dict-1031 chips / 查询行语法 /
  status-counts 六状态零填充，本页直接跟随；两提案无规格冲突（本页为新增 requirement）。
