---
verify:
  change: dict-batch-map-web
  date: 2026-12-03
  overall: PASS
  stacks:
    lumen-web:
      L1: PASS
      L2: "30/30"
      L3: PASS
---

# Verification: dict-batch-map-web

## Stacks

### lumen-web

| Layer | Status | Detail |
|:---|:---|:---|
| L1 build | PASS | `pnpm build`; exit=0; logs/build-lumen-web.log |
| L2 spec | 30/30 | all scenarios IMPLEMENTED (see alignment) |
| L3 tests | PASS | `pnpm test`; exit=0; logs/test-lumen-web.log — 40 files, 663/663 |

## Scenario alignment

### Delta: web-app-shell — Requirement: Dict Vocabulary Batch Resolution (4/4)

| Scenario | Status | Evidence |
|:---|:---|:---|
| One batch wire call per session | IMPLEMENTED | `src/utils/dict-items.ts:91-110` (session BATCH_CACHE, failure-evicting); `src/api/dicts.ts` fetchDictItemsMap (GET, no params); test dict-items.test.ts "dictItemsById re-routes to the batch: concurrent + repeated consumers, ONE wire call" |
| Failed batch fetch degrades and retries | IMPLEMENTED | `src/utils/dict-items.ts:103-107` (evict on failure); hook one-toast + empty vocab `src/hooks/use-dict-items.ts:31-36`; tests dict-items.test.ts "a failed batch is NOT cached", use-dict-items.test.tsx "a batch failure degrades every vocabulary to empty with ONE toast" |
| Hook replaces the per-catalog page wiring | IMPLEMENTED | `src/hooks/use-dict-items.ts:15-37`; all 14 pages consume it (e.g. roles:135, users:133, registration:519, exam-slot:63, exam-body:86); test use-dict-items.test.tsx "one hook call resolves N catalogs" |
| Absent catalog id degrades to an empty vocabulary | IMPLEMENTED | `src/utils/dict-items.ts:119` (`map.get(catalogId) ?? []`); test dict-items.test.ts "an absent catalog id resolves to an empty vocabulary" |

### Delta: web-system-console — Requirement: User Management (16/16)

| Scenario | Status | Evidence |
|:---|:---|:---|
| Exam-type and audit-tier selects are dict-driven (MODIFIED transport) | IMPLEMENTED | `src/pages/system/users/index.tsx:133` (hook over catalogs 1024/1022; CSV semantics untouched at the submit path) |
| Dict-driven gender and title with raw-code fallback (MODIFIED transport) | IMPLEMENTED | `src/pages/system/users/index.tsx:133` (catalogs 1004/1005); resolveDictLabel fallback unchanged; suite users-page.test.tsx "a failed dict fetch degrades with one message" |
| The 14 unchanged scenarios (paged list, columns, chips, duplicate username, create dialog, signature upload, edit prefill/failure, delete + protected-account, department select, password/enable, encrypted password fields, button-permission gating) | IMPLEMENTED | unchanged by this delta — handlers verbatim (`src/pages/system/users/index.tsx:234-380`); regression-guarded by users-page.test.tsx (L3 green) |

### Delta: web-system-console — Requirement: Role Management and Menu Assignment (9/9)

| Scenario | Status | Evidence |
|:---|:---|:---|
| Type label resolved from the dict (transport re-anchored to id 1020) | IMPLEMENTED | `src/pages/system/roles/index.tsx:135,347` (hook + resolveDictLabel); suite roles-page.test.tsx "Type label resolved from the dict" path (34/34 green) |
| Unknown code falls back to the raw number | IMPLEMENTED | resolveDictLabel raw fallback (mock-factory mirror in roles-page.test.tsx; raw-code assert '42' kept) |
| Dict fetch failure degrades without blocking | IMPLEMENTED | roles-page.test.tsx "dict fetch failure degrades: one message, raw codes, CRUD intact" (hook-mock toast-once + empty vocab) |
| Drawer offers dict categories | IMPLEMENTED | roles-page.test.tsx CRUD round-trip path; drawer Select options from the same hook state |
| One wire call per catalog per session | IMPLEMENTED | session batch map (dict-items.ts:91-110); roles-page.test.tsx "one resolver call per mount: re-lists reuse the loaded dict" (wire-level caching owned by the utils layer, dict-items.test.ts) |
| Status switch reflects and toggles the enable flag / Toggle failure reverts the switch / Role CRUD / Menu full-replace | IMPLEMENTED | unchanged by this delta — handlers verbatim (`src/pages/system/roles/index.tsx:234-360` region); regression-guarded by roles-page.test.tsx (34/34) |

### Delta: web-system-console — Requirement: Modality Catalog Resolution by Id (2/2)

| Scenario | Status | Evidence |
|:---|:---|:---|
| Pages load against the id anchor (transport = session batch map) | IMPLEMENTED | 5 setting pages via hook (`exam-body:86`, `exam-item:86`, `exam-method`, `exam-slot:63`, `rep-template`); default-first-modality effect exam-body:159 |
| Catalog rename is invisible to the pages | IMPLEMENTED | id-anchored constants (MODALITY_DICT_ID 1024) — no name anchors anywhere in the pages (grep: zero `dictItemsByName` refs in src/pages after cleanup) |

## Issues

- (none blocking) The backend dev server needed a restart to serve the GET contract — resolved and browser-confirmed by the user (6.2): one `GET /detail/map` per session, zero per-catalog dict calls, rendering parity.
- Validation WARNING (cosmetic): the two ADDED requirement texts exceed 500 chars — same style as sibling requirements; not a behavior risk.
