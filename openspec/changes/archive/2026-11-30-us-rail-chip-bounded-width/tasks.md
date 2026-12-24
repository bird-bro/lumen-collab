# Tasks — us-rail-chip-bounded-width

## 1. The bounds (TDD)

- [x] 1.1 Red: the page test family gains the rail-bounds scenarios — compact default
      (matches: false) renders `minWidth: 400px` + `maxWidth: 480px` on the
      `[data-rail-card]` container; a stubbed matching `(min-width: 1920px)` renders
      `maxWidth: 780px`; firing the stubbed media-query `change` listener flips the cap
      480↔780 without a remount; the floor stays 400 in all three
- [x] 1.2 Green: the four module constants (D1) + the ~10-line matchMedia hook (D2) +
      `data-rail-card` on the rail container (D3) + the two bound expressions on the
      compact branch only (D4)

## 2. Verify

- [x] 2.1 The affected page test file green (`pnpm test -- us-registration-page`); the
      full suite rides /opsx:verify
