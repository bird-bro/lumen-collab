# Design

## Context

`rep_temp` already has `type=2`, `owner_uid`, `modality`, and structured v3 content. The
console can create personal rows, but the US aggregate service's internal reads explicitly
answer public rows only and its content read refuses private rows. The report save button is
UI-only.

## Goals / Non-Goals

**Goals:**

- Show the operator's own personal template tree on the report workbench.
- Apply both structured and prose personal templates.
- Save the current section skeleton and prose pair as a personal template without requiring
  setting-page permissions.

**Non-Goals:**

- Do not change the existing public template contracts.
- Do not create personal directories from the report page.
- Do not save measure values or report identity/images.

## Decisions

1. **Explicit personal subresources.** US and system both use `/personal/**` endpoints
   instead of adding scope query flags to the existing public endpoints. This keeps the
   current public contract and avoids accidentally widening it.
2. **Owner identity is server-derived.** The US service resolves the JWT uid and sends it to
   the internal personal endpoints; the system service never trusts a frontend owner field.
3. **Reuse template content validation.** The internal create builds `RepTempContent`
   version 3 from the supplied sections and uses the existing content guard; the parent and
   modality are also validated.
4. **Prose personal rows remain applyable.** A personal content read answers an empty
   section list for `content IS NULL`; the US consumer maps it to a v1 report skeleton with
   prose backfill. Public prose behavior is unchanged in this change.

## Risks / Trade-offs

- [Internal ownerUid spoofing] → the internal family remains X-Internal-Key guarded, and the
  only caller is the US service after resolving the JWT principal.
- [Invalid parent] → the create validates that the parent is the same owner's live personal
  folder in the same modality.
- [System outage] → personal tree degrades to an empty tree; apply and save fail closed.

## Migration Plan

No data migration. Deploy backend before wiring the web change.

## Open Questions

None.
