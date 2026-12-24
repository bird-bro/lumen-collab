# Design — us-rail-chip-bounded-width

## Context

The rail head renders six status chips (`schipStyle`: 16px label, 14px check glyph, 6px
gaps, `0 10px` padding, 1px border, 13px monospace count) inside the rail head's 10px
side padding. Measured geometry per chip: ~104px (1-digit count) to ~120px (3-digit).
Usable row width = rail width − 22 (head padding 20 + card border 2).

- Six chips on ONE line: 6×120 + 5×6 + 22 ≈ 768 → **cap 780** (margin for font metrics).
- Three per row: 3×120 + 2×6 + 22 ≈ 392 → **floor 400** (the 340 floor is below it — today
  the rail can shrink into a 2+2+2 wrap).
- The legacy 480 cap wraps the chips 4+2 on big screens — the over-stretch driver.

## Goals / Non-Goals

**Goals:**
- The compact rail's two bounds derive from the chips' wrap behavior (user ruling
  2026-11-30), with the wide cap gated at the confirmed ≥1920px viewport threshold.
- The cap tracks the viewport LIVE (window dragged across monitors).

**Non-Goals:**
- No bench/fgrid changes (the Field grid's viewport breakpoints stay as-is).
- No chip style/size changes; no container-query machinery; the wide-list state untouched.
- No persistence (the cap is derived per render from the media query, nothing stored).

## Decisions

- **D1 — Bounds as module constants**: `RAIL_MIN_WIDTH = 400`, `RAIL_MAX_WIDTH_WIDE = 780`,
  `RAIL_MAX_WIDTH_DEFAULT = 480`, `RAIL_WIDE_MEDIA_QUERY = '(min-width: 1920px)'` at module
  scope next to the other page constants — the tests stub matchMedia against the same
  exported string, no magic literals.
- **D2 — antd `Grid.useBreakpoint` rejected**: its tiers stop at xxl=1600 — at a 1600px
  viewport the bench would keep only ~600px for three columns (~195px each), too narrow.
  The confirmed threshold is 1920, so the page carries a ~10-line `useState` + `useEffect`
  matchMedia hook (initializer reads `.matches`; the effect subscribes `change` and
  re-renders on flips). The setup.ts stub defines `window.matchMedia` writable, so tests
  override it per case; the default stub (`matches: false`) covers every existing test.
- **D3 — `data-rail-card` test anchor**: jsdom has no layout, so the honest check is the
  inline style itself; the rail container gains `data-rail-card` (the `data-status-hue` /
  `data-col` precedent) and the tests read `style.minWidth`/`style.maxWidth` off it.
- **D4 — Wide mode precedence unchanged**: the wide-list ternaries win (`minWidth: 0`,
  `maxWidth: undefined`); the new values ride ONLY the compact branch of each expression.

## Risks / Trade-offs

- **Dict-configured longer status labels** (>3 chars) widen the chips past 780 and would
  wrap on big screens — accepted: the house labels are 3 chars; revisit only if a
  deployment renames the 1031 vocabulary.
- **A 1920px screen gives the bench ~900px** (sider + paddings + rail 780) → ~300px per
  form column — usable but snug; the user confirmed the threshold with this trade visible.
