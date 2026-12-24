<!--
  Written by the verify step. This is the archive credential. Archive parses `overall`.
  Do not hand-edit; re-run verify to refresh. Keep it compact: no raw logs or source excerpts.
-->
---
verify:
  change: us-order-edit-web
  date: 2026-11-30
  overall: PASS
  stacks:
    lumen-web:
      L1: PASS
      L2: "6/6"
      L3: PASS
---

# Verification: us-order-edit-web

Overall: **PASS**

## Stack Summary

| Stack | L1 Build | L2 Spec | L3 Tests | Log |
|:--|:--|:--|:--|:--|
| lumen-web | PASS | 6/6 | PASS | logs/build-lumen-web.log · logs/test-lumen-web.log |

- L1 `pnpm build` exit=0
- L3 `pnpm test` exit=0 — **572 tests / 0 failures** across 36 files (2026-11-30 09:46 fresh), including the 10 new edit-mode tests
- Implementation commit `1efb6a4` (4 files +728/−22) + the authorized foreign hotfix `bd8a26e` (see Issues)

## Scenario Alignment

All evidence = lumen-web only (cross-domain rule respected).

| Scenario | Status | Evidence |
|:--|:--|:--|
| The 修改 entries open the edit state | IMPLEMENTED | index.tsx:1447-1453 (REGISTERED + `us:order:update` gate, ConsoleAction default edit glyph), :1133-1160 (openEdit — setMode('compact') first, the prefill: emg/roomId/booking anchor parse/items catalog join with ref-stub fallback/section-2 setFieldsValue), :1962 + :2183 (the shared railRowActions consumed by BOTH the card tail and the wide ops cell — no dialog); tests us-registration-page.test.tsx:2231 (enter + banner + exit), :2248 (non-REGISTERED no entry), :2256 (perm-less no entry), :2268 (wide→compact switch) |
| The edit banner flips the category chip live | IMPLEMENTED | index.tsx:2224-2257 (banner: identity summary + statusChip(dict-1031 hue) + the chip derived `booking ? '预约单' : '现场单'` at :2243 — the operator's live preview; the 急诊 switch at :2251 keeps its right-edge home with the alarm-red class); the × affordance (aria-label 清除预约时段) drives the flip; test :2352 (chip flips 预约单→现场单 on clear; switch state loads the row flag) |
| The patient section is locked with the archive entry | IMPLEMENTED | index.tsx:2336-2395 (locked-patient-section: the read-only snapshot grid, the archive-only facts render '—', no editable patient inputs), :2343-2347 (the fix-link entry surfacing the pending-page message); test :2442 (inputs absent, values + em-dash pinned, entry click message) |
| Submit posts the amendment and refusals land near their fields | IMPLEMENTED | index.tsx:1274-1322 (saveAmend: the identity-less body — items-with-tokens :1292, roomId, nullable bookingTime :1294, emgFlag, ext IN FULL :1296-1303; ApiError verbatim via the page message channel; success exits + refreshAll); client us-orders.ts amendOrder (PUT /us/orders/{id}); tests :2552 (exact body + exit + refresh), :2586 (该时段已满 verbatim, edit state stays) |
| 恢复原值 and 退出修改 | IMPLEMENTED | index.tsx:2840 (恢复原值 → openEdit(editingOrder) — the loaded row re-prefills), banner 退出修改 → exitEdit (resetWorkbench, no POST); test :2594 (clear → restore chip flip; amendOrder never called on either exit path) |
| Perms gate the affordances | IMPLEMENTED | index.tsx:1447 (`row.status === 'REGISTERED' && hasPerm('us:order:update')` gates the only entry); test :2256 (perm-less renders no 修改 in either state) |

## Issues

- Non-blocking annotation: the foreign hotfix `bd8a26e` — the pre-existing booking-dialog calendar test carried a MONTH-BOUNDARY time bomb (it asserted today's cell unconditionally; the dialog opens on tomorrow's month, so on a month's last day today renders in the previous month's grid — first fired 2026-11-30 during this verify's L3 run). The page behavior was always correct; the test now qualifies the today-cell assertion on the displayed month. User-authorized during this verify (the exam-room-sev batch-5 foreign-hotfix precedent).
- Non-blocking: the edit prefill of a booking whose slot anchor has slipped into the past renders it as-is — saving it refuses server-side verbatim (预登记时间不能早于当前时间), the correct fail-closed posture; no client-side preflight was specced.

## Next

- PASS -> batch-archive us-order-edit-sev + us-order-edit-web (both verify PASS; the coordination doc defers the archive until the pair completes).
