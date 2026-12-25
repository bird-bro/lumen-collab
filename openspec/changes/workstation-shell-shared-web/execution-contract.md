# Execution Contract

> LoopForge workflow bridge. No implementation without an approved contract.
> guard.sh enforces this: proposing->applying transition checks contract existence + freshness.

## Intent Lock

- **Change name**: workstation-shell-shared-web (Stage A frontend of endo-workstation)
- **Problem to solve**: the ENDO workstation must reuse the US registration-desk and work-list
  interaction patterns without copying them; extract both into shared, modality-parameterized
  components under `src/components/station/`.
- **In scope**: shared registration + work-list station components; typed station configuration
  (station code, saved-search key, column-persistence key, permission tokens, dictionary ids,
  report-status bridge, labels, optional extension slot); API adapter boundary over the existing
  typed `src/api/us-orders.ts`; US wrappers reduced to thin configured wrappers; test relocation
  with wrapper-import compatibility; station-neutrality checks.
- **Out of scope**: report workbench, ENDO routes/fields, new APIs/permissions/dictionary ids,
  route layout changes, visual redesign, report-status semantics, mock layer, any backend code.

## Approved Behavior

- **Approved requirements summary**: see `specs/web-station-shell/spec.md` (ADDED: shared
  registration station component, station-neutral configuration, optional extension slot, shared
  work-list component, US route wrapper compatibility).
- **Key scenarios**: `/us/registration` and `/us/worklist` mount the shared components with US
  configuration; visible behavior/permissions/vocabularies/persistence keys unchanged; shared
  sources contain no US permission family/endpoint path/dictionary id/persistence key; US
  pregnancy/HIS extension renders through its own slot; no-slot departments render no extension
  fields and submit no extension data; existing route tests keep importing the wrappers and
  named helpers; route keys stay stable.
- **Acceptance checks**: no US literals in shared component sources; US route wrappers are thin;
  `pnpm test` and `pnpm build` exit 0.

## Design Constraints

- **Architecture constraints**: D1 layout `src/components/station/{registration-page,
  registration-edit-form, worklist-page, station-config}.tsx` (kebab-case); D2 typed
  `StationRegistrationConfig` / `StationWorklistConfig`, no route-string inference; D3 API
  adapter injected by the wrapper (no transport in components, no direct US API imports in
  shared files); D4 narrow extension slot (no generic field dictionary); D5 route-wrapper
  imports stable + source-level neutrality checks.
- **Interface constraints**: behavior-preserving byte-faithful refactor — no visual redesign;
  existing saved-search/column keys unchanged; default exports and test-facing named exports of
  the two page modules preserved.
- **Dependency constraints**: AntD 5 + design tokens + function components/hooks; TypeScript
  strict; dayjs zh-cn registration untouched; no new runtime dependencies.
- **Data constraints**: none (no schema/API/data change; persistence keys unchanged).

## Task Batches

### Batch 1 — Shared shell foundation (tasks 1.1, 1.2)
- **Goal**: typed config/adapter types + station-neutrality tests.
- **Completion criteria**: TypeScript compiles; neutrality checks FAIL before extraction (RED),
  pass once the shared files are extracted.

### Batch 2 — Registration extraction (tasks 2.1–2.3)
- **Goal**: shared registration component + optional extension slot + thin US wrapper.
- **Completion criteria**: registration page tests pass after each extraction batch; wrapper
  preserves default export + named exports; extension request/view shape unchanged.

### Batch 3 — Work-list extraction (tasks 3.1, 3.2)
- **Goal**: shared work-list component + thin US wrapper.
- **Completion criteria**: work-list tests pass; route import preserved.

### Batch 4 — Regression and boundary verification (tasks 4.1, 4.2)
- **Goal**: no duplicate implementations; boundary proofs; full suite + build.
- **Completion criteria**: no station literals in shared shell files; `pnpm test` + `pnpm build`
  exit 0, recorded in `verify.md`.

## Test Obligations

- **Behaviors requiring failing-test-first**: station-neutrality source checks (1.2 — RED while
  US literals remain in the future-shared files); wrapper-compatibility import checks.
- **Required edge cases**: extension slot omitted → no extension controls/payload; saved-search
  and column-preference keys unchanged after extraction.
- **Regression-sensitive areas**: US registration/work-list page suites (the parity authority);
  hook ordering and submit timing (extract in small batches, run page tests after each batch);
  vitest/jsdom house quirks (picker Enter submit, overlay unmount, Select textContent substring,
  month-end date bombs).

## Verification Budget

- **Required verification**: per-batch affected page tests; full `pnpm test` + `pnpm build` at
  4.2 with verify.md record (the frontend agent runs its own build/vitest — house rule).
- **Optional checks**: none beyond contract.

## Execution Mode

- **Mode**: `Inline`
- **Selection rationale**: single-agent extraction with test-governed batches; the existing page
  suites are the parity authority, no subagent dispatch needed.

## Verification Dimensions

| Dimension | Status | Findings |
|:--|:--|:--|
| Completeness | Pending | - |
| Correctness | Pending | - |
| Coherence | Pending | - |

**Overall**: Pending

## Review Gates

- **Mandatory review points**: after Batch 2 (registration extraction diff vs WHEN/THEN); after
  Batch 4 (boundary scan + suite/build evidence before apply completes).
- **Blocking categories**: any US literal in shared sources; wrapper public-export change;
  behavior drift caught by page suites.

## Escalation Rules

- **When to rewind to proposing**: new scope appears; key design assumption wrong; interfaces
  change materially.
- **When NOT to continue**: contract intent lock no longer matches proposal scope.
