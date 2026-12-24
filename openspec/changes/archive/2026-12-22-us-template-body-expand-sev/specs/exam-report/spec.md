# Spec Delta

## ADDED Requirements

### Requirement: Template Expand Keys for the Writing Surface

The US report surface SHALL expose
`GET /api/v1/us/report-templates/expand-keys?orderId=&modality=` returning the
public folder ids the writing surface's template tree should expand for that
order: the US service resolves the order's `exam_items` item ids and delegates to
the lumen-system internal expand-keys read over Feign. The answer mirrors the
internal one — an empty list on an unknown order, items without resolvable
anchors, or a degraded Feign read; it never errors the page. The endpoint is
read-only; template reads stay lock-free.

#### Scenario: Expand keys resolve from the order's exam items

- **WHEN** the expand keys are queried with an order whose exam items' body
  parts have anchored public folders
- **THEN** the response lists the hit folders with their folder ancestors and
  immediate child folders

#### Scenario: Degraded resolution answers an empty list

- **WHEN** the order is unknown, its items resolve no anchors, or the internal
  read degrades
- **THEN** the response is an empty list and the page falls back to its own
  default expansion
