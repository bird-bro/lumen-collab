# Batch 2 Report — us-order-query-extend-2 (frontend tasks 2.1–2.3)

## RESULT

DONE

## WHAT CHANGED

- `lumen-web/src/api/us-orders.ts` — `UsOrderPageQuery` retypes `roomId`/`patientSource` to the IN-set
  arrays and adds the nine new string keys (`createTimeStart/End`, `reportDoc`, `reportTimeStart/End`,
  `hisApplyTimeStart/End`, `hisApplyDoctor`, `hisApplyDept`); interface doc-comment now states the
  multi-select comma-join semantics and the `hisApply*` naming note. `serializeOrderQuery` joins the
  arrays comma-style exactly like `status` (empty array drops the key), gained the nine text keys
  (trim + drop blanks), and is now exported (additive) as the test seam.
- `lumen-web/src/pages/us/registration/index.tsx` — `WorkbenchFilters` carries arrays + the new keys;
  band grows to the fixed 14-field order (检查室/来源 `mode="multiple"` committing arrays; 登记时间/
  报告时间/申请时间 `RangePicker` width 280 allowClear NO default, full-day bounds via a shared
  `onFilterRangeChange` factory — the 检查时间 `onApplyRangeChange` handler untouched byte-identical;
  报告医生/申请医生/申请科室 plain `Input` 180 no-placeholder); reset extends to `[]` + `''`;
  `load`/`loadCounts` compose all keys (meter parity structural); saved searches normalize legacy
  scalars through the shared `applySavedQuery` helper (apply + mount default), and `saveCurrentSearch`
  persists arrays natively (`roomId` added to `SAVED_FILTER_KEYS`).
- `lumen-web/src/test/us-registration-page.test.tsx` — fixed-order test grown to 14 labels; new tests:
  检查室 two-room array, 来源 two-source array + meter parity, three new pickers default EMPTY +
  登记时间 full-day bounds, report/apply text params + meter parity, reset arrays/new keys, saved-search
  legacy scalar normalization; serializer wire-shape unit describe (`vi.importActual`); `commitRange`
  generalized with an optional aria-label param (existing call sites unchanged).

## TESTS

- `pnpm exec tsc --noEmit` — exit 0, 0 errors (`/tmp/us-batch2-tsc.log`)
- `pnpm exec vitest run src/test/us-registration-page.test.tsx` — exit 0, 109 passed / 0 failed
  (`/tmp/us-batch2-green.log`)

## TDD EVIDENCE

RED first (`/tmp/us-batch2-red.log`): 9 failed / 100 passed, every failure the expected reason —
`Unable to find a label with the text of: 登记时间条件 / 报告医生条件` (fields absent),
`expected 2 to deeply equal [1, 2]` / `expected '住院' to deeply equal ['门诊','住院']` /
`expected undefined to deeply equal [2]` (scalar vs array), `TypeError: real.serializeOrderQuery is not
a function` (seam not yet exported). GREEN after implementation: 109/109.

## COMMIT

`9360d00` — feat(us-web): widen the workbench query band to the full 14-field fixed order
(3 files, path-scoped; unrelated dirty files untouched)

## NOTES / DEVIATIONS

- Brief count slip: "the eight new keys" — the listed family is NINE string keys (backend DTO
  `RegistrationOrderPageQuery` confirms 9); all nine added to the interface and the serializer texts.
- `serializeOrderQuery` exported (additive, no signature change) to let the wire-shape edge case
  ("empty array = no filter key on the wire") be pinned directly — the page describes mock the whole
  module, so the unit assert rides `vi.importActual`.
- Beyond the literal brief (coherence, flagged): the mount-time default auto-apply also normalizes via
  the same `applySavedQuery` helper — otherwise a newly saved DEFAULT search carrying arrays would
  silently drop them on reload; and `roomId` joined `SAVED_FILTER_KEYS` so "new saves persist arrays
  natively" is real. The helper preserves the two existing semantics exactly (non-empty merge on mount,
  full-replace on explicit apply; `status` never rides saved searches).
- Landed chrome preserved: 18px token labels, no placeholder hints on inputs (selects keep 全部),
  single always-visible flex-wrap row, presets only on the anchor, no new hex literals.
- The report pair rides the params as plain filters (no frontend special-casing) per the brief.

## REVIEW-FIX (coordinator verdict PASS-WITH-NOTES — one BLOCKER + one MINOR + two test gaps)

Commit `77c8ad8` — fix(us-web): ride the rail keyword on the wire and persist the report/apply saved keys
(3 files, path-scoped follow-up; 9360d00 NOT amended).

1. BLOCKER keyword dead filter — `serializeOrderQuery` gained `['keyword', query.keyword]` (rides
   trimmed, blanks drop; absent/blank drops the key). RED: `expected undefined to be 'US2600'`;
   GREEN via the new serializer unit test.
2. MINOR saved text keys — `reportDoc`/`hisApplyDoctor`/`hisApplyDept` joined `SAVED_FILTER_KEYS`
   (the four range pairs stay excluded per the applyTime* precedent, per ruling). RED:
   `expected undefined to be '王医'` on the created query body; the 保存当前条件 test now pins all three.
3. Test gap no-placeholder scan — the band's inputs are scanned; skip family = the two multi-select
   comboboxes (the allowed informative 全部) + the four pickers' inner inputs (antd locale
   开始日期/结束日期 defaults — informative, never label duplicates; stripping them would regress the
   byte-identical-pinned anchor picker). The scan asserts EXACTLY the eight text inputs so the
   skip list cannot silently swallow a future text field.
4. Test gap mount-branch normalization — a saved DEFAULT with `roomId: [1,2]` + legacy scalar
   `patientSource: '门诊'` auto-applies on mount with both arrays in the page query.

TDD evidence: RED run `/tmp/us-batch2-review-red.log` — 2 failed / 111 passed, the two failures are
fixes 1 and 2 quoted above; fixes 3 and 4 are gap-closing pins born green against the current code
(that is their purpose — no code change belongs to them), with the scan's count=8 assertion proving
it is not vacuous. GREEN: `tsc --noEmit` exit 0 (0 errors), `vitest run
src/test/us-registration-page.test.tsx` exit 0 — 113 passed / 0 failed
(`/tmp/us-batch2-review-tsc.log`, `/tmp/us-batch2-review-green.log`).
