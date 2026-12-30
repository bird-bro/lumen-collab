# Design

## Context

Isomorphic to tag-color-dict-driven (shipped 2026-12-30): the palette move proved the pattern — seed migration with deterministic ids + tag labels, live-dict validation seam, web options from `useDictItems`. The pathology domain differs in shape: TWO vocabularies (HP results vs the four screens' results) whose third value differs semantically (未测 vs 未查), and the web options live inside `pathology-dialog.tsx` (a `ThreeState` union + internal constants) rather than a page-level strip.

## Goals / Non-Goals

- Goals: runtime-extensible result vocabularies; zero data migration; one validation seam serving both catalogues; dialog options follow the dictionaries.
- Non-Goals: no LIS integration (results stay hand-picked until that远期 lands); no change to the nine-field ruling, backfill envelope, PDF archive, or operation-log behavior; no free-text results.

## Decisions

- **D1 — Two catalogues, not one.** HP (1039) and screens (1040) evolve independently — the third value differs (未测 vs 未查) and a future HP vocabulary change must not touch the screens. Catalogue ids 1039/1040 (live max 1038), details 1039xx/1040xx per the catalogue_id*1000+n convention.
- **D2 — One generic membership lookup.** A new `DictResultMapper.countLiveDictValue(caId, value)` (@Select JOIN, enable+deleted guards on both tables — the DictTagColorMapper pattern) serves both catalogues; `validateTokens` passes the catalogue id per field group (HP→1039, screens→1040). `DictTagColorMapper` stays untouched (never-modify; it is 1038-specific by design). Refusal message: 「取值必须来自结果字典」 per group label.
- **D3 — Labels seeded WITH the rows (V81 lesson).** The seed migration populates `tag` with the Chinese display label at insert time; no backfill migration ever needed. The web option label reads the `tag` column, falling back to the raw value.
- **D4 — Dialog options from dicts, types widened.** `ThreeState` widens to `string`; the dialog renders `useDictItems(HP_RESULT_DICT_ID)`/`useDictItems(SCREEN_RESULT_DICT_ID)` ordered rows; failure degrades to an empty option set (never invented values). `PATHOLOGY_DICT_IDS` anchors land in `dict-items.ts` (HP_RESULT_DICT_ID=1039, SCREEN_RESULT_DICT_ID=1040).

## Risks / Trade-offs

- Two catalogue rows for NEGATIVE/POSITIVE (one per catalogue) — deliberate duplication keeps the vocabularies independent.
- Admin-added values flow into stored records and reports — same governance stance as the palette (dict management is the administrator's responsibility; no code-level content policing).

## Migration Plan

1. sev: migration + `validateTokens` rewiring + pinned tests red-first, one batch.
2. web: dict anchors + dialog option wiring + tests, parallel-safe (legacy values stay valid throughout).
3. 3.1 integration by the PM against the restarted local stack.

## Open Questions

(none — model ruled by the user 2026-12-30, isomorphic to the shipped palette change)
