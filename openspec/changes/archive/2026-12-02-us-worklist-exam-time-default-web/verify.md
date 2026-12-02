<!--
  Archive credential for us-worklist-exam-time-default-web (single-stack web
  change; the delta specs sync through the ordinary `openspec archive` path —
  both MODIFIED requirements carry the full scenario superset, checked
  programmatically: Order List 14/14, Worklist Page 5/5).
-->
---
verify:
  change: us-worklist-exam-time-default-web
  date: 2026-12-02
  overall: PASS
  stacks:
    web:
      L1: PASS
      L2: PASS (delta specs validated; scenario superset 14/14 + 5/5)
      L3: PASS
---

# 验证结果: us-worklist-exam-time-default-web

> 生成时间: 2026-12-02 · 总体: **PASS**

## web

| 层级 | 状态 | 详情 |
|:---|:---|:---|
| L1 构建 | ✓ PASS | `pnpm build`（lumen-web/）exit=0（chunk >500kB 警告为既有基线，与本变更无关） |
| L2 规格对齐 | ✓ PASS | delta 校验通过（`openspec validate`）；MODIFIED 超集程序化核对 Order List 14/14、Worklist Page 5/5。裁决逐组落地：①诊断页默认翻转为 检查时间 今日全天界（defaultFilters 翻转 + 重置同键恢复；COALESCE(booking_time, create_time) 锚点不变）；②带内 lead 换位（检查时间首格持默认可清空=不过滤，登记时间降位 extras 头默认空）；③extras 序同步登记带相对序 + 二轮裁决时间打头重排（登记时间 · 检查项目 · 报告时间 · 报告医生 · 申请时间 · 申请医生 · 申请科室，worklist-only 尾置退役，两页同调）；④登记页 报告时间/申请时间 补齐 今天/昨天/近7天/近30天 预设组（默认仍空）；⑤worklist 四对 RangePicker 全员预设组（live-idiom 镜像）；⑥onApplyRangeChange/applyRangeValue 退役并入参数化 onFilterRangeChange；⑦窄卡时间带降为卡片末行（检查时间+检查室移到号码行下方，状态 chip 保持带右缘=卡片右下角；首行/项目/号码间距链不变）；⑧compact 头行 nowrap（不加窄轨宽度：工作台切换圆钮永不离行，日期选择器 280 定宽改可收缩 `width 280 + minWidth 0` 让位；wide 头行保持 wrap）；⑨自动刷新簇 `flex:none + nowrap`（registration 两态 + worklist 镜像——CJK 文本 min-content 仅单字，挤压下会丑断「自动刷/新」，簇永不收缩后该断行不可能发生，让位全归选择器/chips）；⑩急标识回归号码行右缘（marginLeft auto，头行留修改登记单独占）；样式测量测试按用户裁决删除（toggle-nowrap 测试、两页 order-walk、急样式 pin、自动刷新簇 pin），回归 135/135 |
| L3 测试 | ✓ PASS | 两目标套件 RED→GREEN 两轮：①默认翻转轮（3 个新/翻转断言先红）②顺序重排列（登记 order-walk 翻转 + worklist 新增跨层 order-walk，先红）。全量基线 **38 files / 642 tests, 0 failed**（含 hex-scan 守卫）；二轮后全量出现 2 次瞬时红（menus-page → room-page，均与本变更无关、单跑即绿、红点逐轮漂移）= 并行会话 mid-edit 实录（memory「并行会话共写工作区」既有模式），本变更覆盖面全绿 |

## 备注

- 既有红修复（非本变更引入，HEAD 已然红）：hex-scan 捕获登记页/worklist 页 `SOURCE_TAG_HUE` 内联 hex——按 hex discipline 把 2026-12-01 拍板的低饱和冷调三色迁入 `src/theme/tokens.ts`（`sourceTagHues`，唯一 sanctioned hex 家），登记页色值逐字节保留；worklist 镜像顺手落 `sourceTagHues`（其 #ffa05c/#60aba9 为 2026-12-01 已否决的 RCP 旧色板，live-idiom 同步遗漏，测试探针同步改钉 sage #7aa393）。
- 登记页查当天语义未动（create_time 默认仍属登记台）；本变更仅诊断面翻锚。
