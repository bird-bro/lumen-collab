---
verify:
  change: pdf-archive-latest-pending-web
  date: 2026-12-11
  overall: PASS
  stacks:
    lumen-web:
      L1: PASS
      L2: "6/6"
      L3: PASS
---

# Verification: pdf-archive-latest-pending-web

## Stack: lumen-web

| Layer | Status | Detail |
|:---|:---|:---|
| L1 build | PASS | `pnpm build`; exit=0; logs/build-lumen-web.log |
| L2 spec | 6/6 | all scenarios IMPLEMENTED |
| L3 tests | PASS | `npx vitest run --no-file-parallelism` full suite 737/737, exit=0; logs/test-lumen-web.log |

## Scenario alignment (specs/web-us-station delta — Report Print Tile and Print View)

| Scenario | Status | Evidence |
|:---|:---|:---|
| Preview tile opens the print view without side effects | IMPLEMENTED | print-preview-dialog.tsx (printView read + iframe postMessage, preview path never calls print); test 'renders the renderer iframe...the print action never fires' |
| 打印 in 诊断中 compounds sign and print in one click | IMPLEMENTED | dialog autoPrint carry → runPrint POST (print-preview-dialog.tsx runPrint + autoArmed guard); tests assert ONE auto-run + onPrinted PRINTED chip patch |
| Print tile records the print | IMPLEMENTED | same runPrint path; test asserts print(33) recorded + toolbar reprint verb |
| Tiles stay disabled before signing | IMPLEMENTED | us-report-page.test.tsx workbench tile matrix suites green (unmodified restated scenario; download gated on COMPLETED/PRINTED + status in dialog) |
| 下载 PDF rides the latest archived version | IMPLEMENTED | fetchArchive fetch+poll (print-preview-dialog.tsx: ARCHIVED sets fresh url, PENDING clears + polls 1s×15); 4 new tests incl. the print-flow stale-url-vanish case |
| A failed newest archive keeps the download hidden | IMPLEMENTED | fetchArchive FAILED → archiveUrl stays null, loop stops; test asserts hidden despite older ARCHIVED version |

## Notes

- Full-suite parallel runs reproducibly fail ONE unrelated registration test
  (`us-registration-page.test.tsx` MATCHED identity backfill, 3/3 runs) — a worker-parallelism
  artifact of the known 带载抖动 family (vitest-jsdom gotcha #4): the file passes standalone
  (121/121) and the ENTIRE suite passes sequential (`--no-file-parallelism`, 737/737). Stale
  transform cache ruled out (cleared `node_modules/.vite`/`.vitest`, same repro). The parallel
  runs are kept as logs/test-lumen-web-parallel-artifact.log for the record; the sequential run
  is the L3 credential. No change code touches the registration domain.
- Affected suites earlier this session: print-preview-dialog 24/24 + us-report-page green;
  `pnpm build` green.

Overall: PASS
