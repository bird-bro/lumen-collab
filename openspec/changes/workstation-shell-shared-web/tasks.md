# Tasks

## 1. Shared shell foundation

- [x] 1.1 Add typed station registration/work-list configuration and API-adapter types under `src/components/station/`; verify TypeScript compiles.
- [x] 1.2 Add station-neutrality tests or source checks proving no US permissions, US API paths, US dictionary ids, or US persistence keys in the new shared files; confirm they fail before extraction.

## 2. Registration extraction

- [x] 2.1 Extract the US registration page's shared query/filter, create/edit, list, column, saved-search, and action mechanics into the shared registration component; run the registration page tests.
- [x] 2.2 Move or expose the US pregnancy/HIS extension through the optional extension slot and keep its request/view shape unchanged; run the US extension-related registration tests.
- [x] 2.3 Replace `pages/us/registration/index.tsx` with a configured thin wrapper preserving default exports and test-facing named exports; run all registration tests.

## 3. Work-list extraction

- [ ] 3.1 Extract the US work-list page's query zone, status chips, table/column settings, saved searches, and actions into the shared work-list component; run the work-list tests.
- [ ] 3.2 Replace `pages/us/worklist/index.tsx` with a configured thin wrapper preserving its route import; run all work-list tests.

## 4. Regression and boundary verification

- [ ] 4.1 Remove duplicate page implementations and stale imports; verify source checks confirm no station literals in shared shell files and no duplicated registration/work-list implementation remains.
- [ ] 4.2 Run `cd lumen-web && pnpm test` and `cd lumen-web && pnpm build`; record exit code, counts, and log paths in `verify.md`.
