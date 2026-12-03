# Spec Delta — web-system-console

## MODIFIED Requirements

### Requirement: Report Template Page

The console SHALL render the 报告模板 page (component `setting/rep-template/index`)
with a 公共/个人 Segmented scope switch (radio options) above the left folder/tree —
检查类型 select + 新建目录 in the tool row; the left tree renders DIRECTORIES ONLY
(2026-11-20 ruling: template leaves never render on the left — templates are
managed in the right table), directory nodes carry 新建子目录/编辑目录/删除节点.
The right pane keeps the paged template table (模板名称 / 影像学表现 / 影像意见)
under the selected node with the name-filter tool row; its 操作 column SHALL ride
the shared console-table chrome: icon-only row verbs 编辑 / 删除 gated by the
scope-keyed family (删除 carrying the delete glyph), with the refresh affordance
pinned to the right edge of the 操作 header re-running the current page query.
Template authoring is DUAL-FORM (2026-11-18 ruling): the 添加模板 / 编辑 surface
carries a 简单模板/分节模板 mode — BOTH modes share the SAME 影像学表现/影像意见
textareas reading/writing the prose columns (rep-temp-content-v3
2026-12-03: every template has exactly one 所见 + one 意见 regardless of form — the
pair is form-independent); 分节模式 opens the WIDE drawer rendering the
section cards FIRST with the shared pair inputs BELOW them (节区 → 表现 → 意见 —
the report paper's three-block order, order ruling 2026-12-03)
(each card: the 节名 edited IN PLACE inside the card head — a borderless
input carrying the example placeholder 节名（如：心腔、肝脏）with the gray
positional 节 N tag beside it; 测量项 row editor 项目/单位/正常范围 with add/remove (user ruling 2026-11-20 follow-up: the row field reads 项目, ex-名称)
— the 项目 code input is RETIRED, the code rides a nullable passthrough so legacy
rows keep theirs across the full-replace PUT; the per-section 所见 textarea is
RETIRED (v3 sections carry no prose); the verbs 折叠/
展开, 删除节, 删除测量项, 添加测量项 rendered ICON-ONLY with their aria-labels).
The former bottom 影像意见 block writing `content.impression` is RETIRED — the
意见 rides the shared pair input. The template
drawer width is FIXED at 960px (2026-11-19 ruling) — switching the mode never
resizes it. The 测量项 正常范围 editor is the v2 UNION editor
(rep-temp-normal-range): a per-row Select (区间/文本; user ruling 2026-11-20 —
ex-Segmented) — 区间 renders min/max InputNumbers (decimals allowed; a blank end
is a single-sided open interval) and 文本 renders a ≤64-char input; serialization
ALWAYS writes content version 3 (rep-temp-content-v3: sections carry name +
measures only, no prose keys) — 区间 with both ends empty serializes
`normal: null`, 区间 with at least one end serializes `{kind:'range',min,max}`,
文本 non-empty serializes `{kind:'text',text}`; the editor backfills the select
and inputs from the row's stored `kind` (no v1/v2 prose branch exists after the
server migration); submitting min > max is blocked client-side with a field-naming
message and NO request is issued. Converting 简单 → 分节 keeps the finding/
impression pair UNTOUCHED (both modes share the columns — the former
表现→首节所见 / 意见→content.impression mapping is retired) and starts an EMPTY
sections skeleton; converting 分节 → 简单 is
REFUSED with a warning (sections would be dropped). For structured rows the
right table's 表现 cell renders the row's finding column text UNIFORMLY with
simple rows — the former 「N 节 · M 项」 summary RETIRES (表现列全文 ruling
2026-12-03 — structured rows carry the pair too) — and the 意见 cell renders
the row's impression column. 添加模板 warns 请先选择目录 when no directory is
selected. Private-scope writes use the real owner binding; the page never offers
another user's private rows. Scope-keyed perm families gate the page
(2026-11-19 ruling): the Segmented 公共 option renders ONLY for users holding
`setting:temp:public:list` — without it the page is a personal-template library
defaulting to the 个人 scope; the default scope is 公共 only when
`setting:temp:public:list` is held; and EVERY template action
(新建目录/新建子目录/编辑目录/删除节点/添加模板/表格编辑与删除) keys its
`hasPerm` check on the CURRENT scope — 公共 scope consults the
`setting:temp:public:*` family, 个人 scope the base `setting:temp:*` family.

