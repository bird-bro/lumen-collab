# Spec Delta

## ADDED Requirements

### Requirement: Multi-Report Instance Tabs

The US report workbench SHALL render one tab per report instance of the entered order
(from the enter bundle: existing content rows and empty-skeleton rows alike), keyed by
`repId`, with the tab label showing the row's covered exam item names. Writing,
draft autosave, submit, print and per-row reads address ONE repId against the
repId-pathed endpoints; the order-level semantics stay as specified: the enter lock
is order-scoped (lock-conflict rendering unchanged), the order completes only when
the last unsigned tab submits (the aggregated-completion transition surfaces through
the same status channels), and abandon is offered only while NO row is 已出 — when
any row has signed, the abandon affordance is disabled with the server refusal
rendered verbatim if invoked. Existing per-tab writing semantics (three-block paper,
autosave, sign strip, print tile, templates) are unchanged; each tab is one report
instance of the existing requirements. Shared station components carry the
implementation; the endo/radiology workbenches mirror it through those components
(department isolation — no cross-department code).

#### Scenario: Entering a split order renders one tab per item

- **WHEN** the operator enters an order whose report partition has K ≥ 2 rows
- **THEN** the workbench renders K tabs labeled by each row's covered items, the
  active tab showing that row's content (written rows) or the empty skeleton
  (unsigned rows)

#### Scenario: Writing is scoped to the active tab

- **WHEN** the operator edits, autosaves or submits the active tab
- **THEN** the requests path by that tab's repId and the other tabs' content is
  untouched

#### Scenario: The order completes at the last tab

- **WHEN** the operator submits the last unsigned tab of the order
- **THEN** the order-level completion state arrives (status channels unchanged) and
  the workbench switches to the completed/print view

#### Scenario: Abandon follows the any-ISSUED guard

- **WHEN** no row of the order is 已出
- **THEN** the abandon affordance is offered as today and releases the order lock
- **WHEN** at least one row is 已出
- **THEN** the abandon affordance is disabled; invoking it (stale UI) renders the
  server refusal verbatim and the workbench stays open

### Requirement: Pre-Writing Partition Controls

The workbench SHALL expose split/merge controls for the order's report partition
(EIS MergeReport.vue analog on the writing surface header — a 合并报告 switch with a
sibling-row selection dialog), enabled ONLY inside the pre-writing window: the
controls render while every row is an empty unsigned skeleton and no order lock
conflict exists, and are hidden otherwise. Merge posts the kernel merge endpoint with
the kept repId + absorbed repIds (a full-select dialog over the sibling rows, 全选
included); split posts the split endpoint for the kept repId. Both refresh the tab
set from the re-enter bundle after success (EIS: the switch state rides the same
refresh). Server refusals (outside the window) render verbatim.

#### Scenario: Merge collapses the tabs

- **WHEN** the operator merges all sibling rows into the current tab inside the
  pre-writing window
- **THEN** the merge request posts with the kept repId and absorbed repIds, and the
  refreshed tab set shows one tab covering all items

#### Scenario: Split expands the current tab per item

- **WHEN** the operator splits the current tab inside the pre-writing window
- **THEN** the split request posts for that repId and the refreshed tab set shows one
  tab per item

#### Scenario: Controls hide outside the pre-writing window

- **WHEN** any row of the order holds content beyond the empty skeleton or is 已出
- **THEN** the split/merge controls are hidden (the header renders without them)
