# Tasks: report-save-template-to-panel

## lumen-web
- [x] 1. TDD red: retarget the three 另存模板 assertions in `us-report-page.test.tsx` to the
      panel header entry (`另存为模板`); drop the bench tail ordering link (患者信息 < 另存模板)
      and assert the bench no longer offers the entry
- [x] 2. `TemplatePanel`: add `onSaveAsTemplate?` prop; render the StarOutlined text button on
      the Segmented row's right end (Tooltip 另存为模板, disabled via `readOnly`, rendered only
      when the callback exists)
- [x] 3. `report/index.tsx`: pass `onSaveAsTemplate={openSaveTemplate}`; remove the bench tail
      tile and the 更多 dropdown's tpl item + onClick branch
- [x] 4. Green: targeted `pnpm test -- src/test/us-report-page.test.tsx` passes
