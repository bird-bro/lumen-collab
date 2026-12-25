# Design

## Context

`src/pages/us/registration/index.tsx` and `src/pages/us/worklist/index.tsx` contain the complete
station interaction model, including state, persistence keys, permissions, dictionary ids, API
calls, and US-specific extension rendering. The future ENDO pages need the same interaction model
without copying it.

## Goals / Non-Goals

**Goals:**
- Extract the two station surfaces without changing their behavior or routes.
- Define a minimal typed configuration seam and API adapter boundary.
- Keep station-specific extension UI outside the shared shell.
- Preserve existing tests as the behavior authority.

**Non-Goals:**
- No visual redesign or route reorganization.
- No generic report-workbench abstraction in stage A.
- No new API client or mock layer.
- No ENDO-specific fields.

## Decisions

- **D1 — Component layout**: use `src/components/station/` with `registration-page.tsx`,
  `registration-edit-form.tsx` when a split is needed, `worklist-page.tsx`, and a typed
  `station-config.ts`. Kebab-case filenames stay aligned with project conventions.
  - Alternative rejected: put components under `pages/shared`. Department-independent station
    components belong in the existing shared-component layer.

- **D2 — Configuration seam**: a `StationRegistrationConfig` and `StationWorklistConfig` carry
  station code, saved-search page key, column-persistence key, permission tokens, dictionary ids,
  report-status bridge, labels, and optional extension slot. Defaults are not guessed; every
  wrapper supplies its station values.
  - Alternative rejected: infer identity from route strings. Route identity is presentation, not
    permission or persistence identity.

- **D3 — API adapter**: the shared components receive an adapter object wrapping the existing
  typed `src/api/us-orders.ts` functions and types. The adapter is injected by the US wrapper;
  the future ENDO wrapper injects its own typed client. No transport logic enters components.
  - Alternative rejected: import US API functions directly in shared components. That would make
    the shell US-specific and hard-code station paths.

- **D4 — Extension slot**: registration accepts an optional extension render/config boundary for
  form fields and submit/amend/view data. The US wrapper supplies pregnancy/HIS fields. ENDO can
  omit it in stage B. This keeps the current US output shape without embedding department fields
  in the shell.
  - Alternative rejected: make a generic field dictionary now. It would invent an abstraction
    before the second extension requirement exists.

- **D5 — Test strategy**: keep route-wrapper imports stable, re-export shared helpers currently
  imported by tests, and add source-level station-neutrality checks. Existing page tests are not
  replaced by looser smoke tests.

## Risks / Trade-offs

- Large extraction can accidentally alter hook ordering or submit timing → extract in small
  batches and run the corresponding page tests after each batch.
- Config props can become too broad → start with only the values actually embedded in the two
  pages; do not pre-abstract the report stage.
- Helper re-exports may obscure ownership → keep them explicit and short.

## Migration Plan

1. Add the config/API-adapter types and station-boundary tests.
2. Extract registration and run registration tests.
3. Extract work list and run work-list tests.
4. Thin the wrappers, remove duplicate implementations, and run the full web suite/build.
5. Deploy after backend stage A verification; there is no data migration.
6. Roll back by reverting the stage-A frontend commits and redeploying the prior bundle.
