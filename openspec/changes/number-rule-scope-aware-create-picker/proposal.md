# Proposal: number-rule-scope-aware-create-picker

## Why

Severe bug reported on `/system/number-rules` (2026-12-01): a rule family with one
active rule could not take a SECOND rule under a different 适用范围 - the create
drawer's 规则类型 option for that family rendered disabled the moment ANY active
rule existed, so per-modality number rules (the whole point of the V49 scope
feature) were unreachable from the UI. Only one scope per family could ever be
configured.

The backend was never wrong: the service guard keys `rule_type + modality`
(`activeRuleExists`, NULL-safe) and the V49 partial unique index is
`(rule_type, COALESCE(modality,'')) WHERE active = 1 AND deleted = 0` - a scoped
active rule coexists with the family global (design D2). The frontend create
picker predated scope-awareness and was never updated (`activeTypes` keyed on
`ruleType` alone).

## What Changes

- `lumen-web/src/pages/system/number-rule/index.tsx` - the create-picker guards
  key the family × scope PAIR instead of the family alone:
  - a family renders disabled only when EVERY scope (全局 + all dict-1024
    tokens) already holds an active rule;
  - a scope already held by the DRAFT family renders its option disabled
    (hint 该范围已有启用规则); the backend A0714 stays the hard guard;
  - openAdd preselects the first family with a free scope and that family's
    first FREE scope (全局 when available) - no doomed default pair;
  - switching family re-anchors the scope when the current one is taken by the
    new family.
- `lumen-web/src/test/number-rule-page.test.tsx` - rewritten default-pair test
  + 3 new guard tests (scoped-create regression, fully-blocked family,
  family-switch re-anchor); the two clean-fixture tests re-anchored to a
  fixture where the default family holds no rule.

## Scope

Frontend only (primary stack: lumen-web, 2 files). No backend change - the
guard/index already implement the pair semantics. No spec delta: the
web-system-console scenarios never pinned the picker-disable semantics; this
fix aligns the implementation with the archived number-rule-modality-scope
design D2. No API contract change.

## Impact

- No migration, no schema change, no contract change.
- Existing data untouched; dormant rules still don't participate in the guard
  (only active === 1 rows do).
- Verified: page suite 20/20, full lumen-web suite 612/612, pnpm build clean.
