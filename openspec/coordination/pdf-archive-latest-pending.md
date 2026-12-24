# Coordination: pdf-archive-latest-pending

> Cross-stack parent. Shared design/decisions + per-stack change registry.
> Per-stack changes are soft-tagged via `openspec new change <name> --goal "pdf-archive-latest-pending"`.

## Why

The preview dialog's 下载 PDF entry reads `GET /pdf-archive/latest` exactly twice (dialog open,
right after the print POST resolves) and never again. The archive pipeline is async (after-commit
render), so both reads land inside the PENDING window: the read answers the newest ARCHIVED row —
the PREVIOUS version — and the dialog pins that URL forever. Deterministic repro: sign (v1
archived) → 修改报告 recall → edit → 完成+打印 in the dialog → download hands out the stale v1
file. The DB state is correct; the read semantics + the one-shot frontend read are wrong.

## Shared Design

- **Contract change** (`GET /api/v1/us/reports/{orderId}/pdf-archive/latest`): answers the newest
  version row of ANY archive status (PENDING / ARCHIVED / FAILED), newest by `version` desc:

  | newest row status | response face |
  |:--|:--|
  | ARCHIVED | `{version, archiveStatus: 'ARCHIVED', pdfUrl, generatedTime}` (today's face) |
  | PENDING | `{version, archiveStatus: 'PENDING', pdfUrl: null, generatedTime}` |
  | FAILED | `{version, archiveStatus: 'FAILED', pdfUrl: null, generatedTime}` |
  | no rows (never signed) | null carrier (unchanged) |

  `pdfUrl` becomes nullable and comes from the NEWEST row only — an older ARCHIVED version is
  never substituted for a PENDING/FAILED newest row.
- **Download-entry rule (user ruling 2026-12-10)**: 下载 PDF shows ONLY when the newest row is
  ARCHIVED (and the report is COMPLETED/PRINTED). A PENDING newest hides the button; a FAILED
  newest hides it too — an older version's PDF is stale content, never offered as a fallback.
- **Web waiting behavior**: the dialog treats PENDING as "render in flight" and polls the same
  read (1s interval, 15 polls cap), settling on ARCHIVED (button appears with the fresh URL),
  FAILED or timeout (button stays hidden; reopening the dialog re-checks honestly). The poll
  covers both entry moments (dialog open; the print POST's immediate re-read) with ONE helper.
- **Out of scope**: print-log/latest (dormant archive face unchanged), the workbench outside the
  dialog, the archive pipeline itself, prior-version immutability.

## Decisions

- FAILED newest hides the download instead of falling back to the older ARCHIVED version's URL —
  a stale-content file is worse than no file (medical semantics; user ruling 2026-12-10).
- Poll cap 15 × 1s then hide — the async render normally settles in seconds; a capped poll keeps
  the dialog from hanging on a wedged sidecar (design default, user-approved 2026-12-10).

## Change Registry

| Stack | Change | Status | Verify |
|:--|:--|:--|:--|
| backend | pdf-archive-latest-pending | archived (2026-12-11, b67a597) | PASS |
| frontend | pdf-archive-latest-pending-web | archived (2026-12-11, c0869da) | PASS |

## Gate

Verify each stack independently. When ALL registered changes have an acceptable verify credential
(`PASS`, or user-confirmed `PASS_WITH_ISSUES`), preflight all credentials and batch-archive them.
