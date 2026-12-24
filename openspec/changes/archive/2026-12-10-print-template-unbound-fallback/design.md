# Design — print-template-unbound-fallback

## Context

The report-print-template feature (archived 2026-12-09) ships an explicit default
template: `rep_print_template.is_default` + a partial unique index, the atomic
`PUT /{id}/default` switch, a "default refuses bindings" rule, and the frontend star
button. The user ruled the default IS the 类型 通用 (unbound) template — the flag is
redundant. The resolution contract (Feign `resolveInternal(modality)`) stays
signature-stable; only the fallback chain's last hop changes.

## Decisions

- **D1 — Fallback query**: unbound fallback = a live `rep_print_template` row with
  `modality IS NULL` (V68 collapsed the join table into the single-select column),
  `ORDER BY id ASC LIMIT 1` (deterministic; several unbound templates may exist since
  binding is now free). Parity with the old default hop: no `enable` filter (the old
  is_default hop had none either).
- **D2 — Migrations V67 + V68**: V67 drops `rep_print_template_live_default_uidx`
  then the `is_default` column; V68 (2026-12-09 single-select ruling — one print
  template serves ONE exam type) collapses `rep_print_template_modality` INTO
  `rep_print_template.modality` varchar(16) (NULL = 通用; the first binding by id
  wins for legacy multi-bound rows; the join table drops; uniqueness becomes the DB
  partial unique index `rep_print_template_modality_live_uidx` over LIVE rows —
  race-free). The seeded id=1 标准版式 row carries no binding, so it becomes the
  通用 fallback with zero data changes. Pre-release — no carry-over.
- **D3 — Binding freedom**: the full-replace update carries the single modality
  token; the default-refusal branch is gone (V68) and every live template binds. The
  app-side conflict probe (A0400 naming the holder) rides the friendly-error face;
  the DB index backstops the race.
- **D4 — Contract removal (BREAKING)**: entity/`PrintTemplateVO`/Feign
  `PrintTemplateResolved` drop the `isDefault` field; `/default` endpoint +
  `setDefault` removed. The internal resolve path (Feign `resolveInternal`) keeps its
  shape — javadoc wording only ("THE default template" → "the 通用 unbound fallback").
- **D5 — Frontend**: list loses the star button + `setPrintDefault` client;
  `renderTypes` shows the blue 通用 tag for EMPTY bindings (previously
  `isDefault === 1`); the binding select's `editing?.isDefault === 1` disable clause
  goes. 类型 column keeps its center + blue styling (user ruling, same day).
- **D6 — Spec text correction in passing**: the columns requirement's prose is kept
  current with the storage reality — it now states the single-select
  `rep_print_template.modality` contract (V68; the pre-V65 `rep_print_template_type`
  description and the interim join-table wording are both superseded).

## Open Questions

(none — the fallback tie-break and no-enable-filter are recorded decisions above)
