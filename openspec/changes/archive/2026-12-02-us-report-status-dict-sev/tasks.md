# Tasks

## 1. Seed migration

- [x] 1.1 Write `lumen-system/src/main/resources/db/migration/V59__report_status_dict.sql`:
      three `dict_catal` rows (1032 超声报告状态 / 1033 内镜报告状态 / 1034 放射报告状态, sort 99,
      enable 1, ruling remarks) + 21 `dict_detail` rows per the coordination bridge tables
      (ids catalId*1000+seq, codes catalId*100+seq, tags, sort), `ON CONFLICT (id) DO NOTHING`
      + the two setval tails (the V52/V55 file shape; explicit system-ledger header comment)

## 2. Seed test (TDD)

- [x] 2.1 Add a new additive test class (the `AuthDictItemsLookupTests` 1031 shape — never
      modify the existing class) asserting through `ITEMS_BY_ID_URL` for caId 1032/1033/1034:
      detail count, code sequence (103201…/103301…/103401…), value labels, tag tokens, sort
      order (red first — catalogs absent before the migration; green after)
- [x] 2.2 Run the lumen-system suite (explicit JDK 11 per the lumen-sev build rules) — exit 0

## 3. Verification

- [x] 3.1 Verify the shared test DB ledger: V59 applied exactly once, no dirty state, and the
      1031 rows untouched (the registration labels must not move)
