# Design

## Context

- `TemplatePanel` renders the antd Tree with `defaultExpandAll` — rc-tree 5.13.1
  applies it only at mount (`Tree.js:1096`, the `!prevProps` branch) and the tree
  mounts with empty data while loading, so the panel actually renders fully
  collapsed; search filters `treeData` without expanding ancestors, so matches
  hide inside closed folders. The controlled rework removes the latent defect and
  adds the anchor-driven expansion from `us-template-body-expand-sev`.

## Goals / Non-Goals

**Goals:** deterministic expansion rules in one pure helper; honest degrade; no
change to the apply verbs or row chrome (the 2026-12-07 rulings stand).

**Non-Goals:** personal-scope anchors; backend changes; restyling the tree rows;
touching the queue rail or report actions.

## Decisions

- **D1 Controlled `expandedKeys` derived by a pure helper**
  `deriveExpandedKeys(tree, anchorKeys, keyword)`:
  1. keyword non-empty → every folder key present in the FILTERED tree (search
     auto-expands matches);
  2. else anchorKeys (intersected with the tree's keys) non-empty → those keys;
  3. else → the TOP-LEVEL folder keys only (one level — user ruling 2026-12-21:
     顶层目录各展开一层, the second level shows collapsed).
  Manual toggles ride `onExpand`; the derivation re-runs when tree / anchorKeys /
  keyword / scope change (an order switch resets manual expansions — the next
  report re-derives; the route-remount behavior makes this the common path).
- **D2 Keys ride a sibling fetch, not the tree payload** — the page calls
  `listTemplateExpandKeys(orderId, 'US')` alongside the tree load; degrade → []
  → fallback. The personal scope never fetches keys.
- **D3 Directory drawer gains the 部位分组 → 检查部位 cascade (公共 scope only)** —
  extends the 2026-11-18 "hierarchy only" ruling; the exam-item drawer's cascade
  pattern (a flat body list is unreadable against a grouped 部位字典, user ruling
  2026-12-22): the group select offers the modality's enabled groups, the body
  select lists the chosen group's enabled parts (sub-parts indented, exam-item's
  full-width-space indent); editing an anchored folder resolves the stored body's
  group via `getExamBody`; saving/clearing writes `bodyId` through the existing
  create/update bodies (the group select is UI-only); the 个人 scope hides both
  fields (anchors are public-only server-side).
- **D4 Anchor echo** — the folder tree row shows a muted `· bodyName` after the
  name (server display-resolved `bodyName`, the no-client-join convention).

## Risks / Trade-offs

- [Keyword typing overrides manual expansions] → accepted: re-typing is rare and
  the tree returns to rule-driven state on clear.
- [The keys call adds one request per report open] → tiny read; skipped for the
  personal scope; Feign degrade answers empty without surfacing an error state.
- [Admins bind nothing → fallback everywhere] → the fallback is the user-picked
  one-level rule, useful on its own.

## Migration Plan

- Ship after the sev contract is user-verified (no-mock ruling: the page builds
  against the REAL backend).

## Open Questions

- None.
