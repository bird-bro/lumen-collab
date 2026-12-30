# Proposal

## Why

The lesion-tag palette is hard-coded to three values (`PALETTE` set in `BodyMapConfigServiceImpl.requirePalette`, the `BLUE|GREEN|AMBER` union in the web client, and a three-swatch UI). EIS's tag config drives the same concept from a dictionary (`useDictList([dictMap.tagColor])`) — operators extend the palette at runtime by adding dict rows, no release needed. The user ruled for the EIS model (2026-12-30).

## What Changes

- sev: seed the 标记颜色 dictionary (catalogue id 1038 in `public.dict_catal` + `dict_detail` rows 1038001+, deterministic ids, ON CONFLICT-guarded, V6 discipline — ids are the anchor since V12 dropped the code column) — starts with the three legacy values plus 青/紫/金 three new ones; NO red (red stays reserved for clinical alarm semantics; red inclusion would be a governed dict-management decision, not a code change).
- sev: `requirePalette` validates `tagColor` against the LIVE dict values (query `dict_detail` by catalogue 1038) instead of the hard-coded set; refusal message names the dictionary. Existing BLUE/GREEN/AMBER rows stay valid unchanged — zero data migration.
- web: the tag-color swatch strip renders from the dictionary (`useDictItems(TAG_COLOR_DICT_ID)`); selection stays the EIS offset-ring swatch; `LesionTagColor` widens from the three-value union to `string` (value domain = the dict), with the legacy three values keeping their theme tokens and unknown/failed-dict cases degrading to a neutral ink.
- The report-side dot rendering (`tagColor` helper consumers) keeps working for all dict values: `COLOR_TOKENS` gains the new entries; any value outside the map renders a neutral fallback dot.

## Capabilities

### New Capabilities

(none)

### Modified Capabilities

- `exam-setting`: the palette governance changes — `setting:bodymap:*` write validation reads the live 标记颜色 dictionary instead of the fixed three-value set; a dict seed migration introduces the `tagColor` catalogue; the API contract (paths/fields) is unchanged.
- `web-system-console`: the Lesion Tag Editor's color picker renders the dictionary palette (EIS swatch grammar, offset-ring selection) instead of the fixed three buttons; the no-red rule becomes a seeded-content guarantee.

## Impact

- **sev** `lumen-system`: one Flyway migration (dict seed, `public.dict_catal`/`public.dict_detail`), `BodyMapConfigServiceImpl.requirePalette` (dict-backed check), pinned schema/menu test updates in the same batch.
- **web** `lumen-web`: `src/api/setting-bodymap.ts` (`LesionTagColor` widening), `src/utils/dict-items.ts` (TAG_COLOR_DICT_ID anchor), `src/components/station/report/lesion-tag-picker.tsx` (`COLOR_TOKENS` extension + fallback), the body-map modal palette strip (dict-driven swatches), test updates.
- **No change**: report snapshot/print pipeline (colors ride the stored string), `exam_body_lesion_tag` schema, perms, endpoints.
