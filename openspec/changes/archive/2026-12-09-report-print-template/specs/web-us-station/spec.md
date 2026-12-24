# web-us-station Specification (DELTA)

## ADDED Requirements

### Requirement: Report Print Tile and Print View

The diagnosis page action bar SHALL wire the two print tiles: 预览 opens the print view
route for the report (fullscreen, rendering the resolved template + report data through
the renderer asset in an iframe) WITHOUT side effects, available once the report is
signed (COMPLETED or PRINTED); 打印 performs the actual print — opening the print view
in print mode and calling the browser print dialog, then recording the print action
(log + status transition) when the user executes the print. Both tiles stay disabled
before the report is signed (the v1 entry-only ruling). The print view offers return to
the workbench and, when an archived PDF exists, a download entry. Reprinting from
PRINTED reuses the same tiles with the status chip unchanged.

#### Scenario: Preview tile opens the print view without side effects

- **WHEN** the operator clicks 预览 on a signed report
- **THEN** the print view route renders the paginated paper preview (resolved template,
  real data) with no print log row and no status change

#### Scenario: Print tile records the print

- **WHEN** the operator clicks 打印 on a COMPLETED report and executes the browser print
  dialog
- **THEN** the print action endpoint is called, the status chip becomes 已打印 (dict
  1034), and the print log gains a row

#### Scenario: Tiles stay disabled before signing

- **WHEN** a report is still IN_DIAGNOSIS (or the order not yet in the report flow)
- **THEN** both tiles render disabled regardless of other actions' availability

### Requirement: Editor Font Size Preference

The findings and impression editors SHALL carry A− / A+ stepping controls beside their
section captions. Stepping moves through the four-step ladder 13 / 15 / 16 / 18 px;
with no stored preference the editors render at the current default 14 px (A− → 13,
A+ → 15). The selected size persists to the server user preference
(`us.report.editorFontSize`, system-data requirement) so it roams with the account
across shared workstations; on load the page reads the preference before first render
of the editors. The font size applies ONLY to the two editors — the print paper and
the archived PDF ALWAYS take their font sizes from the print template, never from the
editor preference.

#### Scenario: Stepping up persists and re-renders

- **WHEN** the operator presses A+ with no stored preference
- **THEN** both editors re-render at 15 px and the server preference stores 15

#### Scenario: Preference roams across workstations

- **WHEN** the same account opens a report page on another workstation after storing 18
- **THEN** the editors render at 18 px from the server preference

#### Scenario: Ladder bounds hold

- **WHEN** the operator presses A− at 13 px (or A+ at 18 px)
- **THEN** the size stays at the bound and no preference write occurs

#### Scenario: Editor preference never leaks into print

- **WHEN** a report prints (paper or archived PDF) after the operator set the editor to
  18 px
- **THEN** the printed body font sizes come from the print template's configured sizes,
  not the editor preference
