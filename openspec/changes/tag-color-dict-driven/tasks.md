# Tasks

## 1. sev — dictionary seed + live validation

- [x] 1.1 RED FIRST: update the pinned seed/schema tests for the new `tagColor` catalogue (deterministic ids, six detail rows, no red, re-run no-op) and the `requirePalette` refusal cases (new dict value accepted, unknown refused with the dictionary-naming message). Verify: affected test classes run red.
- [x] 1.2 Add the seed migration (`public.dict_catal` catalogue id 1038 + `dict_detail` rows 1038001-1038006 — BLUE/蓝, GREEN/绿, AMBER/琥珀, CYAN/青, PURPLE/紫, GOLD/金 — deterministic ids, ON CONFLICT guards, `public.` qualification, setval tails) and switch `requirePalette` to live dict membership. Verify: migration applies on the local test DB and re-runs as a row-count no-op; affected `lumen-system` classes green.

## 2. web — dictionary-driven swatches

- [x] 2.1 RED FIRST: body-map page test gains scenarios — the swatch strip renders the dict palette (fixture: dict-items mock with the six values), a new dict value's swatch selects and saves, no red swatch, dict-failure neutral face. Verify: new scenarios red.
- [x] 2.2 Implement: `TAG_COLOR_DICT_ID` anchor in `src/utils/dict-items.ts`, `LesionTagColor` widens to `string`, `COLOR_TOKENS` gains CYAN/PURPLE/GOLD + neutral fallback, the modal palette strip renders from `useDictItems(TAG_COLOR_DICT_ID)` keeping the offset-ring swatch. Verify: 2.1 scenarios green, affected suites green, `pnpm build` passes.

## 3. Integration verification

- [x] 3.1 Against the local stack: tag editor shows six swatches; create a tag with 青; add a dict row via dict management and confirm it appears without deploy. Verify: observed behavior matches both delta specs' WHEN/THEN.
