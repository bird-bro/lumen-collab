# Spec Delta: web-us-station

## MODIFIED Requirements

### Requirement: Diagnosis Page Shell

The US station SHALL provide the 诊断页 report-writing workbench at a queue-card-driven
route (`/us/report/:orderId`), an整页锁视口 surface (2026-11-25 ruling — page scroll is
absorbed into cards) laid out as: left = the full diagnosis queue rail, center = the report
paper, right = the template/image panel, and — at the page's FAR RIGHT edge — the side
icon rail (RCP report-page side-list 同构, user ruling #14: 偶发查阅靠边，弹层面板盖辅助栏
不盖书写纸面). Column gaps and the tool strip follow the 4px spacing rhythm (ruling #17).
A change of the route's `orderId` SHALL remount the workbench so its order-scoped report
state is reset before the next instance is loaded.

#### Scenario: Entering from a queue card opens the locked workbench

- **WHEN** the operator clicks a 待诊断 queue card
- **THEN** the page routes to the report workbench, calls enter (acquiring the lock), and
  renders the three-column shell plus the far-right icon rail with no page-level scroll

#### Scenario: A foreign lock renders the frosted mask

- **WHEN** enter responds with the lock-conflict error (another operator holds the report)
- **THEN** the workbench renders the frosted-glass mask over the whole surface with the
  lock owner identity and the acquisition moment, and the only way out is the exit control

#### Scenario: Switching orders replaces report state

- **WHEN** the route changes from one report order to another through the queue rail
- **THEN** the workbench remounts instead of retaining the prior component instance
- **AND** the previous exam's report content, images, and status never remain visible as
  the next exam's report while the next enter request is pending or fails
