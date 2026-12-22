---
verify:
  change: us-template-body-expand-web
  date: 2026-12-22
  overall: PASS
  stacks:
    lumen-web:
      L1: PASS
      L2: "9/9"
      L3: PASS
---

# Verification: us-template-body-expand-web

## lumen-web

| Layer | Status | Detail |
|:---|:---|:---|
| L1 build | PASS | `pnpm build` (tsc + vite); exit=0; `logs/build-lumen-web.log` |
| L2 spec | 9/9 | all scenarios IMPLEMENTED (evidence below) |
| L3 tests | PASS | `pnpm test`; exit=0 — 820/820 across 48 files; `logs/test-lumen-web.log` |

## Scenario alignment

| Scenario | Status | Evidence |
|:---|:---|:---|
| Applying a template rebuilds the section area and backfills the pair after confirm | IMPLEMENTED | deprecated 2026-12-21 — superseded by the direct-apply ruling (confirm retired 2026-12-07); body preserved for history |
| Applying a template rebuilds the section area and backfills the pair directly | IMPLEMENTED | TemplatePanel.tsx:105-107 `applyNow` → onApply/onAppend, no confirm |
| The public tree expands the order's anchored folder chain | IMPLEMENTED | template-expand.ts:29 + TemplatePanel.tsx:97/214 + report index.tsx:379/:1676; panel tests |
| Without an anchor the tree expands top-level folders one level | IMPLEMENTED | template-expand.ts:32 (top-level keys only); panel test |
| Search auto-expands matching branches | IMPLEMENTED | template-expand.ts:27 + panel test |
| The directory drawer binds an optional body part | IMPLEMENTED | rep-template/index.tsx:758/:770 (`bodyId` in save) + drawer tests |
| Clearing the select unbinds the folder | IMPLEMENTED | allowClear + null `bodyId`; create-untouched test asserts `bodyId: null` |
| The drawer binds through the 部位分组 → 检查部位 cascade | IMPLEMENTED | rep-template/index.tsx:526-560 (loaders) / :1229-1247 (JSX) / :731 (getExamBody group resolve); tests |
| The folder tree echoes the bound body name | IMPLEMENTED | rep-template/index.tsx:1040-1042; echo test |

## Notes

- The verify-round-1 foreign red (`us-rail-card-baseline` byte snapshot, stale against `6760b19`'s gap 6px) was cleared by the user-authorized housekeeping commit "test(web): refresh the queue-card byte baseline (compare gap 6px follow-up)"; the owning change (`us-multi-report-compare`) remains the conceptual owner of that baseline.
