# Proposal: endo-special-content-web

> Stage D (ENDO-specific content) frontend half of the `endo-workstation` coordination.
> Builds against the REAL backend delivered by `endo-special-content-sev` (no mock layer —
> user ruling 2026-11-05). Prototype authority for the workbench faces: v2 `a974eca`
> (DECISION 02/04/05/07). The new settings page (部位示意图配置) gets its own
> `frontend-design` prototype + user confirmation BEFORE implementation (new-page rule).

## Why

Stage C mounted the shared ENDO report workbench, but the ENDO-specific faces have no
frontend yet: the body-map sketch with lesion tags, the pathology/infection drawer with
its post-sign backfill entry, the 镜号 picker, and the settings-side base-map/tag config
page. The backend seams land in `endo-special-content-sev`; without this change the
rulings stay invisible.

## What Changes

- **Settings page 部位示意图配置** (`src/pages/setting/body-map/` + route + menu): left
  body-tree selection context (shared `OrgTree`-style grammar), base-map upload per body,
  lesion-tag list editor with click-on-image coordinate picking and the BLUE/GREEN/AMBER
  palette (no red), against `/api/v1/setting/body-maps|lesion-tags` with
  `setting:bodymap:*` gating. UI prototype first, user-confirmed
  (`docs/prototypes/endo-body-map.html`).
- **ImagePanel tag extension** (shared component, config-driven): double-click paste flow
  gains the 病灶标签 picker (per-body tag list + 「不标记」 gray option); pinned thumbnails
  and the 报告贴图 strip show the tag chip (color + name); re-select/cancel rides the
  existing paste/unpin affordances. The extension rides the `ReportWorkbenchConfig`
  extension slot — with no extension config the US workbench renders exactly as today.
- **部位示意图 sketch panel**: rendered beside 内镜诊断 (the dx-row layout) from the
  order's body-part base map + the pasted images' tag snapshots; dot numbering mirrors the
  paste numbering (same-tag multi-paste shows joined numbers 「2·5」); legend row under the
  figure; hidden entirely when the body part has no base map (没有数据不要显示). At submit
  the canvas composition uploads as the sketch snapshot before the submit call.
- **病理信息 drawer + 病理回填 entry** (540 side drawer, drawer-form conventions:
  close top-right, maskClosable=false, label-up flat single column, footer 取消/保存, hint
  pinned above footer): infection four screens + HP as three-state Segmented, 活检部位
  select, result section (病理号/病理所见/病理诊断). 诊断中 = full edit via the action-bar
  病理信息 tile; signed = the tile becomes 病理回填, result section only. 病理 line renders
  under the diagnosis only when data exists; 结果待回填/已回填 chips per state.
- **镜号 picker** in the signature strip: ENDO-type device select (「设备名（型号）」
  format), default carried from the order's registered device, per-report override via the
  scope-device endpoint; clearing is allowed.
- **感染筛查阳性 red mark** on the patient strip (red reserved for clinical warning) from
  the report detail's pathology face.
- **API layer**: `src/api/endo-reports.ts` additive extensions + `src/api/setting-bodymap.ts`
  (or the existing setting api file pattern) mirroring the sev surface.

## Capabilities

### New Capabilities
<!-- none -->

### Modified Capabilities
- `web-endo-report`: special-content workbench requirements — tag picker/chips, sketch
  panel + snapshot upload, pathology drawer/backfill, 镜号 picker, patient-strip red mark,
  shared-seam US-parity guard.
- `web-system-console`: the 部位示意图配置 settings page (tree context, base-map upload,
  tag editor with coordinate picking, palette restriction, perms gating).

## Impact

- **Files**: `src/components/station/report/` (ImagePanel + writing-surface extension
  seams — additive, config-gated), `src/pages/endo/report/` (config + page wiring),
  `src/pages/setting/body-map/` (new), `src/api/endo-reports.ts` + a new setting-bodymap
  api module, `src/routes/menu-paths.ts`, router lazy child.
- **US regression risk**: shared station components change only behind the extension slot;
  the frontend gate runs BOTH department suites green (coordination gate).
- **Out of scope**: print 版式 (print proposal), backend (sev change), 1033 bridge (landed
  in stage C), two-level review UI, drink call.
