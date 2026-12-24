## ADDED Requirements

### Requirement: Worklist Ops Row Rides the RCP Iconfont Glyphs

The diagnosis list's ops column SHALL render the four medical verbs with the RCP diagnose glyphs ported verbatim (诊断=`report`, 影像=`chakanyingxiang`, 申请单=`dayin`, 下载影像=`xiazai`), inked by the ConsoleAction chrome (primary hue for normal verbs), at the row's UNIFORM 22px with a widened row gap (10px) inside a 140px ops column. `更多` keeps the ellipsis trigger at 22px in the SAME primary ink as its siblings. Tooltips and aria-labels are unchanged.

#### Scenario: Ops row renders the RCP glyphs
- **WHEN** the worklist table renders a row's ops column
- **THEN** 诊断's button contains the `rcp-glyph-report` svg, 影像's `rcp-glyph-image-view`, 申请单's `rcp-glyph-apply-sheet`, 下载影像's `rcp-glyph-image-download`, all at 22px with the 10px row gap
- **AND** the 更多 trigger still renders the antd ellipsis glyph at 22px in the same verb-blue ink, inside the 140px (width+minWidth) ops column

#### Scenario: Verb glyphs stay worklist-exclusive
- **WHEN** any other console page renders ConsoleActions
- **THEN** its verbs' glyphs are unchanged (the swapped verbs are used by the worklist only)

### Requirement: Worklist List Type Scale

The worklist table's patient cell name SHALL ride 18px/500, and the 检查类型 cell SHALL ride 26px/600 (primary hue @ 30% alpha unchanged). This scale is the worklist table's own (the registration mirror is explicitly NOT touched this round — user ruling 2026-12-07).

#### Scenario: Patient name and modality tag sizes
- **WHEN** a row renders
- **THEN** the patient cell's name span carries fontSize 18 / weight 500
- **AND** the `data-modality-tag` span carries fontSize 26 / weight 600
