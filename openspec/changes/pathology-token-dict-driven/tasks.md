# Tasks

## 1. sev — result dictionary seed + live validation

- [ ] 1.1 RED FIRST: pinned tests for the two result catalogues (1037 HP / 1036 screens converted to the 1038 grammar — token values + Chinese tag labels, ids/codes unchanged, re-run no-op; no 1039/1040 rows) and the `validateTokens` refusal cases (a new dict value accepted per catalogue, unknown refused with the dictionary-naming message, legacy values keep passing). Verify: affected test classes run red.
- [ ] 1.2 Add the conversion migration (`V<next>__pathology_result_dict.sql`: catalogue 1036/1037 rows converted to token values + Chinese tag labels, ids/codes unchanged, IS DISTINCT FROM guards, `public.` qualification) and rewire `validateTokens` through a generic dict-membership mapper. Verify: migration applies on the local test DB and re-runs as a row-count no-op; affected `lumen-endo` classes green.

## 2. web — dialog options from dictionaries

- [ ] 2.1 RED FIRST: pathology dialog test scenarios — HP and screen option sets render from the dict fixtures (the converted token values across two catalogues with `tag` labels), a new dict value renders and saves, dict-failure degrades to empty option sets. Verify: new scenarios red.
- [ ] 2.2 Implement: `HP_RESULT_DICT_ID=1037`/`SCREEN_RESULT_DICT_ID=1036` anchors in `src/utils/dict-items.ts`, `ThreeState` widens to `string`, the dialog option sets render `useDictItems` rows (labels from `tag`, fallback to value). Verify: 2.1 green, affected suites green, `pnpm build` passes.

## 3. Integration verification

- [ ] 3.1 Against the restarted local stack: the dialog shows the converted dictionary options (token values, Chinese labels); a pathology save with a NEW dict value passes; an admin-added dict row flows through without deploy. Verify: observed behavior matches the delta WHEN/THEN.