<!-- synced from: rep-template-structured-content 2026-11-19 -->
<!-- synced from: rep-temp-scope-perms 2026-11-19 -->
<!-- synced from: rep-temp-normal-range-web 2026-11-19 -->
<!-- synced from: rep-temp-ops-chrome-web 2026-11-20 (the right-table 操作 column rides the shared console chrome: actions/onRefresh — the refresh glyph pinned to the 操作 header's right edge, 删除 carrying the delete glyph) -->
<!-- synced from: rep-temp-tree-dirs-only-web 2026-11-20 (the left tree renders DIRECTORIES ONLY: template leaves pruned at load — templates are managed in the right table) -->
<!-- synced from: rep-temp-normal-kind-select-web 2026-11-20 (the measure row's 正常范围 kind control is a per-row Select 区间/文本 — user ruling ex-Segmented; union semantics unchanged) -->
<!-- synced from: rep-temp-section-title-echo-web 2026-11-20 (section card titles echo the typed 节名 — 节名未填 while empty, gray 节 N tag kept; prototype 拍板点 1) -->
<!-- synced from: rep-template-ux-polish-web 2026-11-20 (ux-polish batch: 预览→footer-button modal, card verbs icon-only, 节名 edits in place in the card head ex-title-echo, 项目 code input retired, 节所见→影像所见→所见, 影像学意见→影像意见; sev pair relaxes code to optional) -->
<!-- synced from: rep-temp-section-label-web 2026-11-20 (the per-section findings label renames AGAIN: 影像所见→所见 — a section may itself be named 影像所见; the body label must not read as a second section name) -->
<!-- synced from: rep-temp-preview-measure-table-web 2026-11-20 (the measure row editor field renames 名称→项目) -->
<!-- synced from: rep-temp-content-v3 2026-12-03 (content v3: the pair inputs ride BOTH modes reading the columns — 分节模式 renders 节区 first with the pair BELOW it, the paper's three-block order; per-section 所见 textarea retired, bottom 影像意见 block retired ex-content.impression, conversion maps nothing, right-table 表现/意见 cells read the columns UNIFORMLY — the 「N 节 · M 项」 summary retires, serialization pins version 3) -->

#### Scenario: Tab toggle switches scope without cross-leak

- **WHEN** the user switches from 个人 to 公共 scope
- **THEN** tree and table reload with type=1 data, and switching back reloads the
  user's own type=2 tree

#### Scenario: Directory node creates a child directory

- **WHEN** the user uses a directory node's 新建子目录 action
- **THEN** the directory drawer opens pre-bound to that node in the 上级 select
  and saving shows the new directory in the left tree

#### Scenario: Tree renders directories only

- **WHEN** the tree renders for the selected 检查类型 and scope
- **THEN** only directory nodes (flag=0) appear — template leaves never render
  on the left (templates are managed in the right table's 操作 column)
- **AND** the auto-anchored selection is the first directory, so 添加模板 is
  usable without a manual pick

#### Scenario: 公共 option hidden without the public list perm

- **WHEN** a user without `setting:temp:public:list` opens the page
- **THEN** the Segmented shows only the 个人 option, the initial scope is 个人
  (no 公共 tree/table request is issued), and the page reads as a personal
  template library

#### Scenario: 公共 scope actions consult the public family

- **WHEN** a user holding `setting:temp:public:list` but neither
  `setting:temp:public:create` nor `setting:temp:public:update` switches to the
  公共 scope
- **THEN** the tree/table read fine while 新建目录/新建子目录/添加模板/编辑
  affordances are hidden — and the same affordances reappear on the 个人 scope
  when the base family is held

#### Scenario: 个人 scope actions keep the base family

- **WHEN** a user holding the base family (no public family) works on the 个人
  scope
- **THEN** 新建目录/新建子目录/添加模板/编辑/删除 all consult
  `setting:temp:*` and behave exactly as before this change

#### ~~Scenario: Card title echoes the typed 节名~~

*Deprecated 2026-11-20 — superseded by the 「节名 edits in place inside the card
head」 scenario below (rep-template-ux-polish-web: the title-echo rendering and the
standalone body row are retired — the 节名 edits directly inside the card head).
Body preserved for history.*

- **WHEN** the user types a 节名 into a section card (and while the card is empty)
- **THEN** the card title shows the typed name live — the gray positional 节 N
  tag stays beside it for reference; an empty card shows 节名未填 until filled
  (the 节名-required save guard is unchanged)

#### Scenario: 节名 edits in place inside the card head

- **WHEN** the user types a 节名 into a section card's head input (and while the
  card is fresh)
- **THEN** the borderless head input carries the example placeholder and the
  gray 节 N tag stays beside it; no standalone 节名 row renders in the card
  body (the 节名-required save guard is unchanged)

#### Scenario: 区间 normal serializes the v2 range variant

- **WHEN** the user switches a measure row to 区间, enters min 19 / max 40 (and in
  another row leaves max blank with min 3)
- **THEN** the saved content carries `{kind:'range',min:19,max:40}` and
  `{kind:'range',min:3,max:null}` at version 3 (the normal-range v2 UNION shape is
  unchanged — the name rides the normal-range v2 ruling, the content version moves to 3)

#### Scenario: 文本 normal serializes the v2 text variant

- **WHEN** the user switches a measure row to 文本 and enters 阴性
- **THEN** the saved content carries `{kind:'text',text:'阴性'}`

#### Scenario: Empty normal serializes null

- **WHEN** a measure row's 区间 inputs are both left empty
- **THEN** the saved content carries `normal: null` for that measure

#### Scenario: Inverted range is blocked client-side

- **WHEN** the user enters min 40 / max 19 and submits
- **THEN** the submit is blocked with a message naming 正常范围 and no create/update
  request is issued

#### Scenario: Backfill reads the stored kind

- **WHEN** the user edits a structured row whose measure carries a text variant
- **THEN** the row editor's kind select shows 文本 with the stored text input; a
  range variant row shows 区间 with the stored ends

#### Scenario: 操作 header carries the refresh affordance

- **WHEN** the right template table renders
- **THEN** the 操作 header shows the refresh glyph at its right edge and 删除
  carries the delete glyph (编辑 the edit glyph)
- **AND** clicking the refresh re-runs the current page query (current scope,
  directory, name filter, page)

#### Scenario: Sectioned drawer edits the shared pair

- **WHEN** the user opens a structured template's 编辑 drawer
- **THEN** the drawer shows the 影像学表现/影像意见 textareas (carrying the row's
  pair texts) BELOW the section cards (节区 → 表现 → 意见), and the cards carry NO
  per-section 所见 input and NO bottom 影像意见 block exists

#### Scenario: Conversion keeps the pair and starts an empty skeleton

- **WHEN** the user converts a simple template to 分节模板
- **THEN** the finding/impression texts stay exactly as typed and the content
  starts as an empty sections skeleton (no 表现→首节所见 mapping, no
  content.impression write)

#### Scenario: Structured row rejects v2-shaped content on save

- **WHEN** a save serializes the sectioned draft
- **THEN** the content body carries version 3 and sections of name + measures only,
  and a hand-crafted v2-shaped body (a section finding key or a top-level
  impression key) is rejected by the server naming the field

### Requirement: Template Placeholder Convention and Live Preview

The 报告模板 editing surface SHALL keep storage PLAIN TEXT and own all
report-shape treatment at the render layer. The 【左|右】 delimited token
(doctor-typed; | separates quick-pick candidates; the whole bracket is
replaced with the actual finding at report time; an unpaired 【 degrades to
literal text) SHALL highlight with the warning-class amber tint (`.rep-ph`)
in the 报告预览 modal and in the right table's prose 影像学表现/影像意见
cells. The 报告预览 SHALL be an ON-DEMAND modal — the template drawer's
footer carries a 预览 button summoning it (the always-on bottom block is
retired, ux-polish 2026-11-20); the modal renders the current draft — one
paragraph per line with a 2em first-line indent (the print shape) and, in
分节模式, the B-form mini measure table per section followed by the 影像学所见
paragraphs and the 影像学意见 paragraph (the report paper's three-block order;
the per-section 所见 paragraphs are retired — v3 sections carry no prose,
rep-temp-content-v3 2026-12-03) — the 检验报告 TWO-UP
layout: each table row carries TWO 项目 / 结果 / 参考范围 / 单位 groups
(in that exact column order) separated by the ONE center vertical rule
(rep-temp-preview-measure-table-web 2026-11-20: the table draws its outer
frame + row lines + the center rule in the standard border token —
表格线要明显 — while every OTHER vertical column line is suppressed; the
HEADERS render CENTERED; the unit stays a SEPARATE column since complex
English units like g/l cannot fold into a header parenthesis; an odd measure
count leaves the second half blank; 结果 stays always — on the template —
the template carries the reference, the report carries the actual; 单侧开区间
`19 ~` / `~ 40`, both ends empty renders —). The 报告预览 modal body renders at a generous default
height (70vh, internal scroll). The 插入占位 affordances SHALL be retired outright
(rep-template-placeholder-insert-retire-web 2026-11-20: the card's and both
prose fields' buttons are gone — the token types by hand). The 影像学表现
textarea renders FOURTEEN rows (user ruling 2026-11-20 follow-up, 3→6→10→14 across the day; the
pair inputs are shared across both modes — the former per-section 所见 row count retires with it).
Save SHALL normalize leading whitespace per line on 影像学表现/影像意见 — the
indent belongs to the renderer, never the stored text.

<!-- synced from: rep-temp-placeholder-preview-web 2026-11-20 (the 【左|右】 placeholder convention: amber .rep-ph highlight, render-layer paragraph/indent treatment, save-time leading-whitespace normalization) -->
<!-- synced from: rep-template-ux-polish-web 2026-11-20 (报告预览 becomes an on-demand footer-button modal — the always-on bottom block retired) -->
<!-- synced from: rep-template-placeholder-insert-retire-web 2026-11-20 (插入占位 affordances retired outright — the 【左|右】 token types by hand) -->
<!-- synced from: rep-temp-section-label-web 2026-11-20 (影像所见 → 所见 across the per-section label/aria/placeholder and this requirement's wording) -->
<!-- synced from: rep-temp-preview-measure-table-web 2026-11-20 (the preview measure table lands its final shape: 检验报告 two-up layout — 项目/结果/参考范围/单位 ×2 per row, outer frame + row lines + ONE center rule, other verticals suppressed, centered headers, unit a separate column; modal body 70vh; 所见 textarea FOURTEEN rows) -->
<!-- synced from: rep-temp-content-v3 2026-12-03 (preview renders sections' tables then the shared pair paragraphs — per-section 所见 paragraphs retired; normalization covers the pair inputs only) -->

#### Scenario: Live preview renders the print shape

- **WHEN** the drawer's 影像学表现 carries two lines including a 【左|右】 token and
  the user clicks the footer 预览 button
- **THEN** the 报告预览 modal opens showing the token highlighted amber and each
  line as a paragraph with a 2em first-line indent
- **AND** in 分节模式 the modal renders each section's 节名 and mini measure table
  (reference range `19 ~ 40` for a two-sided band), followed by the 影像学所见
  paragraphs and the 影像学意见 paragraph

#### Scenario: Placeholder tokens highlight in the right table

- **WHEN** the template table renders a prose row whose 表现/意见 carries a
  token
- **THEN** the token renders highlighted inline (`.rep-ph`) within the cell

#### ~~Scenario: 插入占位 splices at the caret~~

*Deprecated 2026-11-20 — superseded by the retirement above
(rep-template-placeholder-insert-retire-web: all 插入占位 affordances are gone —
the 【左|右】 token types by hand). Body preserved for history.*

- **WHEN** the user clicks 插入占位 on an empty 表现 textarea and keeps typing
- **THEN** the token lands first and the typing continues right after it (the
  caret re-anchors after the token on the next frame)

#### Scenario: Save normalizes leading whitespace per line

- **WHEN** a save carries a line starting with full-width spaces
- **THEN** the stored prose drops them (the 2em indent is render-layer CSS)
