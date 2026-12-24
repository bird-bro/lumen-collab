# Proposal: us-birth-age-rules

> Per-stack lightweight change (lumen-web only). Amends the landed
> `us-registration-birthdate-web` conversion pair on the US registration form.

## Why
The conversion pair fills 岁/月/天 for every age and refuses to derive a birth
date from an empty picker. Registration reality: adults only need the 岁, and an
operator who knows only the age ("45岁") has no quick path to a birth date —
the no-op (design D2 of the landed change) forces them to invent a date by
hand. User ruling 2026-12-15: granularity collapses at 14, and an entered 岁
always derives the picker.

## What Changes
- Birth-date → age fill: under-14s keep the exact 岁/月/天 detail; adults
  (≥14 岁) collapse to the 岁 alone (月/天 left empty).
- 岁 → picker: a SET picker keeps the landed year-pin (month/day preserved);
  an EMPTY picker quick-fills the full birth date as today minus the entered
  years (supersedes the D2 empty-picker no-op).
- 出生日期 becomes required (`请选择出生日期`), alongside the already-required
  年龄. Note the derived coupling: a cleared picker wipes its derived age (the
  existing shadow reset), so the birth-date rule is the safety net behind the
  age rule.
- The edit drawer's inert year-pin twin syncs to the new logic (stays inert —
  the identity block is locked).

## Affected Stacks
- single-stack: lumen-web. No API contract change — the create body still
  posts `birthDate` as `yyyy-MM-dd` (now always set through the UI paths).

## Depends-On
- none - standalone (reads consistently with `jackson-date-unify`, which fixes
  the backend date wire format; no wire shape touched here)

## Scope
- In scope: `lumen-web/src/pages/us/registration/index.tsx`
  (`ageFieldsFromBirth`, both `onValuesChange` handlers, birth-date field rule);
  `lumen-web/src/test/us-registration-page.test.tsx`.
- Out of scope: patient archive page age semantics, backend age derivation,
  the edit drawer's locked projection.

## Capabilities

### New Capabilities

### Modified Capabilities
- `web-us-station`: "Birth Date Field" requirement — age granularity rule,
  empty-picker quick-fill, required birth date.

## Impact
- `lumen-web/src/pages/us/registration/index.tsx`: `ageFieldsFromBirth`,
  create-form + edit-form `onValuesChange`, birth-date `Form.Item` rule.
- Tests: `lumen-web/src/test/us-registration-page.test.tsx` — adult/child fill
  expectations, quick-fill case, submit-body derived date, refusal path.
