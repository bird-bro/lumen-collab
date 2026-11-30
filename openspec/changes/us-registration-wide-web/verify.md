<!--
  Written by the verify step. This is the archive credential. Archive parses `overall`.
  Do not hand-edit; re-run verify to refresh. Keep it compact: no raw logs or source excerpts.
-->
---
verify:
  change: us-registration-wide-web
  date: 2026-11-30
  overall: PASS
  stacks:
    lumen-web:
      L1: PASS
      L2: "11/11"
      L3: PASS
    backend:
      L1: SKIP
      L2: "-"
      L3: SKIP
---

# Verification: us-registration-wide-web

Overall: **PASS**

## Stack Summary

| Stack | L1 Build | L2 Spec | L3 Tests | Log |
|:--|:--|:--|:--|:--|
| lumen-web | PASS | 11/11 | PASS | logs/build-lumen-web.log · logs/test-lumen-web.log |
| backend | SKIP | - | SKIP | backend contract covered by us-order-query-extend's own verify.md (PASS) |

L1: `pnpm build` exit=0 (tsc + vite, 2.07s). L3: `pnpm test` (the configured suite — the
pnpm passthrough runs ALL files) exit=0, **36 files / 575 tests passed**; the D+1 floor
month-end landmine stayed green (the parallel session's bd8a26e month-gate fix held); zero
flakes this run. SDD trail: 5 implementer batches + 5 reviewer verdicts (one NEEDS_FIXES round
in batch 2, verified fixed) in `openspec/sdd/progress.md` + `reports/us-reg-wide-b{1..5}-*`.

## Scenario Alignment

| Scenario | Status | Evidence |
|:--|:--|:--|
| List renders with state and identity | IMPLEMENTED | the wide table on toggle (index.tsx wide branch, batch 2) + the compact card branch byte-untouched (every batch's reviewer hunk scan) |
| The card anatomy carries the v2 layout | IMPLEMENTED | landed card flow frozen — zero diff lines across batches 1-5 (reviewer-scanned per batch) |
| The card keeps one icon and one bold discipline | IMPLEMENTED | landed, frozen (same hunk-scan evidence) |
| The wide table carries the 9-column rework | IMPLEMENTED | WIDE_COLUMNS keyed columns (index.tsx:95-113, batch 2) + two-line patient cell (急 AFTER source, 占位 shape) + anchor/audit time columns (D7) + rowStripe hatch/dim (:1200-1205) + sticky opaque header (fix round 1) + tests :1867-2157 |
| The wide query zone layers 常驻 and 更多条件 | IMPLEMENTED | the qzone two-layer band (batch 1, index.tsx:1352-1450 era) — RangePicker presets + full-day bounds + roomId wiring (us-orders.ts:167,301) + the buttons-never-move node-identity test |
| Column settings drag-sort, hide, and reset | IMPLEMENTED | the RCP-isomorph popover off SettingOutlined (batch 3, :2104-2155) + {order, hidden} with the legacy-map fallback (normalizeOrder :247, patient pinned every path) + HTML5 DnD tests :2612-2857 |
| Status chips carry the meter and multi-select | IMPLEMENTED | the landed dict-1031 chips (frozen) + loadCounts composed conditions (batch 2 :388-410 incl. the fix-round accessionNo) |
| The rail quick-search narrows the list and the meter | IMPLEMENTED | landed debounced keyword OR + batch 2's meter parity keeps the keyword clause |
| Wide conditions compose through the query row | IMPLEMENTED | batch 1 compose + batch 2 meter parity — the meter arg set verified COMPLETE vs the page query (every condition key present, page-only keys excluded) |
| 我的查询 persists and auto-applies the default | IMPLEMENTED | the StarOutlined popover (batch 4, :1832-1895) — rows apply/close, 默认 marker, 设默认/删除, SaveOutlined footer → the surviving name Modal; persistence REST + auto-apply byte-identical (reviewer grep) |
| The wide state keeps the icon discipline | IMPLEMENTED | Search/Undo/Down(rotating)/Star/Save/Setting/Holder/LockOutlined — ZERO literal glyphs in index.tsx incl. comments (grep exit 1, batch 5) + the DOM-scan test (:3025-3034) |

## Issues

- NON-BLOCKING note: the「visual pass against the prototype (1366×768)」half of task 6.2 is the
  USER's confirmation step (house rule — user confirms visuals; no automatic screenshots). All
  DOM/interaction checks are green; the visual review remains for the user before archive.
- The pnpm filter quirk (the `--run <file>` passthrough runs the full suite) is recorded for
  future L3 log reading; this run intentionally used the configured full-suite command.

## Next

- PASS -> the user's visual pass ticks task 6.2, then the phase gate + batch archive of
  us-order-query-extend + us-registration-wide-web (the coordination gate: both verify.md PASS —
  the backend's was already PASS 2026-11-27).
