# Spec Delta: web-us-station

## MODIFIED Requirements

### Requirement: Capture Float Window

The image capture SHALL be a floating window (getUserMedia camera — EIS YmCamera 同款,
user ruling #3 终态 after the 固定取景区 rejection): draggable to avoid occlusion,
maximizable to 600×480 with window settings persisted to localStorage, and minimizable to
the hanging chip that hosts the pre-capture path (免锁旁路 — capture from the queue before
entering the page). On report-page entry, the window SHALL default open only for an
`IN_DIAGNOSIS` report; a `COMPLETED` or `PRINTED` report SHALL NOT auto-open it. The
browser SHALL remember the operator's last maximize/restore choice and apply it when the
window is subsequently opened. The capture action = the 采集影像 button carrying its
configurable shortcut badge (default F7) — the key is handled globally via document
keydown with debounce (EIS YmCamera mechanics: shortcutKey prop, debounce canvas grab).
The window SHALL also provide EIS-style start/stop recording for the same camera stream:
recording uses `MediaRecorder` WebM, shows elapsed time, blocks photo capture while active,
and hands the completed WebM to a page-level upload flow that first caches it in IndexedDB
and then uploads it with a client-generated idempotent `uploadId`.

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

#### Scenario: Stop recording uploads a WebM pool asset

- **WHEN** the operator stops an active recording
- **THEN** the completed WebM is cached for retry, uploads to the capture pool, and on success
  its cache row is removed while the video tab refreshes
- **AND** the file never triggers report paste

#### Scenario: A failed recording remains retryable

- **WHEN** the first recording upload fails because of a network or server error
- **THEN** the Blob remains in IndexedDB and the video tab shows a 待重传 tile
- **WHEN** the operator retries the tile
- **THEN** the page submits the same `uploadId` and, on success, removes the local cache row and
  refreshes the server pool

#### Scenario: Recording blocks photo capture

- **WHEN** a recording is active and the operator presses F7 or clicks 采集影像
- **THEN** no frame is grabbed while the recording remains active

#### Scenario: Video playback minimizes the capture window

- **WHEN** the operator opens a video preview while the capture float window is open
- **THEN** the capture window minimizes into the side 采集 control while the playback modal
  is open
- **AND** closing the video modal restores the capture window if it had been open before
