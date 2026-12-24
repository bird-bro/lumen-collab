<!--
  Archive credential for us-wide-band-collapse-web (single-stack web change,
  no delta specs — the archive runs --skip-specs and the main-spec prose was
  amended manually with strikethrough-history comments per the house precedent).
-->
---
verify:
  change: us-wide-band-collapse-web
  date: 2026-12-01
  overall: PASS
  stacks:
    web:
      L1: PASS
      L2: "manual-sync (no delta specs; web-us-station Order List prose + scenario amended in place)"
      L3: PASS
---

# 验证结果: us-wide-band-collapse-web

> 生成时间: 2026-12-01 · 总体: **PASS**

## web

| 层级 | 状态 | 详情 |
|:---|:---|:---|
| L1 构建 | ✓ PASS | `pnpm build`（lumen-web/，tsc --noEmit + vite build）exit=0 |
| L2 规格对齐 | 已实现 | proposal 裁决逐组落地：①折叠恢复 + RCP plus-search 栅格（`minmax(380px, 1fr)` 等宽 ≥380px 格、动作格随流无侧栏空白、span-2 退役）；②13 字段序（登记时间领首、影像号出带、来源→患者来源、默认视图 = 前 6 + 动作格）；③查当天 = 登记时间（页面查询/仪表 parity/日历每日徽标三处翻转，锚点默认空预设保留）；④‹›字形钮 → `LeftOutlined`/`RightOutlined`；⑤列设置弹层删提示行 + 列名 16px；⑥dayjs zh-cn 全局注册（月面板中文）。主 specs 手工同步已完成（Order List 正文 + 场景重写 + 图标条款扩展，划线留史） |
| L3 测试 | ✓ PASS | `pnpm vitest run src/test/us-registration-page.test.tsx` exit=0；**113 tests / 0 failed**（折叠/展开固定顺序、默认构成与缺席族、登记时间默认+预设、重置翻转、meter parity、日历徽标 createTime 键、列设置断言全部对齐新裁决） |

## 备注

- 用户视觉确认 2026-12-01（当日多轮现场反馈驱动：等宽栅格 → RCP 模式 → 登记时间领首/查当天翻转 → 字号/图标/提示行微调）。
- dayjs zh-cn 注册随本变更落入 `main.tsx`（antd locale 不覆盖 dayjs 月名，先例入记忆）。
