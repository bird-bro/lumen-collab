# Proposal

## Why

The US report workbench's right-panel template library has only the public scope, and the
存模板 action button is a no-op. Doctors cannot browse their own templates or persist the
current report as one.

## What Changes

- Add 公共 / 个人 segmented tabs to the template panel.
- Load and apply the personal tree through the new backend personal endpoints.
- Replace the no-op 存模板 behavior with a save modal that captures the name, parent folder,
  影像学所见, and 影像学意见, while saving the current section skeleton without values.
- After a successful save, switch to 个人 and refresh the tree.

## Capabilities

### New Capabilities

- none

### Modified Capabilities

- `web-us-station`: make the report template panel scope-aware and implement the 存模板
  action.

## Impact

- `src/api/us-report-template.ts`
- `src/pages/us/report/TemplatePanel.tsx`
- `src/pages/us/report/index.tsx`
- Existing public template behavior is preserved.
