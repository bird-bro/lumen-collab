<!--
  Archive credential for us-narrow-rail-date-range-web (single-stack web change,
  no delta specs — the Order List compact-state clause amended manually).
-->
---
verify:
  change: us-narrow-rail-date-range-web
  date: 2026-12-01
  overall: PASS
  stacks:
    web:
      L1: PASS
      L2: "manual-sync (no delta specs; Order List compact-state clause amended in place)"
      L3: PASS
---

# 验证结果: us-narrow-rail-date-range-web

> 生成时间: 2026-12-01 · 总体: **PASS**

## web

| 层级 | 状态 | 详情 |
|:---|:---|:---|
| L1 构建 | ✓ PASS | `pnpm build`（lumen-web/，tsc --noEmit + vite build）exit=0 |
| L2 规格对齐 | 已实现 | 弹层头部承载与宽列表同一登记时间对（同值同 handler + 预设组，弹层 231→300 过 280px 下限）；日历按有效区间高亮、选日清段回退单日；‹›整段平移；触发文本读有效区间（段 = MM-DD ~ MM-DD 紧凑形）；主 specs compact-state 条款已手工同步 |
| L3 测试 | ✓ PASS | `pnpm vitest run src/test/us-registration-page.test.tsx` exit=0；**115 tests / 0 failed**（新增 2 例：弹层对喂线 + 触发文本；下一日整段平移 / 日历选日重置） |
