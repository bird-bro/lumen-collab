# Proposal

## Why

The pathology backfill vocabularies (HP results and the four infection screens) are hard-coded twice — `HP_TOKENS`/`SCREEN_TOKENS` sets in `PathologyServiceImpl.validateToken` and `ThreeState` unions in the web pathology dialog — while the sibling tag-color palette just moved to dictionary governance (tag-color-dict-driven, 2026-12-30 user ruling). The user rules the same model here: result vocabularies live in dictionaries, operators extend them at runtime through dict management, no release.

## What Changes

- sev: seed TWO result catalogues in one migration — `dict_catal` id 1039 (logical code `hp-result`, name HP结果: NEGATIVE/阴性, POSITIVE/阳性, NOT_TESTED/未测) and id 1040 (logical code `screen-result`, name 筛查结果: NEGATIVE/阴性, POSITIVE/阳性, NOT_CHECKED/未查) — deterministic ids, detail ids per the catalogue_id*1000+n convention, tag display labels seeded WITH the rows (the V81 lesson), ON CONFLICT guards, setval tails.
- sev: `validateToken` validates against the LIVE dictionary values of the matching catalogue (a generic dict-membership lookup) instead of the hard-coded sets; refusal message names the dictionary. Existing stored values (NEGATIVE/POSITIVE/NOT_TESTED/NOT_CHECKED) remain valid — zero data migration.
- web: the pathology dialog's HP and four-screen option sets render from the two dictionaries (labels from the `tag` column) instead of the internal `ThreeState` unions; the stored-token contract and field set (the 12-25 nine-field ruling) are untouched.

## Capabilities

### New Capabilities

(none)

### Modified Capabilities

- `endo-pathology`: the Pathology Record Shape requirement's value domain moves from closed code sets to the live values of the two seeded result dictionaries; a seed requirement is added; the edit-envelope/backfill/PDF requirements are untouched.

## Impact

- **sev** `lumen-endo`: one Flyway migration (dict seed, `public.dict_catal`/`public.dict_detail`), `PathologyServiceImpl.validateToken` rewired through a small dict-membership mapper, pinned test updates in the same batch.
- **web** `lumen-web`: `src/components/station/report/pathology-dialog.tsx` (option sets from dicts, types widened), `src/utils/dict-items.ts` (two catalogue-id anchors), test updates.
- **No change**: `exam_report_pathology` schema, the nine pathology fields, endpoints/perms, backfill/PDF archive behavior, tag-color dict 1038.
