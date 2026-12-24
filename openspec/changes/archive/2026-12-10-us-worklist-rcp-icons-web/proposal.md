# Proposal: US worklist ops icons → RCP glyphs + name/modality type scale

## Why

User review 2026-12-07: the /us/worklist ops column's antd lookalike glyphs read worse than the RCP diagnose list's custom medical iconfont, and the page's icon scale is small. The RCP glyphs are the stated authority ("rcp项目中的icon就很好"), and the list's 姓名/检查类型 sizes need adjusting (18px / 26px rulings, same day).

## What Changes

- The worklist ops row's four medical verbs swap to the RCP iconfont glyphs ported VERBATIM into `src/components/ops-icons.tsx`: 诊断=`report` (病历板+听诊器), 影像=`chakanyingxiang` (肺形影像框), 申请单=`dayin` (打印机+单据), 下载影像=`xiazai` (云+下箭头). `ConsoleAction` supplies color ink only (sizes baked in the components). Second-pass ruling (same day): the row rides a UNIFORM 22px, the row gap widens 4 → 10 (the 更多 popover's stacked pair rides the same 10px), and the ops column widens 120 → 140.
- `更多` keeps the antd ellipsis (RCP's own 更多 trigger is the element `More` dots) at the uniform 22px with the DEFAULT text ink (verb-blue read faint — user ruling), via the new `ConsoleAction` `iconStyle` passthrough.
- The worklist table's patient cell name rides 18px/500 (was 20px) and 检查类型 rides 26px/600 (was 20px), primary hue @ 30% alpha unchanged.

## Capabilities

### Modified Capabilities
- `web-us-station`: § Worklist Page — the ops-column glyph grammar and the list's type scale (name/modality sizes) re-ruled.

## Impact

- `lumen-web/src/components/ops-icons.tsx` (+4 verbatim ports, RCP `rcp_web/src/assets/js/iconfont.js`)
- `lumen-web/src/pages/system/console-shell.tsx` (ACTION_ICONS verbs `report`/`image`/`applyForm`/`download` swap components — all four verbs are worklist-exclusive, zero cross-page blast radius)
- `lumen-web/src/pages/us/worklist/index.tsx` (comment only + the two font sizes)
- `lumen-web/src/test/us-worklist-page.test.tsx` (glyph probes `.anticon-file-text` → `.rcp-glyph-*`; modality size 20px → 26px)

Single-stack: web. No API contract change, no backend files.
