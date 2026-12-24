# us-station Delta — us-worklist-web

## MODIFIED Requirements

### Requirement: Menu and Perms Seed

The us ledger SHALL seed, cross-schema (patient V2 precedent), a 登记 C page under the existing US
workstation W node (component `us/registration/index`, perm `us:order:list`) with F button nodes
新建/登记/取消 (`us:order:create/update/cancel`) in the CONTENT-guard discipline, with the admin
role auto-granted. The ledger SHALL ALSO seed a 诊断列表 C page under the SAME US workstation W
node (component `us/worklist/index`, path `worklist`, perm `us:order:list` — the shared list
permission family, NO new F button nodes, sort 2) in the SAME CONTENT-guard discipline
(V3__us_menu_seed.sql statement shape: content-only anchors on the W node, idempotent
NOT-EXISTS guards, explicit `system.` schema qualification, semicolon-free comments) with the
admin role auto-granted and the W ancestor carry-over — and the migration version SHALL follow
the us ledger's live tail (V58 after V57): a mid-ledger version number would apply out of
order and Flyway rejects it.

#### Scenario: Registration page joins the US workstation tree

- **WHEN** the menu seed migration completes
- **THEN** the US W node carries the 登记 C page with its component key and the F button family,
  and the admin role's menu set includes every seeded node

<!-- synced from: us-registration-redesign-api 2026-11-24 -->

#### Scenario: Worklist page joins the US workstation tree

- **WHEN** the V58 menu seed migration completes (fresh database or the live tail)
- **THEN** the US W node carries the 诊断列表 C page (component `us/worklist/index`, path
  `worklist`, perms `us:order:list`, no F children), the admin role's menu set includes it
  plus the W ancestor, and every statement re-runs as a row-count no-op
