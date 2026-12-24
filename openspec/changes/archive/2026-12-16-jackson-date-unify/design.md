# Design: jackson-date-unify

## Mechanism
`SwaggerConfig`'s `@EnableWebMvc` (adaptation (8) already documented its first
side-effect: the lost auto `RequestContextFilter`) makes Boot's
`WebMvcAutoConfiguration` back off, so MVC builds converters via
`WebMvcConfigurationSupport` with a vanilla `Jackson2ObjectMapperBuilder` mapper that
never reads `spring.jackson.*`. Feign's `SpringEncoder`/`SpringDecoder`, however, use
the Boot `HttpMessageConverters` bean whose converter wraps the Boot `ObjectMapper`,
where `spring.jackson.date-format/time-zone` ARE applied. One wire value proved the
split: `1999-12-16 00:00:00` (Boot mapper, GMT+8) rejected by the MVC side's ISO
`StdDateFormat`.

## Decision
- Unify on the Boot mapper (the mapper that already honors the ymls + the data spec):
  `extendMessageConverters` prepend — NOT `configureMessageConverters` (which would
  drop the remaining default converters) and NOT removing `@EnableWebMvc` (that would
  also activate `spring.mvc.pathmatch` and reshape springfox behavior — a bigger blast
  radius this change does not need).
- Date parsing must stay ACCEPTING of every shape already on the wire: the frontend
  sends date-only `yyyy-MM-dd` (ISO-parseable by the vanilla mapper today), Feign
  re-encodes `yyyy-MM-dd HH:mm:ss` (Boot mapper), and legacy producers may still send
  epoch numbers. So a custom `DateFormat` (ordered: house datetime → date-only →
  ISO-8601 via `StdDateFormat`) replaces the yml's single-pattern `SimpleDateFormat`,
  which would REJECT the date-only shape and regress frontend submissions.
- GMT+8 is pinned inside the format class (self-contained; JVM timezone variance in
  docker cannot shift the wall-clock contract).
- `clone()` returns a fresh instance — Jackson clones the mapper's `DateFormat` per
  use; shared mutable `SimpleDateFormat`s would race.
- Non-goals: `java.time` fields keep `JavaTimeModule` behavior (ISO-T shape,
  pre-existing, untouched); `R.timestamp` is a pre-formatted string, untouched.

## Test Strategy
- RED today, GREEN after: `PatientInternalApiTests.resolveOrRegisterParsesFormattedAndDateOnlyBirthDateStrings`
  (real HTTP; the `yyyy-MM-dd HH:mm:ss` string 400'd under the vanilla mapper —
  the 2026-12-15 incident, encoded).
- Unit: format round-trip through `Jackson2ObjectMapperBuilder` + customizer
  (date-only / house datetime / ISO parse in; `yyyy-MM-dd HH:mm:ss` GMT+8 out; junk
  rejected).
- Regression: existing patient/us suites (fixture dates are epoch numbers —
  unaffected).
