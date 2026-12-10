# Tasks

## 1. Backend — migration

- [x] 1.1 V67 `print_template_unbound_default.sql`: drop `rep_print_template_live_default_uidx`, drop `rep_print_template.is_default`

## 2. Backend — default mechanism removal

- [x] 2.1 Entity `PrintTemplate`: drop `isDefault`; VO `PrintTemplateVO`: drop `isDefault`
- [x] 2.2 `PrintTemplateService`/`Impl`: remove `setDefault`, the `isDefault` create-pin, and the default-refusal branch in `replaceBindings`
- [x] 2.3 `PrintTemplateController`: remove `PUT /{id}/default`
- [x] 2.4 `PrintTemplateResolveServiceImpl`: fallback = no-binding row `ORDER BY id ASC LIMIT 1`; comment updates in the internal controller + Feign `SettingPrintTemplateApi`/`Fallback`
- [x] 2.5 Feign `PrintTemplateResolved`: drop `isDefault`

## 3. Backend — tests

- [x] 3.1 Resolve tests: default-fallback cases → unbound-fallback (bound / blank token / unbound token / several unbound → lowest id / none → null)
- [x] 3.2 Service tests: drop `setDefault` + default-refusal cases; binding replace succeeds on the unbound template

## 4. Frontend

- [x] 4.1 `api/print-template.ts`: remove `setPrintDefault` + `PrintTemplateVO.isDefault`
- [x] 4.2 Page: remove star button + `doSetDefault`; `renderTypes` 通用 tag for empty bindings; binding select loses the `isDefault` disable clause

## 5. Verify

- [x] 5.1 `./mvnw -pl lumen-system -am test`; `pnpm build` + affected vitest suites
- [x] 5.2 L2 WHEN/THEN check against the delta spec scenarios
