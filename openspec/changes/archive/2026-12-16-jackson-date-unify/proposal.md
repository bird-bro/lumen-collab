# Proposal: jackson-date-unify

## Why
The copied `SwaggerConfig` carries `@EnableWebMvc`, so Boot's `WebMvcAutoConfiguration`
backs off and every service's MVC JSON runs on a vanilla `ObjectMapper` — the
`spring.jackson.date-format/time-zone` lines shipped in every `application.yml` are dead
for HTTP JSON, while OpenFeign encodes through the Boot mapper where they ARE live.
The split fired 2026-12-15: lumen-us Feign-encoded `birthDate` as `1999-12-16 00:00:00`
(Boot mapper, GMT+8) and lumen-patient's MVC ISO parser 400'd it
(`resolve-or-register`, InvalidFormatException). The suites missed it because test
fixtures POST dates as epoch numbers, which parse under any config. MVC responses also
deviate from the data spec's GMT+8 `yyyy-MM-dd HH:mm:ss` ruling (`data/spec.md`,
audit-timestamp clause) today.

## What Changes
- NEW `framework/config/JacksonDateUnifyConfig.java` (additive, zero copied-line edits):
  a `Jackson2ObjectMapperBuilderCustomizer` installs a flexible date format
  (`yyyy-MM-dd HH:mm:ss` → date-only `yyyy-MM-dd` → ISO-8601; GMT+8) on the Boot
  mapper, and a `WebMvcConfigurer` prepends that mapper's converter to the MVC chain
  so `spring.jackson.*` and the same date rules serve HTTP JSON.
- MVC + Feign now share ONE mapper and ONE date wire contract (data-spec compliant).
- The field-level `@JsonFormat` pin added earlier today on
  `PatientResolveOrRegisterRequest.birthDate` is withdrawn as redundant.
- Response wire shape flips for plain `java.util.Date` fields:
  legacy epoch number/ISO → `yyyy-MM-dd HH:mm:ss` GMT+8; `@JsonFormat` projections and
  `java.sql.Date` (`yyyy-MM-dd`) are unaffected.

## Affected Stacks
- single-stack: lumen-sev (framework + lumen-patient tests). No frontend code change —
  dayjs consumes both shapes; smoke the patient archive page + US registration display.

## Depends-On
- none - standalone

## Scope
- In scope: framework config + `FlexibleDateFormat`; `PatientInternalApiTests`
  string-date scenarios; a format/builder unit test; adaptation (15) ledger entry.
- Out of scope: removing `@EnableWebMvc` (springfox / ant_path_matcher coupling stays
  frozen); `java.time` fields (`JavaTimeModule` untouched); Redis mapper dates;
  `R.timestamp` (pre-formatted string).

## Success Criteria
- Feign-encoded `yyyy-MM-dd HH:mm:ss` date strings parse through MVC (the incident
  scenario, now a `PatientInternalApiTests` red→green).
- Date-only frontend submissions keep parsing.
- Plain `java.util.Date` responses serialize `yyyy-MM-dd HH:mm:ss` GMT+8.

## Constraints
- Additive-first: no copied OPS line changes (framework evolvability ruling).
- OPS version train untouched; no new dependencies.

## Risks
- MVC converter precedence shift → mitigated by prepending only (all remaining
  converters stay in place), plus existing suites as regression.
- Response shape change reaches the frontend → dayjs parses both; smoke two pages.
