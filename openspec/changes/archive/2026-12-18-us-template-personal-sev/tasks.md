# Tasks

## 1. System internal personal contract

- [x] 1.1 Add failing internal API tests for the personal tree: same-owner rows only, folders/leaves and section counts, no other user's rows
- [x] 1.2 Add failing tests for personal content: structured and prose rows answer, other users/dead rows/folders answer null
- [x] 1.3 Add failing tests for internal personal create: owner binding, section skeleton, prose pair, same-owner folder validation, and invalid content refusal
- [x] 1.4 Implement the internal DTOs, service methods, controller endpoints, and X-Internal-Key coverage; make tests green

## 2. US aggregation and save contract

- [x] 2.1 Add failing Feign contract/fallback tests for the three personal internal methods
- [x] 2.2 Add failing US API tests for the personal tree and structured/prose apply paths, including empty tree/missing template degradation
- [x] 2.3 Add failing US API tests for saving a structured/prose personal template, owner derivation, invalid parent/content refusal, and perm gate
- [x] 2.4 Implement the US DTOs, Feign calls, service methods, and controller endpoints; make tests green

## 3. Backend regression and verification

- [x] 3.1 Run affected system and US report test classes; redirect output to a log and record exit code + counts (evidence: verify.md — the three affected classes all PASS)
- [x] 3.2 Run the backend suite from `lumen-sev`; record exit code + counts + log path (evidence: verify.md reactor row — 295 tests, 1 pre-existing failure)
- [x] 3.3 Update the coordination registry after backend verification (registry rows = verified)

## Workflow follow-up

- Wait for frontend verification before batch archive.
