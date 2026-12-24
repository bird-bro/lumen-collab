# Batch 3 Brief — us-worklist-web（前端诊断列表页 + console-shell 动词增量）

## Tasks（tasks.md 3.1-3.3）
3.1 页测先行 `lumen-web/src/test/us-worklist-page.test.tsx`（RED）
3.2 `lumen-web/src/pages/us/worklist/index.tsx`（GREEN）
3.3 页测全绿 + L1 build 检查

## 权威顺序
1. 规格：`openspec/changes/us-worklist-web/specs/web-us-station/spec.md` § Worklist Page（4 场景）
2. 原型：`docs/prototypes/us-worklist.html`（样式权威已被用户三条裁决修正：操作列 icon-only、
   样式对齐登记页宽态——原型里的 CSS 值**以登记页实现为准**，原型只看结构与列清单）
3. 实现事实（以下行号来自当前工作树，全部先读再写）：

## 登记/壳层 idiom 锚点（`lumen-web/src/pages/us/registration/index.tsx`，4238 行——只读不写）
- 查询带：L1821-1975（单行 flex-wrap、qFieldStyle/qLabelStyle L1390-1393、RangePicker 280
  allowClear=false presets、输入 180 small mono 无 placeholder、查询/重置 trailing、
  我的查询 Popover L1908-1972 marginLeft:auto、重置 setFilters 字段清单 L1894-1900）
- 表头/单元格：thStyle L1386-1399（token.fontSize、textAlign center per L2189-2190）、
  tdStyle L1400-1402（padding '9px 8px'）
- chips：chipsRow L1720 前后（schip 多选 toggle + 计数 mono 13 + CheckOutlined 激活块 +
  data-status-hue）；schipStyle/chipCheckStyle 定义在 L1360 附近；statusCounts 喂计数
- 表格：us-otable L2173-2330（sticky 表头 stickyHeadStyle、ops 右钉 opsPinShadow L2201、
  注入式 hover 样式 L2179、wideCols 键控列）
- 患者两行格 + emgChip 急红块 + sourceTag：L1469-1484、wide 患者格渲染 L1518 起
  （「the per-key cell content」段）
- 状态：usOrderStatusLabels()/usOrderStatusFallbackLabels() 消费 L448-460 + L1005-1022
  （seed fallback + 失败 messageApi.error 不阻塞）
- 壳：ConsolePage L1675、ConsolePagination L2306（共 N 条 + antd 形态）
- 房间目录加载 + 失败带（检查室下拉数据源，403 降级不阻塞）：grep `roomsFailed`
- 检查时间 range ⇄ applyTimeStart/End 的 wiring：grep `applyRangeValue` / `onApplyRangeChange`

## dict-1031（`lumen-web/src/utils/dict-items.ts`，直接 import 复用，勿复制）
- `US_ORDER_STATUS_DICT_ID`(1031) / `US_ORDER_STATUS_BRIDGE`（枚举→code 103101-103106 +
  fallback） / `usOrderStatusFallbackLabels()` / `usOrderStatusLabels()`（session 缓存）/ `hueChipColors`（grep import 处）
- 菜单可见性 perms：`us:order:list`；页内不设其它动作权限（诊断=纯导航）

## console-shell 增量（`lumen-web/src/pages/system/console-shell.tsx`）
- `ACTION_ICONS`（L192-218）追加动词 `enter: ArrowRightOutlined`（注释：诊断/进入工作台动词，
  非编辑动词显式传 icon 的 invariant；本 change 唯一允许的既有文件改动）
- 诊断动作：`<ConsoleAction label="诊断" icon="enter" onClick={() => navigate('/us/diagnosis?orderId=' + row.orderId)} />`
  —— useNavigate 来自 react-router（router.tsx 里页面挂载方式参考 UsRegistrationPage 的挂载）

## 页面契约（硬性）
- 默认：今日范围（检查时间锚 applyTimeStart/End，今天 00:00:00~23:59:59，wiring 照登记页）+
  REGISTERED chip 激活；filters.status 是数组，chips 多选叠加
- 列（九列）：患者信息（两行：L1 姓名20px/性别·年龄16px/急红块；L2 就诊卡号·来源 tertiary）/ 检查项目 / 检查号（mono）/ 检查室（roomName，null→'—'）/ 来源（tertiary 文本）/ 登记时间（createTime，mono）/ 诊断医生（**恒 '—'**：报告域未建的真实空态，注释说明）/ 状态（statusChip）/ 操作（右钉，仅诊断一个 icon 动作；**打印/解锁/呼叫绝不渲染**）
- 查询行字段序：检查时间·检查室·检查号·影像号·就诊卡号·患者姓名·来源·检查项目（八个，
  全部有 wire 参数；挂起六字段不渲染）
- 我的查询：PAGE_KEY `'us/worklist'`（listFilters/createFilter/setDefaultFilter/deleteFilter
  照登记页 L1908-1972 全套：apply/设默认/删除/保存当前条件）
- 壳：ConsolePage > chips 行 + 查询带 + 表卡 + ConsolePagination；空态「当日暂无诊断单」
  （对照 L2161-2163 手法）；refreshAll = pageOrders + statusCounts 并行
- 死输入/死按钮禁令（规格原文：never dead inputs / SHALL NOT render）

## 页测（`us-worklist-page.test.tsx`，seams 照 us-registration-page.test.tsx 头部）
- vi.mock('@/api/us-orders') 全模块 + '@/api/search-filters' + '@/api/dicts'；
  usOrderStatusLabels 在 dict-items 里——mock '@/utils/dict-items' 的相关导出或用
  importOriginal 保真其余导出（照 exam-item 的 partial mock 手法）
- 必测（对应 4 场景 + 3.3 清单）：
  1. 默认挂载=今日范围 + REGISTERED chip 激活 + 表格渲染 pageOrders 行（patient 两行格文本）
  2. chips 六状态渲染 + statusCounts 计数；点 诊断中 chip → pageOrders 以 status
     ['REGISTERED','IN_DIAGNOSIS'... IN?] 重查（断言 IN 集合内容）
  3. 点行内 诊断 → useNavigate mock 收到 /us/diagnosis?orderId=N
  4. 重置 → filters 清到默认（再次 pageOrders 载荷断言）
  5. 打印/解锁/呼叫/列设置 不出现（queryByLabelText/role 断言）
  6. 我的查询入口渲染（Popover 触发钮 aria-label）
- 记 RED 证据：先跑测试确认失败原因=模块不存在（3.1），再实现（3.2）转绿

## 纪律
- 不 commit（协调者按路径提交）；只允许新建 worklist 页 + 测试 + console-shell 增量动词
- L1：`cd lumen-web && pnpm build`（输出重定向文件，报 exit code）+ `pnpm test -- us-worklist-page`
- 停止条件：发现需要新 API/契约、登记页行为与本简报锚点不符、测试基建缺口 → BLOCKED 报告

## 报告
`openspec/sdd/reports/us-worklist-web-batch3-report.md`（≤80 行）：RED/GREEN、测试计数、
build exit、文件清单、偏离锚点的点（如有）
