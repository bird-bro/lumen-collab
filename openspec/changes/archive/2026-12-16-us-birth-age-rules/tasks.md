# Tasks: us-birth-age-rules

## 1. Page (lumen-web)
- [x] 1.1 `ageFieldsFromBirth`: gate 月/天 on `years < 14`
- [x] 1.2 Create-form `onValuesChange`: empty picker quick-fills `today − years`; set picker keeps the year-pin
- [x] 1.3 Birth-date field: `required` rule (`请选择出生日期`) + label asterisk
- [x] 1.4 Edit-form twin `onValuesChange` synced (stays inert)

## 2. Tests (lumen-web)
- [x] 2.1 Adult pick collapses to 岁 (月/天 empty) — picker commit + identity backfill cases
- [x] 2.2 Under-14 pick keeps 月/天 detail (new case)
- [x] 2.3 Quick-fill: entered 岁 + empty picker → `today − years` (new case)
- [x] 2.4 Submit posts the derived date after a reset-workbench refill; cleared picker refuses client-side with nothing posting

## 3. Verification
- [x] 3.1 `pnpm vitest run src/test/us-registration-page.test.tsx` — 123/123
- [x] 3.2 `pnpm vitest run src/test/us-rail-card-baseline.test.tsx` — 2/2
- [x] 3.3 `tsc --noEmit` clean
