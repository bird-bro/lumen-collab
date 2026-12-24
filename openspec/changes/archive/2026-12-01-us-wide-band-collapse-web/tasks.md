# Tasks: us-wide-band-collapse-web

- [x] 1. Tests first (red)
  - [x] 1.1 Rewrite the 2026-11-30 always-visible test (`the wide row renders ALL
        conditions always visible…`) to the fold ruling: default row-1 six fields +
        `更多条件` toggle present + row-2 fields absent; expand → all 14 in the fixed
        order (order assertion kept); collapse → second layer hidden again.
  - [x] 1.2 Open the extras first in the interactions riding second-layer fields
        (wide conditions compose / saved-search report-apply persist / 来源 multi-select /
        three new range pairs / 报告医生·申请医生·申请科室 / 重置 / meter parity) and in
        the placeholder-inventory scan. (6 pre-toggled + the meter test — 7 call sites)
- [x] 2. Implement (green)
  - [x] 2.1 Wide query zone → two-layer band: contiguous row-1 slice (检查时间 →
        患者姓名) + buttons + meta cluster with the restored icon-chip toggle; row 2 =
        来源 → 申请科室 behind `{extrasOpen && …}`.
  - [x] 2.2 Compact datenav 上一日/下一日 + popover 跳转月 glyph buttons →
        `LeftOutlined`/`RightOutlined` (datenav pair 16px); add the two imports.
  - [x] 2.3 Follow-up ask 2026-12-01 (uniform widths → aligned wrap): the band becomes
        ONE auto-fill grid, label pinned 4em, controls fill the cell, all layers share
        the grid. Intermediate span-2 design superseded by 2.4.
  - [x] 2.4 Final form — the RCP plus-search pattern (user ask 2026-12-01: no blank
        area under 查询/重置; the RCP layout praised as reference): fields AND the
        action cell share ONE auto-fill grid (`minmax(380px, 1fr)` — every cell
        ≥ 380px so the ranges clear the 280px floor at any viewport, span-2 retired;
        1920 = 4 fields/row, controls ≈ 378px).
  - [x] 2.5 Final ruling batch (user ask 2026-12-01): the shared date defaults the
        登记时间 pair (the day query IS create-time — page query, meter parity, and
        the datenav per-day badges all flipped; the 检查时间 anchor rides EMPTY with
        its presets, parked in the extras); the 13-field order = 登记时间/检查室/
        检查号/患者姓名/就诊卡号/患者来源 | 检查时间/检查项目/报告医生/报告时间/
        申请科室/申请医生/申请时间 (影像号 left the band per the user's list; 来源
        relabeled 患者来源); the default view = the first six + the action cell.
        Tests: helpers/anchors re-anchored to 检查号条件, the compose/meter/重置
        cases flip their time expectations, the day-badge mock keys createTime.
  - [x] 2.6 User ask 2026-12-01: the 登记时间 pair carries the SAME 今天/昨天/近7天/
        近30天 preset group (the preset click rides the armed panel — ghost-panel
        pairing handled by clicking before the second panel exists). The narrow
        rail shares the composed query (already create-time default-today) and the
        antd locale is globally zhCN (App.tsx) — both confirmed, no code change.
  - [x] 2.7 User asks 2026-12-01: dayjs zh-cn registers in main.tsx (the picker
        month panel rendered English months — antd locale alone does not cover the
        dayjs-rendered names); the 列设置 popover drops the clist-note hint line
        (test flipped to absence) and reads larger (column rows 16px uniform per the
        follow-up ruling, captions 12→13, width 232→248).
- [x] 3. Verify
  - [x] 3.1 `pnpm test` page file green (113/113); `pnpm build` (tsc) green.
  - [x] 3.2 User visual confirm (received 2026-12-01, multi-round live feedback) →
        archive `--skip-specs` + manual Order List prose sync (划线留史).
