# Proposal: report-save-template-entry-slot

## Why
The archived `2026-12-30-report-save-template-to-panel` spec pins the save-as-template
entry to "the right end of the 公共/个人 Segmented row" — but that placement was trialed
and rejected during visual review (input suffix, panel footer, and 报告侧栏 rail item also
rejected). The user-confirmed resting place (2026-12-30) is the right end of the template
panel's search row. The spec must match the shipped code.

## What Changes
Spec-wording correction only — no code change. The "Personal Template Scope and Save
Action" requirement's entry sentence (and its absence-scenario) move from the Segmented-row
slot to the confirmed search-row right-end slot.

## Affected Stacks
- single-stack: lumen-web (spec delta only)

## Depends-On
- report-save-template-to-panel (archived 2026-12-30 — this corrects its merged wording)

## Scope
- In scope: `openspec/specs/web-us-station/spec.md` wording only (via delta)
- Out of scope: any code, the save modal, gating semantics (readOnly gate unchanged)

## Success Criteria
- The requirement describes the search-row right-end star and no longer mentions the
  Segmented-row slot; the absence scenario covers bench + rail.

## Constraints
- No implementation work — the committed code (d9c4e04) is already in the final form.

## Risks
- none — wording-only
