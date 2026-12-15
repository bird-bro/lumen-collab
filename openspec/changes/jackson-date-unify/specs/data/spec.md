## ADDED Requirements

### Requirement: HTTP JSON Date Wire Format

Every `java.util.Date` value crossing HTTP JSON — MVC request/response bodies and
OpenFeign encode/decode alike — SHALL share ONE wire contract: serialized as
`yyyy-MM-dd HH:mm:ss` in GMT+8 (the data-spec audit-timestamp ruling applied to the
whole HTTP surface, MVC included), and parseable from `yyyy-MM-dd HH:mm:ss`,
date-only `yyyy-MM-dd`, and ISO-8601 strings (plus epoch-millisecond numbers, which
never depended on the date format). Field-level `@JsonFormat` projections keep
overriding the mapper default. The unified mapper is the Boot-built `ObjectMapper`;
framework installs it into the MVC converter chain additively (adaptation (15),
`JacksonDateUnifyConfig`), never by editing the copied `SwaggerConfig`.

#### Scenario: Cross-service date strings parse on both sides

- **WHEN** a Feign request carries a `java.util.Date` field serialized as
  `yyyy-MM-dd HH:mm:ss`
- **THEN** the receiving service's MVC body parsing accepts it and the field
  round-trips as the same instant

#### Scenario: Frontend date-only submissions keep parsing

- **WHEN** an HTTP request body carries a `java.util.Date` field as date-only
  `yyyy-MM-dd` (the frontend form shape)
- **THEN** MVC parsing accepts it exactly as before the unification

#### Scenario: Response dates match the data-spec serialization

- **WHEN** a controller response carries a plain `java.util.Date` field (e.g. the
  `EntityBase` audit timestamps)
- **THEN** it serializes as `yyyy-MM-dd HH:mm:ss` in GMT+8 per the data-spec
  audit-timestamp clause
