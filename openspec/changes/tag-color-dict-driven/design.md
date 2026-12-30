# Design

## Context

The palette is pinned in three places: `BodyMapConfigServiceImpl.requirePalette` (a `PALETTE` constant set), the web `LesionTagColor` union (`'BLUE' | 'GREEN' | 'AMBER'`) + `COLOR_TOKENS` map in `lesion-tag-picker.tsx`, and the body-map modal's three-swatch strip. Dict infrastructure is proven: `public.dict_catal`/`public.dict_detail` (V6 seed discipline, details anchor by catalogue, frontend `useDictItems` by deterministic catalogue id, dict items carry `remark`).

## Goals / Non-Goals

- Goals: runtime-extensible palette (EIS parity); zero migration for existing rows; theme-aware rendering; no red.
- Non-Goals: no per-department palettes; no color-picker UI (values come from the dict, not free hex); no change to snapshot/print pipelines (they consume the stored string); no dict row CRUD change (existing dict management suffices).

## Decisions

- **D1 — Dict values are stable enum-style keys, not hex.** `dict_detail.value = BLUE/GREEN/AMBER/CYAN/PURPLE/GOLD…`; the frontend maps value → theme token (`COLOR_TOKENS` extended: CYAN→`cyan`, PURPLE→`purple`, GOLD→`gold` — antd preset tokens, theme-aware like the legacy three). A hex-in-dict (EIS-literal) would freeze colors against the theme system.
- **D2 — Validation reads the live dict.** `requirePalette` checks membership against live `dict_detail` rows joined to the `tagColor` catalogue (deleted=0); refusal message: 「颜色必须来自标记颜色字典」. Unknown values fail exactly as today.
- **D3 — Seed follows V6 discipline.** One migration: `dict_catal` row (catalogue id 1038, name 标记颜色 — the id is the anchor since V12 dropped the code column, live max id was 1037) + six `dict_detail` rows 1038001-1038006 (catalogue_id*1000+n convention) for BLUE/蓝, GREEN/绿, AMBER/琥珀, CYAN/青, PURPLE/紫, GOLD/金 — explicit `public.` qualification, ON CONFLICT guards, setval tails, no red row.
- **D4 — Web reads by deterministic catalogue id.** `TAG_COLOR_DICT_ID` (= 1038) lands in `src/utils/dict-items.ts` next to `MODALITY_DICT_ID`; the modal strip switches from the `PALETTE` constant to `useDictItems(TAG_COLOR_DICT_ID)` ordered rows; `LesionTagColor` widens to `string`. Unknown/failed-dict renders one neutral swatch face (no invented colors); dict failure never blocks the form otherwise.

## Risks / Trade-offs

- Stale dict UI caches (`useDictItems` session batch) hide new rows until reload — same lifecycle as every dict in the app.
- The report dot renderer needs `COLOR_TOKENS` coverage for every seeded value; the neutral fallback keeps unseeded-but-valid values visible if admins add rows whose keys lack a token mapping.

## Migration Plan

1. sev: migration + `requirePalette` + pinned tests in one batch (SchemaTests/seed tests red-first against the new catalogue).
2. web: dict anchor + type widening + `COLOR_TOKENS` extension + palette strip switch, tests first.
3. Order: sev first (validation loosens only when the dict exists; the frontend keeps sending legacy values that stay valid either way) — actually both directions stay compatible throughout; parallel batches are safe.

## Open Questions

(none — dict-driven ruled by the user 2026-12-30; red exclusion carried over)
