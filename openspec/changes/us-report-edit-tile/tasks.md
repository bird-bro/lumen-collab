# Tasks: us-report-edit-tile

- [x] 1. Tests first (red)
  - [x] 1.1 `src/test/us-report-page.test.tsx` amend test: pin the location — the
        信息修改 button is a descendant of `.bench-top` while unsigned (the old pedit
        was absent when unsigned) and opens the same dialog on click
        (red at `editBtn.closest('.bench-top')` null).
- [x] 2. Implement (green)
  - [x] 2.1 `src/pages/us/report/index.tsx`: the bench-top third tilegrp gains the
        信息修改 tile after 申请单 (`editable ? 'tile' : 'tile off'` + disabled,
        2026-12-10 dim ruling); the pedit button + its CSS retire; the paper-status
        chip anchors right 10px.
- [x] 3. Verify
  - [x] 3.1 Page test file green (36/36); `pnpm build` green.
- [ ] 4. User visual confirm → archive (spec prose hand-amended per proposal).
