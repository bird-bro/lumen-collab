---
verify:
  change: us-worklist-ops-columns-web
  date: 2026-12-03
  overall: PASS
  stacks:
    lumen-web:
      L1: PASS
      L2: "6/6"
      L3: PASS
---

# Verification — us-worklist-ops-columns-web

## Stacks

| Stack | Layer | Status | Detail |
|:--|:--|:--|:--|
| lumen-web | L1 build | PASS | `pnpm build` (tsc + vite); exit=0; `logs/build-lumen-web.log` |
| lumen-web | L2 spec | 6/6 | all IMPLEMENTED (table below) |
| lumen-web | L3 tests | PASS | `pnpm test` full suite 38 files / 656 tests; exit=0; `logs/test-lumen-web.log` |

Real-backend acceptance: user-confirmed in the browser 2026-12-03 (both pages + the ops
column, against the live projected rows — no mock layer).

## Scenario alignment (web-us-station delta)

| Scenario | Status | Evidence |
|:--|:--|:--|
| The ops column renders the RCP trio | IMPLEMENTED | `worklist/index.tsx` ops cell (~1656-1686): 诊断 `icon="report"` (file-text glyph, arrow superseded) / 影像 / 更多 on a click Popover listing 申请单→下载影像 (RCP order); ops th 76→120 double-pinned; pinned by the worklist suite glyph/aria/order assertions; Batch W2 review Approved (f31a709) |
| Unbuilt image-domain actions hint instead of dead-ending | IMPLEMENTED | `messageApi.info('影像调阅/下载将在影像集成提案落地后开放')` — tests pin no navigation + no refetch; Batch W2 review Approved |
| 申请单 opens the read-only row-facts modal | IMPLEMENTED | `WorklistApplyModal` leaf (11 row-fact fields, absent values BLANK, close-only footer, no disabled inputs); pinned by the suite's facts/anchor/close assertions |
| The columns ride the projection | IMPLEMENTED | examType/examBody verbatim from the projected rows (zero new imports — no catalog/dict read); examType = the RCP `.modality-tag` mirror (`data-modality-tag` span, 20px/600/primary@30% — the acceptance rulings 22d8cbc/20adbd8); examBody = the items grammar (160 column, 142 cap + AntD Tooltip full text); null → blank; settings popovers carry the new keys; Batch W1 review Approved (ec7f6d8) + user-confirmed |
| The merged column renders both facts on two lines | IMPLEMENTED | ONE `applyDocDept` key (old pair retired both pages); L1 doctor default ink ellipsis+title, L2 dept 16px tertiary, absent line renders nothing; prefs keys bumped (v1→v2 / v2→v3, no migration code — stale-key test pins the inert old record) |
| (ruling amendment) 检查医生 rides BLANK | IMPLEMENTED | user ruling 2026-12-03: 检查医生 ≠ 登记操作人 — the registrarName wire field stays but the UI stops consuming it (both wide tables render blank; the exam-performer domain lands the real source). Spec-prose sync at archive: the registration desk's registrarName scenario wording gains the UI-blank ruling |

## Issues

- None blocking. Accepted minors (Batch W2 review): the ops Popover stays open behind
  the 申请单 modal until an outside click (cosmetic); `ConsoleAction`'s required
  `onClick` forces a no-op on the 更多 trigger (future shell pass candidate).
- Acceptance-round rulings (2026-12-03, all committed): 检查部位 120→160 + the items
  hover grammar; 检查项目 280→200 (cap 182); the modality tag 20px/600/primary@30%
  (final; 500/16 superseded); 检查医生 blank.
