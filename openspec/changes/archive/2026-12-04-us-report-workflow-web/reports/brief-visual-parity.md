# Brief: 报告工作台视觉对齐重做（task 3.3/5.1 视觉返工 — 用户浏览器反馈）

You are rewriting `src/pages/us/report/index.tsx` to match the approved
prototype `docs/prototypes/us-diagnosis-workbench.html` **exactly** — the
current implementation is a functional skeleton whose layout/styles diverge
from the prototype (user browser feedback 2026-12-04: "和UI原型完全不一致
包括布局图标样式"). The LOGIC (state, effects, api calls, autosave) is DONE
and CORRECT — you are re-skinning the JSX/styles only, preserving every
behavior contract.

## Read first (authoritative sources)

1. `docs/prototypes/us-diagnosis-workbench.html` — the visual truth. Extract
   the CSS rules verbatim from its `<style>` block (the file is
   self-contained; every value you need is there):
   - `.workbench` / `.wb-card` (the 4-column container: gap 4, height calc,
     min-height 680)
   - `.rail` (400px) + `.rail-head` + `.datenav` + `.mini-refresh` +
     `.rail-chips` + `.schip` + `.rail-search` + `.room-sel` + `.rail-cards` +
     `.ocard` family + `.rail-foot`
   - `.bench` + `.bench-top` + `.tilegrp` + `.tile` (+variants warn/danger/
     off/on-primary/crit) + `.autosave` + `.bench-body` + `.paper` +
     `.pstrip` + `.paper-status` + `.paper-watermark` + `.sec-cap` +
     `.pimgs`/`.pimg` + `.m-para`/`.m-para-name`/`.m-row`/`.m-cell`/`.m-num`
     family + `.op-box`(+.big) + `.sign-strip` + `.mini-sel` + `.echo-txt`
   - `.side` + `.side-block`(.tpl/.img) + `.side-head` + `.stabs` + `.hbtn` +
     `.tree-search` + `.tree`/`.tgrp`/`.tleaf` + `.tpl-foot` + `.igrid-wrap` +
     `.igsub` + `.igrid`/`.ithumb`(.pinned)/`.ino`/`.iun`/`.iun2` +
     `.img-foot`
   - `.side-list` + `.side-item` + `.spop` family + `.hitem`/`.hck`/`.slog`
   - `@media (max-width: 1280px)` block
2. Current implementation: `src/pages/us/report/index.tsx` — KEEP the logic
   (state hooks, effects, api calls, autosave scheduling, the enter flow,
   queue load). REPLACE the JSX structure and inline styles with prototype
   classes.
3. Existing shared components to KEEP using: `QueueOrderCard` (the left rail
   cards), `QueueRail` primitives (QuickSearchInput/AutoRefreshSwitch/
   CardListContainer), `ImagePanel`, `TemplatePanel`, `HistorySideRail`,
   `CaptureFloatWindow`. Their internal styles are already prototype-faithful
   — do NOT rewrite them; only re-skin index.tsx.

## How to port prototype CSS into the React page

- The prototype is a single-file static page with CSS custom properties
  (`--card`, `--line`, `--ink`, `--primary`, ...). In the React page, map
  them to AntD tokens: `--card`→`token.colorBgContainer`, `--line`→
  `token.colorBorderSecondary`, `--line-strong`→`token.colorBorder`,
  `--ink`→`token.colorText`, `--ink-2`→`token.colorTextSecondary`,
  `--ink-3`→`token.colorTextTertiary`, `--primary`→`token.colorPrimary`,
  `--primary-weak`→`token.colorPrimaryBg`, `--primary-line`→
  `token.colorPrimaryBorder`, `--primary-deep`→`token.colorPrimaryBgHover`,
  `--green`→`token.colorSuccess`, `--green-weak`→`token.colorSuccessBg`,
  `--orange`→`token.colorWarning`, `--orange-weak`→`token.colorWarningBg`,
  `--danger`→`token.colorError`, `--danger-weak`→`token.colorErrorBg`,
  `--paper-echo`→`token.colorFillQuaternary`, `--gray-weak`→
  `token.colorFillQuaternary`, `--radius`→8, `--shadow`→token.boxShadowTertiary,
  `--mono`→`'SF Mono', Menlo, Consolas, monospace`.
- Since the page uses ~60 CSS classes, create ONE page-level `<style>` block
  (the page already injects one for `.us-ocard:hover`) that defines the
  us-report classes with token-interpolated values — the registration page's
  established pattern. Do NOT use inline styles for the structural blocks
  (the prototype's classes carry hover states, pseudo-elements like
  `.sec-cap::before` "▎" and `.mini-switch::after` that inline styles
  cannot express).
- Keep the hex-scan discipline: NO raw hex outside the theme module — the
  two exceptions in the prototype (`background: #0a1120` for image thumbs
  and `#fcfcf9` for op-box) map to `token.colorBgSpotlight`-adjacent dark
  tokens; `#fbfcfe`/`#eef1f7`/`#cdebd8` map to FillQuaternary/colorBorder/
  colorSuccessBg family. If a prototype value has no token equivalent, use
  the closest token — never a raw hex.

## Structural re-skin (index.tsx JSX)

1. **The page root** replaces the shell `<section>` with:
   ```
   <div className="us-report-page">   (page bg token.colorFillQuaternary family, padding)
     <style>{...all page classes...}</style>
     <div className="workbench">
       <aside className="rail wb-card">…queue…</aside>
       <main className="bench wb-card">
         <div className="bench-top">…tiles + autosave…</div>
         <div className="bench-body"><div className="paper">…</div></div>
       </main>
       <aside className="side wb-card">…TemplatePanel + ImagePanel…</aside>
       <HistorySideRail />  (className="side-list wb-card" — update its root to match)
     </div>
   </div>
   ```
2. **bench-top tiles** (66×52, icon-top/text-bottom): 退出(warn, exit glyph) |
   保存草稿 / 完成报告(on-primary) / 打印(off) / 放弃(danger) | 危急值(crit) /
   申请单 / 存为模板 — group into .tilegrp cards exactly as the prototype; the
   autosave pill rides the bar's right end. Wire the EXISTING onClick
   handlers (navigate exit, submit, abandon, save, critical toggle).
3. **paper**: `.pstrip` (three rows + watermark + status chip + pedit edit
   button) → `.sec-cap 报告贴图` + `.pimgs` (pasted images with grip/number/
   unpin) → measure `.m-para` paragraphs (keep InputNumber but restyle to the
   prototype's `.m-num` wrapper: 116×29 box, mono input, hover-reveal
   steppers, unit suffix) → `.sec-cap 影像学所见` + `.op-box big` (textarea)
   → `.sec-cap 影像学意见` + `.op-box` → `.sign-strip` (记录医生 mini-sel /
   诊断医生 echo / 诊断时间 echo).
4. **side**: `.side-block.tpl` wraps TemplatePanel (keep the component; its
   internals already match the prototype tree idiom) + `.side-block.img`
   wraps ImagePanel + a `.img-foot` caption.
5. **HistorySideRail**: change its root `<nav>` to `className="side-list
   wb-card"` and its popover layer to the prototype's `.spop`/.spop-head/
   .spop-body/.spop-foot + `.hitem`/`.hck` structure (rewrite the rail
   internals to prototype classes; the logic stays).
6. **QueueOrderCard/QueueRail**: leave untouched (already prototype-faithful
   — the byte baseline proves it).

## Test updates (src/test/us-report-page.test.tsx)

- The existing 19 tests' LOGIC assertions keep passing (roles/labels/
  texts unchanged — only classNames change). Update ONLY:
  - the over-range assertion: `.us-over-range` now rides the `.m-num`
    wrapper div (the prototype's class), same structure
  - the findings/impression height assertions if they read inline styles —
    the min-height moves to the page class (`.op-box.big`)
  - any aria-label you must NOT change (they are the spec contract)
- Run the full 4-suite regression after.

## Acceptance

- [ ] The page's rendered DOM class names match the prototype's structure
      (workbench/rail/bench/paper/side/side-list hierarchy)
- [ ] All 19 us-report-page tests green (only className-scoped updates)
- [ ] All 4 us suites + tsc clean + pnpm build green
- [ ] Hex-scan: zero new hex literals outside the theme module
- [ ] The user's three complaints resolved: full-screen workbench layout,
      no ant-modal-content confirm dialog (the imperative Modal.confirm
      stays — it IS the prototype idiom), prototype-consistent icons/styles
- [ ] Report: what you re-skinned, what tokens you mapped, any deviation

## Deliverables

- Commit: `fix(web): the report workbench visual parity with the prototype (user feedback)`
- Report: append to `openspec/changes/us-report-workflow-web/reports/` a
  `visual-parity-report.md` (what moved where, token map table, deviations)
