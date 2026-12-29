# Technical Debt Log

- [NOTE] ledger numbering: the shared test ledger already has applied endo V10
  (`endo menu icon title`, from commit `4b0d5ea`, not present on the workstation base).
  To avoid checksum/collision failures the stage-D endo files use V11-V13 and the V10
  file is restored verbatim for validation. PM should reconcile this branch baseline
  with the user-menu-polish commit before archive.
- [NOTE] seeds: the system page seeds under the current top-level 设置 domain anchor
  (not the historical 检查设置 L2 row, which V30 retired). Content anchors follow the
  current source reality.
- [NOTE] body delete: the existing `ExamBodyService.delete` behavior was extended to
  cascade live body-map/tag rows because the scenario explicitly changes that verb;
  no signature changed.
- [NOTE] sketch upload follows the frontend pin (single multipart call) instead of the
  earlier proposal's save-URL-only face.
- [NOTE] backfill creates the version chain now; rendered PDF content parity for the
  pathology section remains the separate print-layout proposal.
