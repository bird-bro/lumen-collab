# Coordination: US Personal Report Template

> Cross-stack parent for the report workbench's missing 个人 template scope. EIS/RCP save
> the current report as a private template; Lumen already has the `rep_temp` model but the
> US aggregate surface and 存模板 action are public-only/no-op.

## Why

The right-panel template library only loads public templates, and the report action bar's
存模板 button has no handler. Doctors cannot store their current section/prose work as a
personal reusable template.

## Shared Design

- The US report surface keeps owning the report-facing template contract:
  - `GET /api/v1/us/report-templates/personal/tree?modality=US`
  - `GET /api/v1/us/report-templates/personal/{id}/content`
  - `POST /api/v1/us/report-templates/personal`
- The existing public `GET /api/v1/us/report-templates` and
  `GET /api/v1/us/report-templates/{id}/content` contracts remain unchanged.
- Personal rows are bound to the calling operator's uid server-side; the request never
  chooses another owner.
- Personal content supports structured rows and prose rows. A structured row rebuilds the
  section skeleton; a prose row answers an empty section skeleton plus the prose pair.
- 存模板 saves one template leaf (`flag=1`) with the current section skeleton (measure
  anchors/normals, no values) and the current 影像学所见/影像学意见 text. It does not save
  operator-entered values.
- The frontend tabs are 公共 / 个人; saving switches back to 个人 and refreshes the tree.

## Decisions

- 2026-12-17: Follow the Lumen model, not the EIS/RCP prose-only model: keep the current
  structured section skeleton plus the prose pair.
- 2026-12-17: Add a report-scoped save endpoint instead of requiring the doctor to hold
  system setting-page write permissions.
- 2026-12-17: Add explicit system internal personal endpoints rather than widening the
  public-only internal reads; the old contracts stay stable.

## Change Registry

| Stack | Change | Status | Verify |
|:--|:--|:--|:--|
| backend | `us-template-personal-sev` | verified | `openspec/changes/us-template-personal-sev/verify.md` |
| frontend | `us-template-personal-web` | verified | `openspec/changes/us-template-personal-web/verify.md` |

## Gate

Verify each stack independently. Batch-archive only after both verify.md results are overall
PASS.
