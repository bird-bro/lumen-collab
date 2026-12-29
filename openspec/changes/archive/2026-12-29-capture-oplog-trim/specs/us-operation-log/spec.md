# us-operation-log — Order Operation Timeline

## MODIFIED Requirements

### Requirement: Operation recording on lifecycle verbs

Every lifecycle verb SHALL stamp exactly one append-only row on the order's operation log with an action token, optional `detail` summary, and optional structured `changes` list (`[{field, before, after}]`): REGISTER (detail WALK_IN or PRE_REGISTERED), CANCEL (detail = cancellation reason), AMEND (detail + structured changes for changed dialog fields), ENTER, REOPEN (detail = the prior status in Chinese: 已诊断 or 已打印, plus internal snapshot of pre-reopen report content), SAVE_DRAFT (detail summary + structured changes of findings/impression/measures vs prior draft), SUBMIT (on re-sign after REOPEN/prior SUBMIT, net diff summary + structured changes vs prior signed snapshot; on initial sign, concise summary when content exists), ABANDON, PASTE (user-facing image sequence note, no internal IDs), UNPIN (user-facing sequence note, no internal IDs), REORDER (image count note, no internal IDs), PRINT — internal row ids never reach the UI. The log MUST have no UPDATE path; a refused operation MUST roll back with its transaction and never leave a row. The CAPTURE and DELETE_CAPTURE staging verbs record NOTHING (user ruling 2026-12-29: 采集影像不记录操作记录 — the staging pool stays out of the operation timeline; existing rows from before this ruling remain in place, the log is append-only).

#### Scenario: (characterization) every verb leaves one row

- **WHEN** any of the listed verbs executes successfully for an order
- **THEN** exactly one append-only operation row with that verb's action token lands on the order's log before the verb's response returns

#### Scenario: (characterization) refused operation leaves no row

- **WHEN** a lifecycle verb is refused (guard, state conflict, validation)
- **THEN** no operation row is written for the refused attempt

#### Scenario: Staging captures leave no operation row

- **WHEN** a capture file is created in the staging pool and later deleted from it
- **THEN** no operation row with action CAPTURE or DELETE_CAPTURE exists for that order,
  and the rows stamped by the recorded verbs are untouched
