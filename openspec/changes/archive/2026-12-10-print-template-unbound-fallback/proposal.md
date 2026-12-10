# Proposal

## Why

The user ruled (2026-12-09): the default print template IS the template with 类型 通用 — i.e. one with no modality bindings. A separate `is_default` flag + star-button switch duplicates that concept and adds an extra admin action; removing it simplifies both the contract and the UI.

## What Changes

- **BREAKING** — remove the explicit default-template mechanism: the `is_default` column, `PUT /setting/print-templates/{id}/default`, `PrintTemplateService.setDefault`, and the `isDefault` field on `PrintTemplateVO` + the Feign `PrintTemplateResolved`.
- Resolution fallback redefined: when a report's modality token has no binding (or is blank), fall back to the UNBOUND enabled-schema template (the 通用 one), lowest `id` first; if none exists, resolve returns `data = null` (unchanged degrade).
- All templates become bindable — the "default template refuses bindings" server rule and its frontend `disabled` state go away.
- Frontend: the list's 设为默认 star button and its API client go away; the 类型 column renders a blue 通用 tag for unbound rows (previously tied to `isDefault === 1`).
- Flyway V67 drops `rep_print_template_live_default_uidx` and `is_default`; the seeded id=1 标准版式 row (never bound) becomes the 通用 fallback automatically.

## Capabilities

### New Capabilities

(none)

### Modified Capabilities

- `exam-setting`: Print Template Columns (drop `is_default`; binding table text corrected to `rep_print_template_modality`), Print Template Resolution and Default Fallback (rewritten as unbound-fallback; atomic-switch scenario removed).
- `web-system-console`: Print Template Settings Page (default flag column + default-template switch + their scenario removed; binding editor text corrected to modality tokens).

## Impact

- Backend: `lumen-system` setting domain (entity/VO/service/impl/controllers/resolve impl), Feign DTO `PrintTemplateResolved`, new migration V67; existing resolve + service tests updated.
- Frontend: `lumen-web` print-template API client + settings page.
- No other consumer: `resolveInternal(modality)` signature unchanged — callers unaffected.
