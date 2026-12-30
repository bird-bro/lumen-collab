<!--
  Written by the verify step. This is the archive credential. Archive parses `overall`.
  Do not hand-edit; re-run verify to refresh. Keep it compact: no raw logs or source excerpts.
-->
---
verify:
  change: body-map-merge-into-exam-body
  date: 2026-12-30
  overall: PASS
  stacks:
    backend:
      L1: PASS
      L2: "2/2"
      L3: PASS
    lumen-web:
      L1: PASS
      L2: "4/4"
      L3: PASS
---

# Verification: body-map-merge-into-exam-body

Overall: **PASS** (refreshed after the 2026-12-30 UI rework — group 4 in tasks.md)

## Stack Summary

| Stack | L1 Build | L2 Spec | L3 Tests | Log |
|:--|:--|:--|:--|:--|
| backend | PASS (`./mvnw compile -q`, exit 0; unchanged since first verify — evidence reuse) | 2/2 | PASS (`./mvnw test -q`, exit 0; no backend change in the rework — evidence reuse) | logs/build-backend.log, logs/test-backend.log |
| lumen-web | PASS (`pnpm build`, exit 0 post-rework) | 4/4 | PASS (`pnpm test`, rerun2 872/872 incl. the layout rework) | logs/build-lumen-web.log, logs/test-lumen-web-rerun2.log |

## Scenario Alignment

| Scenario | Status | Evidence |
|:--|:--|:--|
| (web) The standalone page retires | IMPLEMENTED | `rg body-map` over router.tsx / menu-paths.ts / pages/setting = zero hits; fresh SM2 login dispatch: no standalone menu node, `setting:bodymap:*` perms all present |
| (web) The edit drawer's 示意图配置 entry opens the per-body modal | IMPLEMENTED | exam-body/index.tsx:960-994 (the entry IS the base-map thumbnail — configured body renders the preview image, unconfigured a 未配置 · 点击设置 face; aria-label keeps the affordance), :671 (860 Modal, left-right panes 360+flex), :678 (two-pane flex); exam-body-page.test.tsx:96-107 (openMapModal helper + empty-faces case) |
| (web) Selecting a tag row and clicking the base map repositions it | IMPLEMENTED | exam-body/index.tsx:318-335 (dual-mode placement: form-open stages pending coordinate, plain selected row repositions), :337-353 (repositionTag full-row save); exam-body-page.test.tsx:236-253 |
| (web) Base map removal keeps tags | IMPLEMENTED | exam-body/index.tsx:634-644 (overlay 移除底图 on the image, no header band/timestamp) + removeBaseMap reload; exam-body-page.test.tsx:146-175 (timestamp echo asserted absent, tags stay) |
| (sev) Seed applies fresh + re-runs as no-op | IMPLEMENTED | V79__body_map_menu_merge.sql:4-55; BodyMapConfigSchemaTests.java:58, 65-110; live-DB SELECT: 4 F rows `up_id=60`, C row gone |
| (sev) Perm grant path survives the merge | IMPLEMENTED | BodyMapController.java:34-93 (@PreAuthorize unchanged); live DB grants=1×4; fresh dispatch perm check |

Cross-domain discipline held: web scenarios cited to `lumen-web/` only, backend scenarios to `lumen-sev/` only.

## Issues

- (non-blocking, backlog) `us-registration-page.test.tsx` identity-backfill case flakes under the FULL suite (~2/4 runs this session; solo run always green; module untouched by this change). Pre-existing — needs its own investigation (mockResolvedValueOnce consumption or load-order race), blocks nothing here.
- (non-blocking) `openspec validate` WARNING: web-system-console ADDED requirement text >500 chars — style only.

## Next

- PASS → archive body-map-merge-into-exam-body.
