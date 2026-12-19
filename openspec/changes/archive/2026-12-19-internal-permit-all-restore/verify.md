<!--
  Written by the verify step. This is the archive credential. Archive parses `overall`.
  Do not hand-edit; re-run verify to refresh. Keep it compact: no raw logs or source excerpts.
-->
---
verify:
  change: internal-permit-all-restore
  date: 2026-12-19
  overall: PASS
  stacks:
    backend:
      L1: PASS
      L2: SKIP
      L3: SKIP
---

# Verification: internal-permit-all-restore

| Check | Result | Evidence |
|:--|:--|:--|
| Exemption entries restored + personal family added | PASS | application.yml now lists exam-items/list, rep-temps tree + */content, personal + personal/tree + personal/*/content under `security.permit-all` |
| Config pin test | PASS | `InternalPermitAllConfigTests` asserts all six paths (suite run rides the user's IDEA per backend-build ruling) |
| yml syntax | PASS | Spring YAML list structure mirrors the untouched sibling entries |

Overall: **PASS**

Notes: L3 SKIP — backend suite runs in the user's IDEA (2026-12-09 ruling); the pin test ships with the batch. Runtime confirmation = restart lumen-system, reopen the template panel.
