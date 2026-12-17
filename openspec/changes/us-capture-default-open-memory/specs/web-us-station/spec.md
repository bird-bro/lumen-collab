# Spec Delta: web-us-station

## MODIFIED Requirements

### Requirement: Capture Float Window

The image capture SHALL be a floating window (getUserMedia camera — EIS YmCamera 同款,
user ruling #3 终态 after the 固定取景区 rejection): draggable to avoid occlusion,
maximizable to 600×480 with window settings persisted to localStorage, and minimizable to
the page's 采集 control. On report-page entry, the window SHALL default open only for an
`IN_DIAGNOSIS` report; a `COMPLETED` or `PRINTED` report SHALL NOT auto-open it. The
browser SHALL remember the operator's last maximize/restore choice and apply it when the
window is subsequently opened. The capture action = the 采集影像 button carrying its
configurable shortcut badge (default F7) — the key is handled globally via document
keydown with debounce (EIS YmCamera mechanics: shortcutKey prop, debounce canvas grab).
Video recording is out of scope (v2).

#### Scenario: Diagnosis entry opens capture

- **WHEN** the operator enters a report whose instance status is `IN_DIAGNOSIS`
- **THEN** the capture floating window opens without an extra click
- **AND** its maximize/restore state follows the browser's remembered choice

#### Scenario: Completed entry stays closed

- **WHEN** the operator enters a report whose instance status is `COMPLETED` or `PRINTED`
- **THEN** the capture floating window remains closed
- **AND** the manual 采集 control can still open it

#### Scenario: Browser remembers maximize choice

- **WHEN** the operator maximizes the floating window and later opens the float window again
  in the same browser
- **THEN** it opens maximized
- **AND** after a later restore choice, subsequent openings open at the remembered normal
  box

#### Scenario: Maximized drag stays maximized and moves

- **WHEN** the operator drags the title bar of a maximized capture window
- **THEN** the window remains maximized at 600×480 and its anchor follows the pointer
- **AND** the remembered choice remains maximize

#### Scenario: F7 grabs a frame into the staging pool

- **WHEN** the capture window is open and the operator presses the configured key (F7)
- **THEN** a debounced frame grab stores the PNG into the staging pool and the strip
  preview and the panel count advance — without touching the report lock

#### Scenario: Minimized window keeps capturing from the queue

- **WHEN** the operator minimizes the capture window while on the diagnosis queue
- **THEN** the hanging chip stays visible, F7 keeps grabbing into the staging pool, and
  entering the report page merges the pool for pasting
