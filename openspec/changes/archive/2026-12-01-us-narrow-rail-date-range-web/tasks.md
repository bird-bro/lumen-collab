# Tasks: us-narrow-rail-date-range-web

- [x] 1. Tests: the datenav popover hosts the same 登记时间 pair (commit feeds the wire,
      trigger reads the range); 下一日 slides an active range whole; a calendar pick resets
      to the single day.
- [x] 2. Implement: the range picker (+ preset group) in the popover head (popover 300px,
      one value/handler with the wide pair); the range-aware calendar highlight; the pick
      resets the explicit pair; the whole-range ‹ › slide; the effective-window trigger text.
- [x] 3. Verify: `pnpm vitest run src/test/us-registration-page.test.tsx` 115/115 green;
      `pnpm build` green.
- [x] 4. Spec sync (Order List compact-state clause, manual) → user confirm → archive
      `--skip-specs`.
