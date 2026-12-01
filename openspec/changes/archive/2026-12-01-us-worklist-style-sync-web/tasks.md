# Tasks: us-worklist-style-sync-web

- [x] 1. Tests first (red)
  - [x] 1.1 Stripe grammar test: the REGISTERED row rides the dict-1031 hue bar
        (`tr[data-stripe="blue"]` + the first-cell 3px bar); a CANCELLED row renders
        `data-stripe="hatch"` with the row dimmed 0.55.
  - [x] 1.2 Outlined source tag test: the 门诊 instances (patient line 2 + the 来源
        column) ride the outlined chrome — colored text + matching border + 20px tall;
        row 2 (no source) keeps the em dash.
  - [x] 1.3 Empty-state copy test: a zero-row table renders 暂无诊断单 (the 当日 prefix
        retired with the registration unification).
- [x] 2. Implement (green)
  - [x] 2.1 `src/pages/us/worklist/index.tsx`: the SOURCE_TAG_HUE map + the outlined
        `sourceTag` port; apply at patient line 2 + the 来源 column.
  - [x] 2.2 The stripe grammar: `rowStripe` helper + the first-cell 3px bar +
        `tr data-stripe`/opacity anchors.
  - [x] 2.3 The patient line-2 急 chip wraps `Tooltip` (add the antd import).
  - [x] 2.4 Empty-state copy 暂无诊断单; header comment notes the 2026-12-01 sync.
  - [x] 2.5 Follow-up (user review round 2): ONE rail card — the three bandSurface
        cards merge into the `data-rail-card` surface (tinted head / white query zone
        / table area / pager foot, hairline dividers; bandSurface retired).
  - [x] 2.6 Follow-up: the action cell moves AFTER the extras block (the registration
        DOM order — collapsed = after the six fields, expanded = last).
  - [x] 2.7 Follow-up: the auto-refresh switch rides the tinted head right of the
        chips (default ON) + the 30s interval effect re-running page + meter (the
        registration interval's verbatim mirror; NOT clock-tested — parity with the
        idiom source's coverage, declared in the proposal).
  - [x] 2.8 Follow-up tests: the rail-card structure test, the switch default-ON/toggle
        test, the action-cell-last test (page file 14/14).
- [x] 3. Verify
  - [x] 3.1 Page file green (11/11 round 1, red first at 3 failed / 8 passed; 14/14
        after the follow-up); `pnpm build` (tsc) green. Full suite: 615 passed / 2
        failed — BOTH pre-existing from the parallel session's uncommitted in-flight
        work (hex-scan trips on the registration SOURCE_TAG_HUE literals at
        registration:1595/1599/1601 BEFORE my file's mirror copies; the layout
        register-icon test expects the RCP form-line path the in-flight
        ops-icons/BasicLayout swap hasn't landed). Stash-check evidence: with the
        working tree stashed both files pass 24/24. My file rides the same
        user-picked literal pattern (the D5 mirror) — the hex-discipline disposition
        belongs to the session that introduced it.
  - [x] 3.2 User visual confirm (received 2026-12-01) → archive `--skip-specs` + manual
        § Worklist Page prose sync (the rail-card anatomy, the action-cell placement,
        the auto-refresh switch, the stripe grammar + the outlined source tag + the 急
        tooltip, with the synced-from note).
