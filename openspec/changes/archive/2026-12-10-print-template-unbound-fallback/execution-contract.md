# Execution Contract

> Auto-generated compact bridge from planning artifacts.
> Do not duplicate full proposal/spec/design/tasks content here; cite source paths and line refs.
> Review AI-marked sections before applying. guard.sh checks contract existence + freshness.

## Source Map

- Proposal: `proposal.md`
- Specs: `specs/*/spec.md`
- Design: `design.md`
- Tasks: `tasks.md`

## Intent Lock

- **Change name**: print-template-unbound-fallback
- **Problem to solve**:
The user ruled (2026-12-09): the default print template IS the template with 类型 通用 — i.e. one with no modality bindings. A separate `is_default` flag + star-button switch duplicates that concept and adds an extra admin action; removing it simplifies both the contract and the UI.

<!-- AI: summarize the above into 1-2 sentences -->
- **Summary**: Remove the explicit is_default flag/switch/endpoint/UI star; the unbound (类型 通用) template becomes the resolution fallback, lowest id first.
- **In scope**: V67 migration (drop flag column+index); entity/VO/Feign-DTO field removal; setDefault + /default endpoint removal; unbound-fallback resolve query; binding freedom (refusal rule gone); frontend star button + client removal, 通用 tag on empty bindings.
- **Out of scope**: renderer asset (js/css) changes; `resolveInternal(modality)` signature; US print outlet degrade handling; patient-strip/config knob behavior.

## Approved Behavior

<!-- AI: review and confirm these verification scenarios -->
- `specs/exam-setting/spec.md`
5:### Requirement: Print Template Columns
25:#### Scenario: Template config stores the full knob set
32:#### Scenario: One modality token binds to exactly one template
37:#### Scenario: Patient-strip fields hide, reorder, and re-row freely
45:#### Scenario: Every template accepts bindings
52:### Requirement: Print Template Resolution and Unbound Fallback
63:#### Scenario: Bound modality resolves its template
68:#### Scenario: Unbound or blank token falls back to the 通用 template
74:#### Scenario: No fallback available degrades to null


## Design Constraints

- **Architecture/Decisions**:
- **D1 — Fallback query**: unbound fallback = a live `rep_print_template` row with NO
  live row in `rep_print_template_modality`, `ORDER BY id ASC LIMIT 1` (deterministic;
  several unbound templates may exist since binding is now free). Parity with the old
  default hop: no `enable` filter (the old is_default hop had none either).
- **D2 — Migration V67**: drop `rep_print_template_live_default_uidx` then the
  `is_default` column. The seeded id=1 标准版式 row carries no binding rows, so it
  becomes the 通用 fallback with zero data changes. Pre-release — no carry-over.
- **D3 — Binding freedom**: `replaceBindings` loses its default-refusal branch;
  `savePrintTemplate` loses the `isDefault=0` pin. Every live template binds.
- **D4 — Contract removal (BREAKING)**: entity/`PrintTemplateVO`/Feign
  `PrintTemplateResolved` drop the `isDefault` field; `/default` endpoint +
  `setDefault` removed. The internal resolve path (Feign `resolveInternal`) keeps its
- **Technical constraints**: schema changes only via Flyway; this spec change deliberately REMOVES existing public surface (setDefault, /default, isDefault fields) — the never-modify rule yields to the approved contract change; resolve fallback keeps the old hop's no-enable-filter parity (D1).
<!-- AI: fill from proposal Constraints -->

## Task Batches

<!-- AI: review task batching; adjust goals/inputs/outputs per batch -->
5:- [ ] 1.1 V67 `print_template_unbound_default.sql`: drop `rep_print_template_live_default_uidx`, drop `rep_print_template.is_default`
9:- [ ] 2.1 Entity `PrintTemplate`: drop `isDefault`; VO `PrintTemplateVO`: drop `isDefault`
10:- [ ] 2.2 `PrintTemplateService`/`Impl`: remove `setDefault`, the `isDefault` create-pin, and the default-refusal branch in `replaceBindings`
11:- [ ] 2.3 `PrintTemplateController`: remove `PUT /{id}/default`
12:- [ ] 2.4 `PrintTemplateResolveServiceImpl`: fallback = no-binding row `ORDER BY id ASC LIMIT 1`; comment updates in the internal controller + Feign `SettingPrintTemplateApi`/`Fallback`
13:- [ ] 2.5 Feign `PrintTemplateResolved`: drop `isDefault`
17:- [ ] 3.1 Resolve tests: default-fallback cases → unbound-fallback (bound / blank token / unbound token / several unbound → lowest id / none → null)
18:- [ ] 3.2 Service tests: drop `setDefault` + default-refusal cases; binding replace succeeds on the unbound template
22:- [ ] 4.1 `api/print-template.ts`: remove `setPrintDefault` + `PrintTemplateVO.isDefault`
23:- [ ] 4.2 Page: remove star button + `doSetDefault`; `renderTypes` 通用 tag for empty bindings; binding select loses the `isDefault` disable clause
27:- [ ] 5.1 `./mvnw -pl lumen-system -am test`; `pnpm build` + affected vitest suites
28:- [ ] 5.2 L2 WHEN/THEN check against the delta spec scenarios

## Test Obligations

<!-- AI: identify behaviors requiring failing-test-first from scenarios above -->
- **Behaviors requiring failing-test-first**: unbound-fallback resolve (bound / blank / unbound token; several unbound → lowest id; none → null); binding replace succeeds on the unbound template
- **Required edge cases**: blank modality token; several unbound templates; zero unbound templates
- **Regression-sensitive areas**: resolveInternal contract shape (VO minus isDefault, Feign consumers compile); seeded id=1 template still resolves as fallback after V67

## Execution Mode

- **Mode**: `Batch Inline`
- **Selection rationale**: 12 tasks, sequential single-session work (backend tasks 1-3 precede frontend task 4; no parallel modules), no risk indicators beyond the routine pre-release migration — SDD delegation overhead not warranted.

## Verification Dimensions

| Dimension | Status | Findings |
|:--|:--|:--|
| Completeness | Pending | - |
| Correctness | Pending | - |
| Coherence | Pending | - |

**Overall**: Pending

## Review Gates

- **Mandatory review points**: 
- **Blocking categories**: 

## Escalation Rules

- **When to rewind to proposing**: new scope appears; key design assumption wrong; interfaces change materially
- **When NOT to continue**: contract intent lock no longer matches proposal scope
