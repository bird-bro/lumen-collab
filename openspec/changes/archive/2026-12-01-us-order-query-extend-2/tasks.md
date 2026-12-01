# Tasks — us-order-query-extend-2

## 1. Backend: query contract widen (lumen-us, TDD)

- [x] 1.1 TDD red: extend the query-compose test family — `roomId` IN-set (multi ids, null-room exclusion, empty = all), `patientSource` IN-set over the snapshot, `createTimeStart`/`createTimeEnd` on `create_time`, the report-pair truthful-empty (any report filter ⇒ zero rows), the 申请时间 date-cast (well-formed in-range match; malformed/blank exclusion), `hisApplyDoctor`/`hisApplyDept` contains; meter parity carries the new keys.
- [x] 1.2 Green: widen `RegistrationOrderPageQuery` (`roomId` → `List<Integer>`, `patientSource` → `List<String>`, the six new params with `@DateTimeFormat` on the four range ends) and extend the shared predicate builder per design D1–D6 (the report-pair predicate = honest `FALSE`; the cast regex-guards before `::date`).
- [x] 1.3 API delta alignment: `openspec/specs/api/spec.md` query-param section reflects the widened/new params per the delta (the L2 anchor stays the us-station scenarios); `lumen-web/src/api/us-orders.ts` `UsOrderPageQuery` + the comma-join serialization helper (D8).

## 2. Frontend: the 14-field always-visible band (lumen-web, TDD)

- [x] 2.1 TDD red: the band renders all 14 fields in the fixed order (document-order assertion, the query band scoped); 检查室/来源 ride `mode="multiple"` comboboxes committing array values into the page query; 登记时间/报告时间/申请时间 RangePickers complete full-day bounds into their params; 报告医生/申请医生/申请科室 text inputs ride contains params; 重置 clears arrays (`[]`) + all new keys; no placeholder hints.
- [x] 2.2 Green: rework the query band fields/order per design D7 — remove `extrasOpen`/更多条件 remnants, relabel 患者类型 → 来源, wire the new params into both the page query and the meter composition (D9), keep the 18px chrome scale landed earlier this session.
- [x] 2.3 Saved-search round-trip: apply a saved search carrying arrays + new keys (apply/保存/默认 flows stay untouched apart from the widened shape).

## 3. Verify

- [x] 3.1 Backend: `./mvnw -pl lumen-us -am test` green (the compose family + the meter parity; JDK 11 export per the build contract).
- [x] 3.2 Frontend: `tsc --noEmit` + `vitest run src/test/us-registration-page.test.tsx` green.
- [x] 3.3 L2: verify each delta scenario WHEN/THEN against the landed code (the 检查室 multi, the source IN, the six new conditions, the truthful-empty report pair, the fixed field order).
