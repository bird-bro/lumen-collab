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
      L2: "14/14"
      L3: PASS
    backend:
      L1: SKIP
      L2: "-"
      L3: SKIP
---

# Verification: us-registration-wide-web

Overall: **PASS** (regenerated after batches 7-8 — the 2026-11-30 amendment)

## Stack Summary

| Stack | L1 Build | L2 Spec | L3 Tests | Log |
|:--|:--|:--|:--|:--|
| lumen-web | PASS | 14/14 | PASS | logs/build-lumen-web.log · logs/test-lumen-web-rerun.log |
| backend | SKIP | - | SKIP | us-order-query-extend + us-order-registrar-column carry their own PASS credentials |

L1: `pnpm build` exit=0 (tsc + vite). L3: the configured full suite — the first loaded run
1 failed / 589 passed (the KNOWN 带载抖动 family: 「the identity backfill derives the age
fields」, named in the batch-4 review); the file isolated-green 104/104; the quiet-machine
full-suite rerun **36 files / 590 tests exit=0** (the honest-record pattern from the
number-rule ledger). SDD trail: 8 implementer batches + 8 reviewer verdicts (one
NEEDS_FIXES round in batch 2, verified fixed) in `openspec/sdd/progress.md`.

## Scenario Alignment

| Scenario | Status | Evidence |
|:--|:--|:--|
| List renders with state and identity | IMPLEMENTED | the wide table on toggle (batches 2+7) + the compact card branch untouched by MY batches (the emg-mark head-lead move is the PARALLEL session's landed commit 36bbba0 — their change's spec territory, noted below) |
| The card anatomy carries the v2 layout | IMPLEMENTED | the frozen card flow — zero batch-8 hunks; the parallel 36bbba0 emg-mark move rides THEIR change's authorization (observed drift owned by the other session, not a regression of this change) |
| The card keeps one icon and one bold discipline | IMPLEMENTED | landed, frozen |
| The wide table carries the column rework | IMPLEMENTED | the 9-column rework (batch 2: keyed columns, two-line patient cell, anchor/audit time columns, rowStripe, sticky opaque header) grown to the EIS layout per the amendment scenario (batch 7) — the internal supersession synced pre-archive |
| The wide query zone layers 常驻 and 更多条件 | IMPLEMENTED | the two-layer qzone (batch 1) — RangePicker presets + full-day bounds + roomId |
| Column settings drag-sort, hide, and reset | IMPLEMENTED | the drag popover (batch 3) + the EIS keys auto-sync via DEFAULT_ORDER=WIDE_COLUMNS (batch 7); the pin never joins the drag set through the scroll |
| Status chips carry the meter and multi-select | IMPLEMENTED | the landed dict-1031 chips + loadCounts composed conditions (batch 2 incl. the fix-round accessionNo) |
| The rail quick-search narrows the list and the meter | IMPLEMENTED | landed keyword + batch 2's meter parity |
| Wide conditions compose through the query row | IMPLEMENTED | batch 1 compose + batch 2 meter parity (the arg set COMPLETE vs the page query) |
| 我的查询 persists and auto-applies the default | IMPLEMENTED | the StarOutlined popover (batch 4); persistence byte-identical |
| The wide state keeps the icon discipline | IMPLEMENTED | batches 3-5 — zero literal glyphs (grep exit 1) + the DOM-scan test |
| The wide table scrolls horizontally with the ops column pinned | IMPLEMENTED | batch 7: per-column min-widths + wrapper overflowX longhands + the sticky-right ops pin (th composing the vertical sticky; td opaque composite + left shadow) — the scroll CAUSE asserted (the batch-2 sticky precedent) |
| The wide columns follow the EIS layout with the registrar pair | IMPLEMENTED | batch 7: 检查医生 reads the live registrarName (null = em dash), the 报告医生/报告时间 placeholders carry NO wire field, 检查项目 narrowed, the EIS default order |
| Editing from the wide state never flips the mode | IMPLEMENTED | batch 8: the 1200px drawer off the shared RegistrationEditForm (byte-preservation reviewer-verified via normalized diffs: PUT body/gates/identity lock/banner/prefill), closable end + maskClosable false, cancel no-POST tests, the state-isolation test, setMode('compact') 0 occurrences |

## Issues

- NON-BLOCKING: the「visual pass against the prototype (1366×768)」half of task 6.2 is the
  USER's confirmation step (house rule) — pending.
- Cross-change observation: the parallel session's landed commits (16977bf chip-bounded
  rail, 36bbba0 the card emg-mark head-lead move) alter the card-anatomy facts my delta
  text describes — THEIR changes' spec authorization; the coordination doc records the
  interleaved-workspace resolution (their commits landed first; my batch-8 split verified
  clean: zero chip markers in the remaining diff).
- The batch-8 Minor (accepted): openEdit no longer wipes the resolve bar's in-progress
  lookup — documented D9 delta, no landed test asserted the wipe.

## Next

- PASS -> the user's visual pass ticks task 6.2, then the phase gate + the batch archive of
  us-order-query-extend + us-order-registrar-column + us-registration-wide-web (all three
  verify.md PASS — the coordination gate met).
