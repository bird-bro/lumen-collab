---
verify:
  change: us-birth-age-rules
  date: 2026-12-16
  overall: PASS
  stacks:
    backend:
      L1: SKIP
      L2: SKIP
      L3: SKIP
    lumen-web:
      L1: PASS
      L2: "4/4"
      L3: PASS
---

# Verification: us-birth-age-rules

## Stack results

| Stack | Layer | Status | Detail |
|:--|:--|:--|:--|
| backend | L1 build | SKIP | frontend-only change (commit c2c61cd touches lumen-web + openspec only) |
| backend | L3 tests | SKIP | frontend-only change |
| lumen-web | L1 build | PASS | `pnpm build`; exit=0; logs/build-lumen-web.log |
| lumen-web | L2 spec | 4/4 | all scenarios IMPLEMENTED (below) |
| lumen-web | L3 tests | PASS | `pnpm test`; exit=0; 44 files / 763 tests passed; logs/test-lumen-web.log |

## Scenario alignment (specs/web-us-station/spec.md delta — birth-age fill rules)

| Scenario | Status | Evidence |
|:--|:--|:--|
| Birth date and age convert both ways | IMPLEMENTED | registration/index.tsx:263-270 (`ageFieldsFromBirth`: `years < 14` keeps the 岁/月/天 detail, adults collapse to 岁 alone); tests us-registration-page.test.tsx:1070 (picker commit converts; empty picker quick-fills today−N years per :1094), :1097 (age edit re-pins the picker year, month/day preserved), :1012 (clearing the picker resets the derived fields) |
| Matched identity backfills birth date and age | IMPLEMENTED | registration/index.tsx:987-1000 (parseable non-future `identity.birthDate` backfills the picker + derived age fields); tests :1031 (backfill derives), :1052 (future/malformed archive date no-ops) |
| Create posts the birth date | IMPLEMENTED | registration/index.tsx:1372 (submit body carries `birthDate` as `YYYY-MM-DD`), :2776 (required rule 请选择出生日期); test :1140 (posts as `yyyy-MM-dd`; cleared picker trips the required rule) |
| Future birth dates are refused | IMPLEMENTED | registration/index.tsx:2780 (`disabledDate` = after today); test :1052 (future archive date no-ops the backfill) |

## Issues

None. Implementation landed in commit c2c61cd (2026-12-15); the suite was re-run fresh
for this credential.
