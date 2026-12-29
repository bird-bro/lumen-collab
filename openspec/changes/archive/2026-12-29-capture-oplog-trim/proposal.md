# Proposal: capture-oplog-trim

## Why

User ruling 2026-12-29 (during the stage-C verification walkthrough): 采集影像不记录操作记录 —
the capture staging pool's CAPTURE / DELETE_CAPTURE verbs pollute the order's operation
timeline (the 操作记录 drawer reads it newest-first) with staging noise that carries no
clinical decision weight. The stamping lives in the shared kernel
(`CaptureServiceImpl.logOperation`), so both departments inherit the change.

## What Changes

- Remove the CAPTURE and DELETE_CAPTURE operation-log stamps from the kernel capture service
  (`CaptureServiceImpl` drops both `logOperation` calls and the now-unused writer/field).
- The `us-operation-log` spec's recorded-verb list drops CAPTURE and DELETE_CAPTURE; a new
  scenario pins that capture create/delete leave NO operation row.
- PASTE / UNPIN / REORDER (the formal image-set verbs) keep stamping — only the staging pool
  verbs go.

## Capabilities

### New Capabilities

(none)

### Modified Capabilities

- `us-operation-log`: the Operation-recording requirement drops the CAPTURE and
  DELETE_CAPTURE verbs from the recorded set.

## Impact

- **Code**: `lumen-core/.../report/service/impl/CaptureServiceImpl.java` (2 call sites + the
  unused private writer + the mapper field); capture API tests gain the no-stamp pin (us + endo).
- **API**: none. **Data**: no migration — future rows simply stop appearing; existing
  CAPTURE/DELETE_CAPTURE rows stay (append-only ledger, no rewrite).
- **Tests**: us + endo capture suites gain the no-stamp assertions; no existing test asserted
  the stamps.

## Affected Stacks

- single-stack: lumen-sev

## Depends-On

(none — standalone ruling discovered during endo-report-station-sev verification)

## Scope

- In scope: the two stamp removals, the spec delta, the no-stamp test pins.
- Out of scope: every other verb's stamping; the PASTE/UNPIN/REORDER semantics; any UI change.

## Success Criteria

- Capturing and deleting a staging file leaves the order's operation log untouched.
- The mirrored capture suites (us + endo) carry the no-stamp pin and pass.
- `./mvnw test -q` exits 0 across the reactor.

## Constraints

- The operation log stays append-only; existing rows are never rewritten or deleted.
- No other verb's stamping may change.
