# Proposal

## Why

The pathology backfill vocabularies (HP results and the four infection screens) are hard-coded twice — `HP_TOKENS`/`SCREEN_TOKENS` sets in `PathologyServiceImpl.validateToken` and `ThreeState` unions in the web pathology dialog — while the sibling tag-color palette just moved to dictionary governance (tag-color-dict-driven, 2026-12-30 user ruling). The user rules the same model here: result vocabularies live in dictionaries, operators extend them at runtime through dict management, no release.

## What Changes

- sev: one migration converting the EXISTING V78 result catalogues to the 1038 grammar — catalogue 1037 (幽门螺杆菌定性, HP: value → NEGATIVE/POSITIVE/NOT_TESTED, tag → 阴性/阳性/未测) and catalogue 1036 (感染筛查定性, screens: value → NEGATIVE/POSITIVE/NOT_CHECKED, tag → 阴性/阳性/未查), ids/codes unchanged (1036001-03 / 1037001-03), IS DISTINCT FROM guards, re-run no-op. No new catalogues are seeded (1039/1040 abandoned).
- sev: `validateToken` validates against the LIVE dictionary values of the matching catalogue (HP → 1037, screens → 1036; a generic dict-membership lookup) instead of the hard-coded sets; refusal message names the dictionary. Existing stored values (NEGATIVE/POSITIVE/NOT_TESTED/NOT_CHECKED) remain valid — zero data migration.
- web: the pathology dialog's HP and four-screen option sets render from the two dictionaries (labels from the `tag` column) instead of the internal `ThreeState` unions; the stored-token contract and field set (the 12-25 nine-field ruling) are untouched.

## Capabilities

### New Capabilities

(none)

### Modified Capabilities

- `endo-pathology`: the Pathology Record Shape requirement's value domain moves from closed code sets to the live values of the existing V78 result catalogues (1037 HP / 1036 screens, converted to the 1038 value+tag grammar); a seed-conversion requirement is added; the edit-envelope/backfill/PDF requirements are untouched.

## Impact

- **sev** `lumen-endo`: one Flyway migration (dict conversion, `public.dict_detail` updates), `PathologyServiceImpl.validateToken` rewired through a small dict-membership mapper, pinned test updates in the same batch.
- **web** `lumen-web`: `src/components/station/report/pathology-dialog.tsx` (option sets from dicts, types widened), `src/utils/dict-items.ts` (two catalogue-id anchors), test updates.
- **No change**: `exam_report_pathology` schema, the nine pathology fields, endpoints/perms, backfill/PDF archive behavior, tag-color dict 1038.
