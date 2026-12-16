---
verify:
  change: jackson-date-unify
  date: 2026-12-16
  overall: PASS
  stacks:
    backend:
      L1: PASS
      L2: "3/3"
      L3: PASS
    lumen-web:
      L1: SKIP
      L2: SKIP
      L3: SKIP
---

# Verification: jackson-date-unify

## Stack results

| Stack | Layer | Status | Detail |
|:--|:--|:--|:--|
| backend | L1 build | PASS | `./mvnw compile -q` (JDK 11); exit=0; logs/build-backend.log |
| backend | L2 spec | 3/3 | all scenarios IMPLEMENTED (below) |
| backend | L3 tests | PASS | `./mvnw test -q`; exit=0, zero failures; logs/test-backend.log |
| lumen-web | L1/L2/L3 | SKIP | backend-only change (framework config + lumen-patient tests) |

## Scenario alignment (specs/data/spec.md delta — HTTP JSON Date Wire Format)

| Scenario | Status | Evidence |
|:--|:--|:--|
| Cross-service date strings parse on both sides | IMPLEMENTED | framework/config/JacksonDateUnifyConfig.java:51-64 (`MvcMapperWiring.extendMessageConverters` prepends the Boot mapper as `MappingJackson2HttpMessageConverter` at index 0 — the MVC chain parses what Feign encodes); real-HTTP proof PatientInternalApiTests.java:305-322 (the Feign-encoded `yyyy-MM-dd HH:mm:ss` string round-trips) |
| Frontend date-only submissions keep parsing | IMPLEMENTED | JacksonDateUnifyConfig.java:67-116 (`FlexibleDateFormat`: house datetime → date-only `yyyy-MM-dd` → ISO-8601 parse chain, GMT+8 pinned); mapper-level proof JacksonDateUnifyTests.java (parses every legacy shape) |
| Response dates match the data-spec serialization | IMPLEMENTED | JacksonDateUnifyConfig.java:47 (`dateFormat(FlexibleDateFormat)` on the Boot mapper customizer, WRITE_DATES_AS_TIMESTAMPS off) — plain `Date` fields print `yyyy-MM-dd HH:mm:ss` GMT+8; JacksonDateUnifyTests asserts the print shape |

## Issues

One test-source debt fixed during this verify (commit 985c4cf): the mapper-level proof
called a nonexistent `Jackson2ObjectMapperBuilder.customizer(...)` — the suite had never
run green since 96a1487 and the change carried no verify credential. The fix is a one-line
test correction; production code untouched. First green run: 2026-12-16 (this verify).
