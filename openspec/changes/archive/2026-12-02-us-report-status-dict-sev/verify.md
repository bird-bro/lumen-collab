<!--
  Written by the verify step. This is the archive credential. Archive parses `overall`.
  Do not hand-edit; re-run verify to refresh. Keep it compact: no raw logs or source excerpts.
-->
---
verify:
  change: us-report-status-dict-sev
  date: 2026-12-02
  overall: PASS
  stacks:
    backend:
      L1: PASS
      L2: "4/4"
      L3: PASS
---

# Verification: us-report-status-dict-sev

Overall: **PASS**

## Stack Summary

| Stack | L1 Build | L2 Spec | L3 Tests | Log |
|:--|:--|:--|:--|:--|
| backend | PASS | 4/4 | PASS | logs/build-backend.log · logs/test-backend.log |

L3 scope note: the configured suite is the reactor-wide `./mvnw test -q`; this run scoped to
the affected module (`-pl lumen-system -am test` — 64 classes / 332 tests / 0 failures) because
the reactor's lumen-us module carries parallel-session in-flight code that is not this change's
surface (the shared-worktree discipline).

## Scenario Alignment

| Scenario | Status | Evidence |
|:--|:--|:--|
| The US catalog seeds five live rows | IMPLEMENTED | V59__report_status_dict.sql:30-52 (details 1032001-1032005, codes 103201-205, tags blue/amber/green/green/gray); test `usCatalogSeedsTheFiveReportStatesById` GREEN (ReportStatusDictCatalogTests.java:53); ledger MCP: 21 details, 1031 six labels unchanged |
| The endo and radiology catalogs seed the audit chain | IMPLEMENTED | V59__report_status_dict.sql:30-52 (1033001-1033008 / 1034001-1034008, tags blue/amber×4/green×2/red, no 待二审); tests `endoCatalogSeedsTheAuditChainById` / `radiologyCatalogSeedsTheAuditChainById` GREEN (ReportStatusDictCatalogTests.java:66,80) |
| The lookup serves the seeded catalogs by id | IMPLEMENTED | generic endpoint DictDetailController.java:114-116 (no per-catalog code); test asserts code+value+tag in sort order for 1032/1033/1034 |
| Re-run and operator edits survive | IMPLEMENTED | code-level evidence: ON CONFLICT (id) DO NOTHING (V59:28,52) + setval tails (V59:54-57) — the proven V52/V55 idiom; ledger state post-apply confirms single application; no dedicated replay harness (deliberate, the HERO over-defense bar) |

## Issues

- none blocking. (Scenario 4 rides code-inspection + applied-ledger evidence rather than a
  dedicated replay test — accepted at apply time, recorded here for the archive gate.)

## Next

- PASS -> archive `us-report-status-dict-sev` — deferred per the coordination gate until
  `us-report-status-dict-web` also verifies PASS, then batch-archive (coordination doc
  registry).
