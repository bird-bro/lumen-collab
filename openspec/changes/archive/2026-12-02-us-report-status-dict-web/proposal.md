# Proposal

## Why

`/us/worklist` renders the registration six-state vocabulary (dict 1031 登记单状态), but a
diagnostic surface's vocabulary is the REPORT lifecycle and must be per-modality dict-maintained
(user ruling 2026-12-02): the worklist switches to the new catalog 1032 「超声报告状态」
(EIS 四态 + 已取消), while the registration page keeps 1031 untouched.

## What Changes

- `src/utils/dict-items.ts`: add the report-status catalog bridges for 1032/1033/1034 with the
  NEW merged-chip shape (a chip owns a machine-token SET — 103201 待诊断 covers `REGISTERED` +
  `IN_EXAM`; every other chip is 1:1), plus the id-anchored resolvers (labels/colors per chip,
  token→chip index, fallbacks = the seed values).
- `src/pages/us/worklist/index.tsx`: the status chips row becomes the FIVE report chips
  (待诊断/诊断中/已诊断/已打印/已取消) resolved through catalog 1032 (labels + tag hues); the
  status IN-filter expands the active chips to their token union; the per-chip meter counts
  aggregate member-token counts (the `/orders/status-counts` per-token shape is unchanged); the
  row stripe/hue rides the 1032 tag; the default active chip is 待诊断 (still today's 登记时间
  range); the 已取消 hatch/dim grammar stays.
- The registration page (`us/registration`) is NOT touched — its 1031 bridge and six chips stay.
- No wire change, no backend call change (`pageOrders` / `statusCounts` same params).

## Capabilities

### New Capabilities

<!-- none -->

### Modified Capabilities

- `web-us-station`: the Worklist Page requirement's status vocabulary moves from catalog 1031
  (six order states) to catalog 1032 (five report states) with the merged-chip filter/meter
  mechanics — externally observable chip set, labels, colors, default filter and counts change.

## Impact

- `lumen-web/src/utils/dict-items.ts` (bridge + resolvers)
- `lumen-web/src/pages/us/worklist/index.tsx` (chips, filter expansion, counts aggregation,
  hue resolution, default filter)
- Tests: `src/test/dict-items.test.ts`, `src/test/us-worklist-page.test.ts` (rewire);
  `src/test/us-registration-page.test.ts` must stay green untouched.
- The seed side is `us-report-status-dict-sev` (system ledger V59; the catalogs must exist for
  the wire, the seed values are the fallbacks — coordination:
  `openspec/coordination/us-report-status-dict.md`).
