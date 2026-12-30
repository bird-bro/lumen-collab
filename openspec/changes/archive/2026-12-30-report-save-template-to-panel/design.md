# Design: report-save-template-to-panel

## Decisions
- **Placement — Segmented-row right end, not the search-input suffix**: the search field
  already carries `allowClear`; a second suffix icon crowds the small size and reads as a
  search action. Beside 公共/个人 the star visually answers "save into which library".
  (User confirmed 2026-12-30.)
- **Gating reuses `readOnly`**: the panel already receives `readOnly={!editable}` — the
  bench tile's `!editable` disabled state maps 1:1, no new prop threading.
- **New optional prop `onSaveAsTemplate?: () => void`**: the panel renders the star only
  when the callback is provided (keeps the component standalone-usable); the parent passes
  the existing `openSaveTemplate` — modal, prefill, and personal-folder fetch untouched.
- **Layout**: wrap the Segmented in a flex row, `Segmented block` keeps full width via
  `flex: 1`; the star is a `type="text" size="small"` Button (~28px). Segmented labels are
  short, so no visual squeeze.
- **Icon continuity**: `StarOutlined` — the glyph the bench tile used.
- **Test seams**: the right aside is not gated by `railDocked`, so the panel renders in
  tests at the default jsdom width; the three existing 另存模板 assertions retarget the
  panel entry (`另存为模板`) and the narrow-viewport ordering chain drops its tail link.

## Verification
- `pnpm test -- src/test/us-report-page.test.tsx` (targeted) → full `pnpm test` at verify.
- No backend surface touched — no API-side checks.
