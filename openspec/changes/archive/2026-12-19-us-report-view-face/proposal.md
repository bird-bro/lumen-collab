# Proposal: us-report-view-face

## Why

Two locked-state honesty gaps on the US report workbench:

1. 放弃 releases the report (back to 待诊断) — the page genuinely becomes read-only
   (`editable = status === 'IN_DIAGNOSIS'`), but the dominant writing surface (the two
   prose op-boxes) renders identically to the editing face. Only the tiles dim, so the
   operator cannot see that editing is forbidden. Signed reports share the same gap.
2. The preview dialog's toolbar 打印 button gates only on data load (`disabled={!view}`),
   so a 待诊断 report's preview offers print while the main 打印 tile is disabled —
   a contradictory affordance.

## Capabilities

- `web-us-station` — locked-state visibility of the report workbench.

## Scope

Frontend only (lumen-web): `src/pages/us/report/index.tsx` (muted VIEW face),
`src/pages/us/report/print-preview-dialog.tsx` (print gate), `src/test/us-report-page.test.tsx`
(gate assertions). No API contract change; backend untouched.

## Decisions

- 2026-12-19 (user ruling): the locked face = 编辑面静音 — the prose op-boxes mute to a
  grey fill with secondary ink; antd inputs (测值 InputNumber, 记录医生 Select) already show
  native disabled. Applies to EVERY locked state (post-abandon REGISTERED and signed
  COMPLETED/PRINTED alike — one VIEW face).
- 2026-12-19 (user ruling): the preview keeps serving every state, but its 打印 button
  follows the main print tile's contract (`signed || editable`): hidden for
  REGISTERED/IN_EXAM, present for IN_DIAGNOSIS/COMPLETED/PRINTED. Hidden, not disabled.
