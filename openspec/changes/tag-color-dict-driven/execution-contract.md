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

- **Change name**: tag-color-dict-driven
- **Problem to solve**: The lesion-tag palette is hard-coded to three values across backend validation, client type, and UI — it moves to a seeded 标记颜色 dictionary (EIS model) so operators extend colors at runtime, with the legacy three values kept valid and no red.
- **In scope**: dict seed migration (catalogue `tagColor` + six rows, deterministic ids, V6 discipline, no red); `requirePalette` switched to live dict membership; web `TAG_COLOR_DICT_ID` anchor + `LesionTagColor` widening + `COLOR_TOKENS` extension (CYAN/PURPLE/GOLD + neutral fallback) + dict-driven swatch strip; pinned tests updated in the same batches.
- **Out of scope**: report snapshot/print pipelines (consume the stored string); `exam_body_lesion_tag` schema; perms/endpoints; dict-management CRUD; per-department palettes; free-hex color pickers.

## Approved Behavior

<!-- AI: review and confirm these verification scenarios -->
- `specs/exam-setting/spec.md`
5:### Requirement: Body Base-Map and Lesion Tag Config
19:#### Scenario: One live base map per body
24:#### Scenario: Tag palette is restricted to three colors
33:#### Scenario: Tag palette is the live dictionary values
40:#### Scenario: Tag names are unique per body
47:### Requirement: Tag Color Dictionary Seed
58:#### Scenario: Seed applies to a fresh database and re-runs as a no-op
65:#### Scenario: Extending the palette at runtime
- `specs/web-system-console/spec.md`
5:### Requirement: Lesion Tag Editor with Coordinate Picking
19:#### Scenario: The swatch strip renders the dictionary palette
26:#### Scenario: Palette offers no red
31:#### Scenario: Click sets the tag coordinate


## Design Constraints

- **Architecture/Decisions**:
- **D1 — Dict values are stable enum-style keys, not hex.** `dict_detail.value = BLUE/GREEN/AMBER/CYAN/PURPLE/GOLD…`; the frontend maps value → theme token (`COLOR_TOKENS` extended: CYAN→`cyan`, PURPLE→`purple`, GOLD→`gold` — antd preset tokens, theme-aware like the legacy three). A hex-in-dict (EIS-literal) would freeze colors against the theme system.
- **D2 — Validation reads the live dict.** `requirePalette` checks membership against live `dict_detail` rows joined to the `tagColor` catalogue (deleted=0); refusal message: 「颜色必须来自标记颜色字典」. Unknown values fail exactly as today.
- **D3 — Seed follows V6 discipline.** One migration: `dict_catal` row (code `tagColor`, deterministic id continuing the catalogue id range) + six `dict_detail` rows (BLUE/蓝, GREEN/绿, AMBER/琥珀, CYAN/青, PURPLE/紫, GOLD/金) with deterministic detail ids, explicit `public.` qualification, ON CONFLICT guards, setval tails, no red row.
- **D4 — Web reads by deterministic catalogue id.** `TAG_COLOR_DICT_ID` lands in `src/utils/dict-items.ts` next to `MODALITY_DICT_ID`; the modal strip switches from the `PALETTE` constant to `useDictItems(TAG_COLOR_DICT_ID)` ordered rows; `LesionTagColor` widens to `string`. Unknown/failed-dict renders one neutral swatch face (no invented colors); dict failure never blocks the form otherwise.
- **Technical constraints**: contract change is value-domain only (paths/fields untouched); zero data migration (legacy three = seed rows); dict tables live in `public.` (V6 precedent); JDK 11 + reactor builds; test-source fixes ride in the same batch.

## Task Batches

<!-- AI: review task batching; adjust goals/inputs/outputs per batch -->
5:- [ ] 1.1 RED FIRST: update the pinned seed/schema tests for the new `tagColor` catalogue (deterministic ids, six detail rows, no red, re-run no-op) and the `requirePalette` refusal cases (new dict value accepted, unknown refused with the dictionary-naming message). Verify: affected test classes run red.
6:- [ ] 1.2 Add the seed migration (`public.dict_catal` code `tagColor` + six `dict_detail` rows — BLUE/蓝, GREEN/绿, AMBER/琥珀, CYAN/青, PURPLE/紫, GOLD/金 — deterministic ids, ON CONFLICT guards, `public.` qualification, setval tails) and switch `requirePalette` to live dict membership. Verify: migration applies on the local test DB and re-runs as a row-count no-op; affected `lumen-system` classes green.
10:- [ ] 2.1 RED FIRST: body-map page test gains scenarios — the swatch strip renders the dict palette (fixture: dict-items mock with the six values), a new dict value's swatch selects and saves, no red swatch, dict-failure neutral face. Verify: new scenarios red.
11:- [ ] 2.2 Implement: `TAG_COLOR_DICT_ID` anchor in `src/utils/dict-items.ts`, `LesionTagColor` widens to `string`, `COLOR_TOKENS` gains CYAN/PURPLE/GOLD + neutral fallback, the modal palette strip renders from `useDictItems(TAG_COLOR_DICT_ID)` keeping the offset-ring swatch. Verify: 2.1 scenarios green, affected suites green, `pnpm build` passes.
15:- [ ] 3.1 Against the local stack: tag editor shows six swatches; create a tag with 青; add a dict row via dict management and confirm it appears without deploy. Verify: observed behavior matches both delta specs' WHEN/THEN.

## Test Obligations

<!-- AI: identify behaviors requiring failing-test-first from scenarios above -->
- **Behaviors requiring failing-test-first**: 1.1 seed/palette pinned tests (red before the migration lands); 2.1 dict-driven swatch strip scenarios (red before 2.2).
- **Required edge cases**: unknown color refused naming the dictionary; legacy three values keep passing; seed re-runs as row-count no-op; no red row ever seeded; dict-load failure degrades to the neutral swatch face.
- **Regression-sensitive areas**: existing BodyMapConfig tests (BLUE/GREEN/AMBER writes), report-side `tagColor` consumers (sketch dots, TagDot), dict-items infra used by other pages.

## Execution Mode

- **Mode**: `SDD`
- **Selection rationale**: 5 tasks across two modules (sev migration/validation + web palette strip) — outside the Inline/Batch Inline envelope; backend-first dispatch per the PM pattern, 3.1 integration check by the PM.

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
