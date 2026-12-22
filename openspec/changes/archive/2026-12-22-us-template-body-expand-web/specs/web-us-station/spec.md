# Spec Delta

## MODIFIED Requirements

### Requirement: Template Tree and Apply

The right panel's template tree (公共/个人 tabs, search, folder/leaf structure) SHALL list
US templates from the aggregated report-template endpoint and SHALL expand under
controlled rules (us-template-body-expand 2026-12-21 — replacing the latent
`defaultExpandAll` mount-time no-op): with the order's expand keys present the tree
opens exactly the anchored folders (with their ancestors and child folders); without
them it opens every top-level folder one level (user ruling 2026-12-21); searching
auto-expands the matching branches. The personal scope is never anchor-driven (no
anchors exist there). 套用 rebuilds the section area
from the template content AND backfills the 影像学所见/影像学意见 textareas from the
template's finding/impression pair — applied DIRECTLY (覆盖前确认 retired
2026-12-07: the writing surface owns the result; the confirm-dialog wording below is
paid-off sync debt). 预览 opens the template's content read-only.

#### Scenario: Applying a template rebuilds the section area and backfills the pair after confirm

*Deprecated 2026-12-21 — superseded by the 「Applying a template rebuilds the section
area and backfills the pair directly」 scenario below (the overwrite-confirm modal
retired by the 2026-12-07 ruling; this delta pays off the stale confirm wording).
Body preserved for history.*

- **WHEN** the operator picks 套用 on a leaf template
- **THEN** a confirm dialog warns the section area AND the 影像学所见/影像学意见 texts will
  be overwritten; on confirm the paper's measure paragraphs re-render from the template
  skeleton (values cleared), findingsText/impression carry the template's pair, and the next
  autosave persists the rebuilt content

#### Scenario: Applying a template rebuilds the section area and backfills the pair directly

- **WHEN** the operator picks 套用 on a leaf template
- **THEN** the paper's measure paragraphs re-render from the template skeleton
  (values cleared) and findingsText/impression carry the template's pair with no
  intermediate confirm, and the next autosave persists the rebuilt content

#### Scenario: The public tree expands the order's anchored folder chain

- **WHEN** the report page loads the public tree with the order's expand keys
  non-empty
- **THEN** exactly the anchored folders start expanded — together with their
  folder ancestors and immediate child folders

#### Scenario: Without an anchor the tree expands top-level folders one level

- **WHEN** the expand keys are empty (no anchored folder matches, or the keys read
  degraded)
- **THEN** every top-level folder starts expanded one level and deeper nodes stay
  collapsed

#### Scenario: Search auto-expands matching branches

- **WHEN** the operator types into the template search
- **THEN** every folder surviving the filter starts expanded so matching leaves
  are visible without manual opening

<!-- synced from: us-template-body-expand-web 2026-12-21 (controlled expansion rules; confirm wording paid off) -->
