# Tasks

## 1. Batch transport + registry + resolver (TDD; consumes the verified backend endpoint)

- [x] 1.1 RED: unit tests for `fetchDictItemsMap` (GET `/system/dicts/detail/map`, no
      parameters, `Record<string, DictItem[]>` typing - user correction 2026-12-03) and the
      re-routed `dictItemsById` / new `dictItemsAll`: exactly ONE wire call per session across
      repeated + concurrent + cross-page consumers, absent key → `[]`, failure evicts the
      cached promise and the next call retries
- [x] 1.2 GREEN: `fetchDictItemsMap` in `src/api/dicts.ts`; registry constants
      (1005 职称 / 1020 角色类型 / 1022 审核权限 / 1025 设备状态 / 1026 归属类型 /
      1030 审计日志类型) in `src/utils/dict-items.ts`; `dictItemsAll` batch resolver;
      `dictItemsById` re-routed through it (same signature, session-cache semantics, failure
      eviction)

## 2. The hook

- [x] 2.1 RED: `useDictItems(ids)` hook test - one hook call resolves N catalogs, alive-guard
      on unmount, ONE error toast on batch failure (App.useApp), empty-vocab degrade
- [x] 2.2 GREEN: `src/hooks/use-dict-items.ts` composing `Promise.all(ids.map(dictItemsById))`

## 3. By-name page migration (the 5 pages re-anchor to registry ids)

- [x] 3.1 `system/users`: 性别 1004 / 职称 1005 / 检查类型←1024 / 审核权限 1022 → hook;
      drop the `DICT_*` name constants
- [x] 3.2 `system/roles`: 类型 ← 1020 → hook
- [x] 3.3 `system/logs`: 审计日志类型 ← 1030 → hook
- [x] 3.4 `system/device`: 设备类型 1024 / 设备状态 1025 / 归属类型 1026 → hook
- [x] 3.5 `system/room`: 设备类型 1024 → hook

## 4. Id-anchored page migration (the 9 pages swap dict effects for the hook)

- [x] 4.1 `us/registration`: four vocab setStates → hook; status-label effect keeps
      `usOrderStatusLabels` but drops its own toast (degrade silently to the bridge floor)
- [x] 4.2 `us/worklist`: vocab setStates → hook; `reportStatusLabels` effect same toast drop
- [x] 4.3 `system/patients` + `system/number-rule`: dict effects → hook
- [x] 4.4 `setting/exam-body` + `exam-method` + `exam-slot` + `exam-item` + `rep-template`:
      dict effects → hook (the Modality Catalog Resolution by Id transport stays 1024)

## 5. Cleanup + suite updates

- [x] 5.1 Remove `fetchDictItemsByName` / `dictItemsByName` / `ROLE_TYPE_DICT_NAME` /
      `AUDIT_LOG_TYPE_DICT_NAME` and their direct tests (the by-name endpoint contract stays
      in backend + api spec)
- [x] 5.2 Update suites stubbing dict transports: URL-matching stubs `/dicts/detail/items-by-id`
      → `/dicts/detail/map` (require-auth etc.), `vi.mock('@/utils/dict-items')` shapes → the
      hook/batch surface; `invalidateDictItemsCache` sessions re-checked

## 6. Verify

- [x] 6.1 `pnpm build` green; `pnpm test` green (log to file, report exit code + counts)
- [x] 6.2 Against the REAL backend: `/us/registration` first mount fires exactly ONE
      `/api/v1/system/dicts/detail/map` call and zero per-catalog dict calls; navigation
      workbench → worklist → setting pages adds zero further dict calls; vocabularies +
      status meters render as before; a killed-backend reload degrades with one toast per
      page and recovers on the next mount
