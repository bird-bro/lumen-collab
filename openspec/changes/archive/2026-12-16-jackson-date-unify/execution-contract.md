# Execution Contract

> LoopForge workflow bridge. No implementation without an approved contract.

## Intent Lock

- **Change name**: jackson-date-unify
- **Problem to solve**: `@EnableWebMvc` (copied `SwaggerConfig`) silences
  `WebMvcAutoConfiguration`, so MVC HTTP JSON runs a vanilla ISO mapper while Feign
  encodes through the Boot mapper (`spring.jackson.*` live) — cross-service date
  strings 400 (2026-12-15 resolve-or-register birthDate) and MVC responses deviate
  from the data-spec GMT+8 `yyyy-MM-dd HH:mm:ss` ruling.
- **In scope**: additive `framework/config/JacksonDateUnifyConfig.java`
  (flexible-date customizer + MVC converter prepend); withdraw the redundant
  field-level `@JsonFormat` on `PatientResolveOrRegisterRequest.birthDate`;
  string-date scenarios in `PatientInternalApiTests`; format/builder unit test;
  adaptation (15) ledger entry.
- **Out of scope**: removing `@EnableWebMvc`; `java.time` fields; Redis mapper dates;
  `R.timestamp`; frontend code (dayjs consumes both shapes).

## Approved Behavior

- **Approved requirements summary**: one date wire contract for MVC + Feign
  (`openspec/changes/jackson-date-unify/specs/data/spec.md`, ADDED
  "HTTP JSON Date Wire Format").
- **Key scenarios**: Feign-shape `yyyy-MM-dd HH:mm:ss` parses via MVC; date-only
  frontend submissions keep parsing; plain `java.util.Date` responses serialize
  `yyyy-MM-dd HH:mm:ss` GMT+8.
- **Acceptance checks**: the incident scenario as a real-HTTP test (red→green);
  format/builder unit test; existing suites stay green.

## Design Constraints

- **Architecture constraints**: additive-first — zero copied OPS line changes;
  `@EnableWebMvc` stays (springfox coupling frozen).
- **Interface constraints**: `@JsonFormat` field projections keep overriding the
  mapper default; converter prepending only (never `configureMessageConverters`).
- **Dependency constraints**: OPS version train untouched; no new dependencies.
- **Data constraints**: GMT+8 pinned inside the format class; epoch-number tokens
  keep parsing (Jackson numeric path).

## Task Batches

### Batch 1
- **Goal**: unified mapper + proof
- **Input**: proposal.md, design.md, specs/data/spec.md, tasks.md
- **Output**: `JacksonDateUnifyConfig` (+ revert of the field pin), the two test
  additions, ledger adaptation (15)
- **Completion criteria**: red→green incident test; unit test green; ledger recorded

## Test Obligations

- **Behaviors requiring failing-test-first**: the incident scenario
  (`yyyy-MM-dd HH:mm:ss` string through real MVC HTTP).
- **Required edge cases**: date-only shape; ISO shape; epoch numbers; junk rejection.
- **Regression-sensitive areas**: existing patient/us suites; MVC converter order
  (String/byte[] converters stay reachable).

## Verification Budget

- Framework compiles (`./mvnw compile -q` owner-side); affected test classes run in
  IDEA by the user; no full-suite gate before verify.
