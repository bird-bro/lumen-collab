# Tasks: report-partition-web

> Start ONLY after report-partition-sev is implemented and user-verified
> (backend-first dispatch rule). Build against the real API via `pnpm dev`.

## 1. Strategy switch column (登记设置 page)

- [ ] 1.1 api client: strategy list + upsert/delete endpoints (sev contract verbatim)
- [ ] 1.2 exam-slot page: 报告划分 column with the two-state switch (off = no row default; on = MERGE_ALL row), perm-gated, upsert-on / delete-off semantics (vitest: flip on, flip off, perm-hidden)
- [ ] 1.3 menu title 登记设置 renders from the sev menus migration — verify no local title override remains

## 2. Multi-instance workbench (US first)

- [ ] 2.1 api client: enter bundle shape + repId-pathed draft/submit/print + split/merge endpoints
- [ ] 2.2 workbench: K tabs from the enter bundle (labels = covered item names), active-tab writes (vitest: tab render, tab-scoped autosave)
- [ ] 2.3 submit/complete: per-tab submit, aggregated completion state, abandon guard (offered while no row 已出; disabled + verbatim refusal after) (vitest both branches)
- [ ] 2.4 pre-writing split/merge controls: header switch + merge selection dialog (全选), hide outside the window, refresh tab set on success (vitest merge/split/hide)
- [ ] 2.5 regression sweep of the touched workbench suites (autosave, sign strip, print tile, templates) with multi-item fixtures

## 3. Mirrors + verify

- [ ] 3.1 endo/radiology workbench mirrors via the shared components (byte-fidelity extraction discipline; no overnight drift)
- [ ] 3.2 `pnpm build` + affected vitest suites; verify against WHEN/THEN with the real backend running
