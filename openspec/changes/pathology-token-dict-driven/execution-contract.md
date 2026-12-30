# Execution Contract

> Auto-generated compact bridge from planning artifacts.
> Do not duplicate full proposal/spec/design/tasks content here; cite source paths and line refs.
> Review AI-marked sections before applying. guard.sh checks contract existence + freshness.

## Source Map

- Proposal: `proposal.md`
- Specs: `specs/*/spec.md`
- Design: `design.md`
- Tasks: `tasks.md`

## Intent Lock

- **Change name**: pathology-token-dict-driven
- **Problem to solve**: The pathology result vocabularies (HP + four screens) move to dictionary governance by CONVERTING the existing V78 catalogues (1036 screens / 1037 HP) to the 1038 value+tag grammar — live-dict validation, dialog options from dicts, zero data migration, no new catalogues.
The pathology backfill vocabularies (HP results and the four infection screens) are hard-coded twice — `HP_TOKENS`/`SCREEN_TOKENS` sets in `PathologyServiceImpl.validateToken` and `ThreeState` unions in the web pathology dialog — while the sibling tag-color palette just moved to dictionary governance (tag-color-dict-driven, 2026-12-30 user ruling). The user rules the same model here: result vocabularies live in dictionaries, operators extend them at runtime through dict management, no release.

<!-- AI: summarize the above into 1-2 sentences -->
- **In scope**: conversion migration (1036/1037 rows → token values + Chinese tag labels, ids/codes unchanged, IS DISTINCT FROM guards; DELETE any 1039/1040 residue); generic dict-membership mapper + `validateTokens` rewiring (HP→1037, screens→1036); web anchors (1037/1036), `ThreeState` widening, dialog options from dictionaries; pinned tests red-first in the same batches.
- **Out of scope**: `exam_report_pathology` schema; the nine-field ruling; backfill envelope/PDF archive/operation-log behavior; endpoints/perms; LIS integration; tag-color dict 1038; free-text results.

## Approved Behavior

<!-- AI: review and confirm these verification scenarios -->
- `specs/endo-pathology/spec.md`
5:### Requirement: Pathology Record Shape
20:#### Scenario: A report without a pathology record reads empty
26:#### Scenario: First save creates the single row
32:#### Scenario: Result tokens validate against the live dictionaries
40:#### Scenario: The pathology dialog options follow the dictionaries
49:### Requirement: Pathology Result Dictionary Conversion
60:#### Scenario: Conversion applies to a migrated database and re-runs as a no-op
66:#### Scenario: Extending a result vocabulary at runtime


## Design Constraints

- **Architecture/Decisions**:
- **D1 — Reuse the V78 catalogues, not new ones.** 1036 (感染筛查定性) / 1037 (幽门螺杆菌定性) already govern exactly these vocabularies (V78, user-ratified EIS-dict seeding) — the pivot (user ruling 2026-12-30) converts them to the 1038 value+tag grammar INSTEAD of seeding parallel 1039/1040 catalogues. HP anchors 1037, screens anchor 1036: the third value differs (未测 vs 未查) and the vocabularies stay independent. Ids/codes unchanged (1036001-03 / 1037001-03).
- **D2 — One generic membership lookup.** A new `DictResultMapper.countLiveDictValue(caId, value)` (@Select JOIN, enable+deleted guards on both tables — the DictTagColorMapper pattern) serves both catalogues; `validateTokens` passes the catalogue id per field group (HP→1037, screens→1036). `DictTagColorMapper` stays untouched (never-modify; it is 1038-specific by design). Refusal message: 「取值必须来自结果字典」 per group label.
- **D3 — Labels ride the conversion (V81 lesson).** The conversion migration sets `tag` in the SAME statement as `value` (IS DISTINCT FROM guards keep the replay a no-op); no backfill migration ever needed. The web option label reads the `tag` column, falling back to the raw value.
- **D4 — Dialog options from dicts, types widened.** `ThreeState` widens to `string`; the dialog renders `useDictItems(HP_RESULT_DICT_ID)`/`useDictItems(SCREEN_RESULT_DICT_ID)` ordered rows; failure degrades to an empty option set (never invented values). `PATHOLOGY_DICT_IDS` anchors land in `dict-items.ts` (HP_RESULT_DICT_ID=1037, SCREEN_RESULT_DICT_ID=1036).
- **Technical constraints**: value-domain contract change only; converted rows keep V78 ids/codes; labels ride the conversion statement (V81 lesson); dict rows in `public.`; JDK 11 + reactor builds; test-source fixes in the same batch.

## Task Batches

<!-- AI: review task batching; adjust goals/inputs/outputs per batch -->
5:- [ ] 1.1 RED FIRST: pinned tests for the two result catalogues (1037 HP / 1036 screens converted to the 1038 grammar — token values + Chinese tag labels, ids/codes unchanged, re-run no-op; no 1039/1040 rows) and the `validateTokens` refusal cases (a new dict value accepted per catalogue, unknown refused with the dictionary-naming message, legacy values keep passing). Verify: affected test classes run red.
6:- [ ] 1.2 Add the conversion migration (`V<next>__pathology_result_dict.sql`: catalogue 1036/1037 rows converted to token values + Chinese tag labels, ids/codes unchanged, IS DISTINCT FROM guards, `public.` qualification) and rewire `validateTokens` through a generic dict-membership mapper. Verify: migration applies on the local test DB and re-runs as a row-count no-op; affected `lumen-endo` classes green.
10:- [ ] 2.1 RED FIRST: pathology dialog test scenarios — HP and screen option sets render from the dict fixtures (the converted token values across two catalogues with `tag` labels), a new dict value renders and saves, dict-failure degrades to empty option sets. Verify: new scenarios red.
11:- [ ] 2.2 Implement: `HP_RESULT_DICT_ID=1037`/`SCREEN_RESULT_DICT_ID=1036` anchors in `src/utils/dict-items.ts`, `ThreeState` widens to `string`, the dialog option sets render `useDictItems` rows (labels from `tag`, fallback to value). Verify: 2.1 green, affected suites green, `pnpm build` passes.
15:- [ ] 3.1 Against the restarted local stack: the dialog shows the converted dictionary options (token values, Chinese labels); a pathology save with a NEW dict value passes; an admin-added dict row flows through without deploy. Verify: observed behavior matches the delta WHEN/THEN.

## Test Obligations

<!-- AI: identify behaviors requiring failing-test-first from scenarios above -->
- **Behaviors requiring failing-test-first**: 1.1 conversion/validation pinned tests (red before the migration); 2.1 dialog dict-option scenarios (red before 2.2).
- **Required edge cases**: unknown value refused naming the dictionary; legacy values keep passing; conversion re-runs no-op; tag labels present after conversion; dict failure degrades to empty option sets.
- **Regression-sensitive areas**: existing PathologyService tests (legacy token writes), the backfill transaction, report-side rendering of stored tokens.

## Execution Mode

- **Mode**: `SDD`
- **Selection rationale**: 5 tasks across two modules (sev conversion/validation + web dialog wiring) — outside the Inline/Batch Inline envelope; backend-first dispatch per the PM pattern, 3.1 by the PM.

## Verification Dimensions

| Dimension | Status | Findings |
|:--|:--|:--|
| Completeness | Pending | - |
| Correctness | Pending | - |
| Coherence | Pending | - |

**Overall**: Pending

## Review Gates

- **Mandatory review points**: 
- **Blocking categories**: 

## Escalation Rules

- **When to rewind to proposing**: new scope appears; key design assumption wrong; interfaces change materially
- **When NOT to continue**: contract intent lock no longer matches proposal scope
