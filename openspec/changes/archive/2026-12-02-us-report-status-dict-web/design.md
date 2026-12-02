# Design

## Context

`src/utils/dict-items.ts` today carries the 1031 bridge (`US_ORDER_STATUS_DICT_ID`,
`US_ORDER_STATUS_BRIDGE: Record<UsOrderStatus, {code, fallback}>`, `usOrderStatusLabels()` —
the id-anchored resolver with the one-message + fallback degradation). Both station pages
consume it: the registration desk keeps it untouched; the worklist moves to the new catalogs.
The kernel machine and the wire (`pageOrders` status IN-filter, `statusCounts` per-token
zero-filled) are unchanged — this change is the label/chip layer only.

## Goals / Non-Goals

**Goals:**
- The three report-status bridges (1032/1033/1034) in `dict-items.ts` with the merged-chip
  shape, the resolvers, and the same failure degradation as the 1031 resolver.
- The worklist rewired to catalog 1032: five chips, merged-chip filter expansion, per-chip
  count aggregation, 1032 tag hues, 待诊断 default.
- The registration page's 1031 bridge byte-untouched (the parallel-suite regression proof).

**Non-Goals:**
- No new API param, no backend change, no mock layer (the real-backend rule).
- No 1033/1034 page consumers (dormant catalogs — bridges exist, pages come with their
  proposals).
- No redesign of the query band / table anatomy (this change touches the status layer only).

## Decisions

- **D1 — the bridge generalizes to chips, not tokens** (`dict-items.ts`): the 1031
  `Record<token, {code, fallback}>` stays for the registration desk; the report catalogs get a
  chip-oriented shape — `REPORT_STATUS_BRIDGES: Record<catalogId, { chips: Array<{code,
  fallback, tokens: UsOrderStatus[]}> }>` where 103201 lists `tokens: ['REGISTERED',
  'IN_EXAM']` and every other chip is single-token. One shape serves all three catalogs
  (1033/1034 list their machine-backed tokens only — x01 REGISTERED, x02 IN_DIAGNOSIS,
  x07 PRINTED — dormant rows carry `tokens: []` until their workflow lands).
- **D2 — resolvers mirror the 1031 degradation**: `reportStatusLabels(catalogId)` fetches
  through `dictItemsById` (id-anchored), maps chips by code, falls back to the seed values on
  wire failure (one error message, never blocks); plus a `token → chip` index builder so row
  rendering and the stripe resolve token→chip→tag in one lookup.
- **D3 — the page's status STATE stays tokens** (the zero-migration choice): `filters.status`
  keeps today's wire shape (`UsOrderStatus[]` — the saved-query payload shape is unchanged, no
  payload migration); the chips map bidirectionally — toggling a chip ON adds its WHOLE token
  set (待诊断 ⇒ `REGISTERED` + `IN_EXAM`), OFF removes it, a chip renders active iff its full
  token set is present, and the wire already receives the token union as-is. The meter
  aggregates per-token counts into per-chip sums; `statusHue`/`statusLabel` resolve through the
  token→chip index (CANCELLED keeps the hatch via its chip, the row-dim grammar unchanged).
  `WORKLIST_STATUSES` (the hardcoded six) becomes the 1032 chip list;
  `DEFAULT_STATUS_FILTER` = the 待诊断 chip's token set.
- **D4 — fallback-first render** (the current idiom): the page seeds its chip labels from the
  fallback values so the head renders before the wire, then swaps in the 1032 labels — the
  2026-12-01 worklist behavior, preserved.

## Risks / Trade-offs

- **Registration regression**: both pages import from `dict-items.ts` — the 1031 exports must
  stay byte-compatible (additive-only file edits). The registration suite runs untouched as the
  regression gate.
- **Merged chip vs old saved queries**: saved payloads keep storing the token array (the shape
  is unchanged), so nothing migrates. An old payload holding a lone `REGISTERED` (the retired
  已登记 chip) loads with 待诊断 INACTIVE (its full token set is not present) — an honest
  degradation: the old vocabulary's chip has no exact new-vocabulary twin; the user re-picks.
- **Parallel-session shared worktree** (the recorded hazard): the two in-flight changes touch
  neighboring US pages; a transient red suite is re-run solo before diagnosis.
