# Tasks: jackson-date-unify

## 1. Framework unification
- [x] 1.1 `framework/config/JacksonDateUnifyConfig.java`: `FlexibleDateFormat`
      (house datetime → date-only → ISO-8601, GMT+8, clone-fresh) +
      `Jackson2ObjectMapperBuilderCustomizer` + MVC converter prepend
- [x] 1.2 Withdraw the 2026-12-15 field-level `@JsonFormat` pin on
      `PatientResolveOrRegisterRequest.birthDate` (redundant under the unified mapper)

## 2. Proof
- [x] 2.1 `PatientInternalApiTests.resolveOrRegisterParsesFormattedAndDateOnlyBirthDateStrings`
      (real HTTP; RED before 1.1, GREEN after)
- [x] 2.2 Format/builder unit test (parse shapes + GMT+8 serialization + junk rejection)

## 3. Ledger + record
- [x] 3.1 adaptation (15) in `openspec/coordination/init-project-skeleton.md`

