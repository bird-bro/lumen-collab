# Tasks — endo-special-content-web

## 1. Prototype gate (new page only)

- [x] 1.1 `frontend-design` UI prototype for the 部位示意图配置 settings page (static demo
  data, DOM-only — never via `src/api/`); text/DOM checks + user visual confirmation BEFORE
  any page implementation — DONE by PM: `docs/prototypes/endo-body-map.html`, user-confirmed
  2026-12-29 (authority for the page's layout, palette and coordinate-picking interaction)

## 2. API layer

- [ ] 2.1 `src/api/endo-reports.ts` additive extensions: sketch-snapshot save, scope-device
  set/clear, pathology GET/save/backfill, tag-carrying paste/re-select payloads
- [ ] 2.2 New setting-bodymap api module (list body-maps by modality with body context,
  base-map upsert upload, lesion-tag list/create/update/delete) mirroring the setting api
  pattern — no mock layer

## 3. Settings page 部位示意图配置

- [ ] 3.1 Route + menu registration (`/setting/body-maps`, `setting/body-map/index` in
  menu-paths mapping) + page shell: body tree selection context, base-map preview with
  upload/replace (logo-upload control pattern), per the confirmed prototype
- [ ] 3.2 Lesion-tag editor: name/color (蓝/绿/琥珀 only)/sort rows, click-on-image
  coordinate picking (percentage mapping), delete affordance, backend refusal surfacing as
  form errors; `setting:bodymap:*` button gating

## 4. Workbench special-content faces

- [ ] 4.1 ImagePanel extension (config-gated): paste-time tag picker (per-body tags +
  「不标记」), tag chips on pinned thumbnails + 报告贴图 strip, re-select affordance; US
  path untouched when the extension is absent
- [ ] 4.2 部位示意图 sketch panel on the diagnosis row's right: base map + numbered dots
  (joined numbering 「2·5」 per same-tag multi-paste) + legend; hidden when no base map
- [ ] 4.3 Snapshot composition util: canvas compose (base map + dots) → blob → upload via
  the sketch-snapshot endpoint; wired into 完成/打印 before submit (autosave flush
  ordering); failed composition blocks submit visibly
- [ ] 4.4 病理信息 drawer + 病理回填 entry (one component, two envelopes per design D4):
  drawer-form conventions, Segmented three-state screens, result-section restriction
  post-sign, 病理 line + chips under the diagnosis, backfill attribution in the signing
  area
- [ ] 4.5 镜号 picker in the signature strip (ENDO-type devices, 「设备名（型号）」,
  order-device default, clearable) + 感染阳性 red mark on the patient strip
- [ ] 4.6 Endo route config carries the extension wiring (route-module delta)

## 5. Gate

- [ ] 5.1 `cd lumen-web && pnpm build` exits 0; vitest suites for BOTH departments green
  (US regression proof for the shared-component edits)
- [ ] 5.2 New/updated vitest coverage: tag picker/chips render + US-untouched branch,
  sketch panel numbering + no-base-map absence, snapshot-before-submit ordering, drawer
  envelopes, scope-device default/clear, red-mark presence/absence, settings page editor +
  palette + coordinate mapping
- [ ] 5.3 `openspec validate endo-special-content-web` passes; spec WHEN/THEN covered
