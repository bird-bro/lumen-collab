# Tasks: number-rule-scope-aware-create-picker

## 1. Tests first (red)

- [x] 1.1 Rewrite the default-pair create test: default family stays selectable
      with a live global rule; scope preselects its first free scope (DR)
- [x] 1.2 Add the scoped-create regression test: 全局 option disabled for the
      draft family, CT pick rides `modality: 'CT'` alongside the family global
- [x] 1.3 Add the fully-blocked-family test: disabled type option only when
      every scope holds an active rule (title hint on the option)
- [x] 1.4 Add the family-switch re-anchor test; re-anchor the two clean-fixture
      tests to a fixture whose default family holds no rule

## 2. Implementation (green)

- [x] 2.1 Pair-keyed guards in `pages/system/number-rule/index.tsx`:
      `activeScopeKeys` / `scopeTakenFor` / `firstFreeScope`; type option
      disabled only when every scope is taken; draft-family-keyed scope options
- [x] 2.2 openAdd free-scope default + ruleType onChange re-anchor

## 3. Verify

- [x] 3.1 Page suite 20/20 (red run first: 4 failed as expected)
- [x] 3.2 Full lumen-web suite 612/612, `pnpm build` clean
