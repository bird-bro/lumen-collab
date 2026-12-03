# Tasks

## 1. The list rides the station grammar
- [x] 1.1 `src/pages/system/patients/index.tsx`: swap `ConsoleTable` for the `pt-otable` mirror (sticky header / hover fill / fixed widths / clipping card), fold 姓名/性别/年龄 into the two-line pinned patient cell with the 6px stripe, number/stamp families at default font, the RCP status pill, the sticky-right ops cell (refresh glyph preserved), the plain empty row.
- [x] 1.2 `src/test/patient-archive-page.test.tsx`: flip the mono probe to the station probes (patient cell / stripe / pill hue / number family / fill-mode card); PROVISIONAL fixture row covers the amber pill.

## 2. The review follow-ups (2026-12-03 user review defects)
- [x] 2.1 Gender rides dict 1004 (web): the page fetches the dict and resolves the L2 word (未知 fallback for null/0/unmapped); the drawer radio rides the dict codes (100401/100402/100403); the stale `GENDER_WORDS` + the api type's "0/1/2" claim retire; the test mocks the dict seam + rides code fixtures.
- [x] 2.2 `patient:archive:update` becomes grantable (sev): V61 seeds the 修正档案 F node under the 患者档案 page + the role-1 auto-grant (the V15 idiom, content-anchored); `PatientArchiveButtonPermSeedTests` proves node+grant+replay-no-op (RED → GREEN).
- [x] 2.3 The drawer joins the house rulings (user ruling 2026-12-03 与其他抽屉页统一): vertical Form instance, footer save button, the facts strip pinned to the 2026-11-24 bottom slot with the save refusal above it, the outbox hint deleted.
- [x] 2.4 The second-pass rulings (2026-12-03): the row stripe OFF (one hue carries no data); 没有数据不要显示 as a standing project rule (blank cells, no em-dash, no 未知 filler); 出生日期 rides its own column, 证件号/联系电话 retire.

## 3. Verify
- [x] 3.1 Web: page suite 7/7; full regression 656/656 (exit 0); `tsc --noEmit` clean. Sev: `PatientArchive*SeedTests` green (V60 + V61, exit 0).
- [x] 3.2 User visual confirm (re-login for the button perm) → archive: hand-sync `web-patient-archive` § Patient Archive Page prose AND `patient-archive` § Patient Archive Menu Seed (the no-F sentence), path-isolated commit.
