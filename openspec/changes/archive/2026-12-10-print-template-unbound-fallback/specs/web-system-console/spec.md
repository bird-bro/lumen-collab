# Spec Delta — web-system-console

## MODIFIED Requirements

### Requirement: Print Template Settings Page

The console SHALL expose the 打印模板 settings page as a new menu entry under
设置 → 报告配置 (perms `setting:printTemp:list`, seeded per the exam-setting menu
requirement), following the console settings-page conventions (ConsoleStationTable
list; drawer-form rulings for the editor; danger actions bare; empty values render
blank). The page presents: the template list (name, title, bound modality tags — an
unbound row reads the 通用 tag since the unbound template IS the fallback; enable;
the audit pair), the configurator for one template — form groups 基础 (name / title
text / title alignment / page margins), 页眉页脚
(hospital name, QR, footer note, condensed continuation line), 各区显隐与字号
(per-section switches, font sizes, alignments; patient-strip field flow with
visibility / ordering / row breaks; the measure-table row carries the inline group
count 1-3, column order 名称/测量值/参考范围/单位 fixed by the pipeline), 贴图
(single-image width) — with a live A4 preview pane driven by the
backend renderer asset and sample data that simulates the FULL multi-page pagination
(page i/N footers, continuation headers per the condensed-line setting, per-page
signature/footer pendants); the 检查类型 binding editor (full-replace selector over
the dict-1024 modality VALUE tokens with conflict feedback — every template binds,
no default-row exclusion). The page offers NO default-template switch and MUST NOT
offer free-form element positioning (no drag-and-drop canvas).

#### Scenario: Configurator edits mirror into the live preview

- **WHEN** the operator changes a knob (title text, a section switch, font size,
  inline group count) in the configurator
- **THEN** the A4 preview pane re-renders through the renderer asset reflecting the
  change before saving

#### Scenario: Binding editor replaces with conflict feedback

- **WHEN** the operator saves bindings containing a modality token already bound to
  another template
- **THEN** the page surfaces the conflict (identifying the token and the holding
  template) and keeps the editor open for correction

#### Scenario: Default switch updates the list state

- **WHEN** the operator views the template list or the configurator
- **THEN** no default-template affordance exists (no flag column, no switch verb —
  the mechanism is removed): unbound rows read the 通用 tag as the fallback marker

#### Scenario: Menu gate follows perms

- **WHEN** a role without `setting:printTemp:list` loads the console
- **THEN** the 打印模板 entry is absent from 报告配置; a role holding it sees and opens
  the page
