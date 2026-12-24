# Design: us-worklist-rcp-icons-web

## D1 — Glyph source: verbatim RCP iconfont ports

The 4 glyphs extract byte-verbatim from RCP `rcp_web/src/assets/js/iconfont.js` (`report`/`chakanyingxiang`/`dayin`/`xiazai` symbols) into `src/components/ops-icons.tsx` — the established reference-glyph port home (OPS/RCP/EIS sidebar + rail glyphs live there, same OpsSvg idiom: `width/height 1em`, `fill="currentColor"`, aria-hidden). No brand fills present in these four symbols (verified at extraction). This overrides the antd-first icon ruling for these verbs by explicit user decision 2026-12-07 (the ruling's remix escape hatch was offered and declined — the user wants the RCP drawings themselves, not lookalikes).

## D2 — Scope: ops column only

User pick: the 5-icon ops row (4 swapped + 更多). Query band / column settings chrome stays on the antd idiom.

## D3 — Sizes baked in the components, uniform 22px

The components bake `fontSize: 22` as their style default (merged before the caller's style). Second-pass ruling 2026-12-07: the RCP op row's 24/26 mix re-ruled to a UNIFORM 22px, with the row gap widened 4 → 10 and the ops column widened 120 → 140 to hold three 22px buttons. `ConsoleAction` needs NO size plumbing for these — its `style` merge supplies color ink only, and the four verbs are worklist-exclusive so no other surface changes appearance.

## D4 — 更多 keeps the antd ellipsis at the row's uniform ink

RCP's 更多 trigger is element-plus `More` (three dots) — visually the antd `EllipsisOutlined`; porting it adds nothing. The trigger rides the row's uniform 22px and the SHARED verb-blue ink (final ruling 2026-12-07, three passes: verb-blue → standalone black → re-inked to the siblings' blue — the user rejected the black as isolated). Delivered via the additive `ConsoleAction` `iconStyle` passthrough (size-only here, merged over the ink). Tooltip/aria chrome untouched.

## D5 — Non-1024 viewBoxes ride verbatim

`dayin` = `0 0 1066 1024`, `xiazai` = `0 0 1026 1024` — the components pass `viewBox` explicitly (OpsSvg spreads props last, so the override wins), matching RCP's own square-viewport rendering exactly.

## D6 — Glyph test probes = `.rcp-glyph-*` classes

The tests asserted antd glyphs via library-provided `.anticon-*` classes; the ports get the equivalent stable hook (className per component). Weight/size/color assertions stay on inline style reads.

## D7 — Type scale is worklist-only this round

姓名 18px + 检查类型 26px are user rulings for THIS page (user picked 仅诊断页 over the mirror sync). The registration wide table keeps 20px name / 20px modality tag; the mirror diff stays a known, ruled deviation until the user says otherwise.
