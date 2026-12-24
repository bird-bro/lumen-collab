---
verify:
  change: us-worklist-rcp-icons-web
  date: 2026-12-10
  overall: PASS
  stacks:
    lumen-web:
      L1: PASS
      L2: "3/3"
      L3: PASS
---

# Verification: us-worklist-rcp-icons-web

## Stacks

| Stack | Layer | Status | Detail |
|:---|:---|:---|:---|
| lumen-web | L1 build | **PASS** | `pnpm build`; exit=0; logs/build-lumen-web.log |
| lumen-web | L2 spec | **3/3** | all scenarios IMPLEMENTED (see below) |
| lumen-web | L3 tests | **PASS** | `pnpm test` (Vitest); 44 files / 731 tests all green (incl. the worklist glyph probes); logs/test-lumen-web.log |

Manual smoke: the user's visual confirmation on the running page (task 6) recorded
2026-12-10 in tasks.md.

## Scenario alignment

| Scenario | Status | Evidence |
|:---|:---|:---|
| Ops row renders the RCP glyphs | IMPLEMENTED | src/components/ops-icons.tsx:252,268,284,300 (the four `rcp-glyph-*` svgs baked at 22px); verb map console-shell.tsx:249-258; the 140px ops column worklist/index.tsx:1555; glyph probes green in src/test/us-worklist-page.test.tsx |
| Verb glyphs stay worklist-exclusive | IMPLEMENTED | the swapped verbs' usage greps to the worklist only; the map stays ADDITIVE in console-shell.tsx:249 (other verbs untouched) |
| Patient name and modality tag sizes | IMPLEMENTED | worklist/index.tsx:801 (18/500), :889 (26/600 @ 0.3 alpha) |

## Issues

(none)
