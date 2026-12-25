# Proposal: workstation-shell-shared-web

## Why

The ENDO workstation will use the same registration desk and work-list interaction patterns as the
US workstation. Today those patterns are embedded in two large US page modules. Stage A extracts
them into shared, modality-parameterized components so the future ENDO pages can mount them by
configuration instead of copying behavior.

## What Changes

- Add a shared station-shell component area under `lumen-web/src/components/station/`.
- Extract the US registration page's UI, state flow, query/filter handling, saved queries, column
  preferences, form/edit surface, and actions into a shared registration station component.
- Extract the US work-list page's query zone, status chips, table, column settings, saved queries,
  and actions into a shared work-list station component.
- Introduce typed station configuration for station code, saved-search keys, column-persistence
  keys, permission tokens, dictionary ids, report-status bridge, labels, and the existing typed
  API adapter.
- Preserve the US pregnancy/HIS extension as a US-supplied extension slot; the shared shell does
  not know US-specific fields.
- Reduce `pages/us/registration` and `pages/us/worklist` to thin configured wrappers while
  preserving their route imports, default exports, and existing named exports used by tests.
- Move or adapt the existing US page tests with the shared components while keeping the US route
  wrappers as behavior anchors.

This is a behavior-preserving extraction. It adds no API endpoint, route, permission, or data
source.

## Capabilities

### New Capabilities

- `web-station-shell`: the shared, parameterized registration and work-list station components
  consumed by department route modules.

### Modified Capabilities

(none — current US behavior and routes remain covered by `web-us-station`)

## Impact

- **Code**: `lumen-web/src/components/station/**`; thinning of
  `lumen-web/src/pages/us/registration/index.tsx` and
  `lumen-web/src/pages/us/worklist/index.tsx`; no transport rewrite.
- **API**: none. The shared components consume the existing typed `src/api/us-orders.ts` through
  an adapter; the dev server continues to use the real unified backend.
- **Data**: none. Existing saved-search and column-preference keys stay unchanged.
- **Tests**: existing US page tests remain the parity authority; add station-boundary tests for
  the configuration seam and absence of US literals in shared components.

## Affected Stacks

- single-stack: lumen-web

## Depends-On

- `endo-workstation` coordination
- coordinates with `workstation-station-kernel-sev`; no source dependency on backend A

## Scope

- In scope: registration and work-list extraction only, their configuration seam, test relocation,
  and behavior-parity verification.
- Out of scope: the report workbench, ENDO routes, new APIs, permissions, dictionary ids, route
  layout changes, visual redesign, report-status semantics, and any backend code.

## Success Criteria

- US routes render the same compact/wide registration and work-list behavior through shared
  components.
- Shared station components contain no hard-coded `us:order:*` permissions, `/api/v1/us` endpoint
  paths, US dictionary ids, or US saved-search/column keys.
- Existing US registration/work-list tests pass unchanged at the route-wrapper import level.
- `cd lumen-web && pnpm test` and `cd lumen-web && pnpm build` exit 0.

## Constraints

- Existing page edits do not create a new visual prototype; this is a byte-faithful refactor.
- Use AntD 5, design tokens, function components/hooks, TypeScript strict mode, and kebab-case
  files.
- Do not invent endpoints or move transport into components; inject the existing typed API
  clients.
- The US extension block stays US-owned; the shared component supports only an optional extension
  slot.

## Risks

- The two page modules are large, so extraction can accidentally change state timing → migrate in
  small batches and run the page tests after each batch.
- Shared-component abstraction can overgeneralize US-specific fields → keep the extension slot
  narrow and defer ENDO-only fields to the ENDO report stage.
- Test imports can break during relocation → preserve public wrapper exports and re-export shared
  helpers where tests currently rely on them.
