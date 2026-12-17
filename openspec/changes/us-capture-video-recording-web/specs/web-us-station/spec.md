# Spec Delta: web-us-station

## MODIFIED Requirements

### Requirement: Capture Float Window

The image capture SHALL be a floating window (getUserMedia camera — EIS YmCamera 同款,
user ruling #3 终态 after the 固定取景区 rejection): draggable to avoid occlusion,
maximizable to 600×480 with window settings persisted to localStorage, and minimizable to
the hanging chip that hosts the pre-capture path (免锁旁路 — capture from the queue before
entering the page). The capture action = the 采集影像 button carrying its configurable
shortcut badge (default F7) — the key is handled globally via document keydown with
debounce (EIS YmCamera mechanics: shortcutKey prop, debounce canvas grab). The window SHALL
also provide EIS-style start/stop recording for the same camera stream: recording uses
`MediaRecorder` WebM, shows elapsed time, blocks photo capture while active, and hands the
completed WebM to a page-level upload flow that first caches it in IndexedDB and then uploads
it with a client-generated idempotent `uploadId`.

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

### Requirement: Staging Pool and Paste

The image panel SHALL present the two-stage chain (ruling #4): the 报告贴图 group (pinned
images with number badges, drag-to-reorder grips) and the 采图临时池 group (staging thumbs
with paste affordances), with a video tab for recorded WebM assets. Double-click (or ＋)
pastes an image staging thumb into the report images; double-click on a pinned thumb unpins
it; dragging a pinned thumb reorders and renumbers instantly (the paper image strip mirrors
the same list — one data source, ruling #5). Video tiles SHALL be playable and deletable, pending local
recordings SHALL be retryable, but no video SHALL expose a paste affordance or enter the formal
image set, print layout, or PDF archive.

#### Scenario: Drag reorder renumbers both surfaces

- **WHEN** a operator drags the second pinned thumb ahead of the first in the panel
- **THEN** the panel numbers recompute 1..N immediately and the paper's image strip shows
  the same order from the same list state

#### Scenario: Pasting a staged frame promotes it to a numbered image

- **WHEN** the operator double-clicks an image staging thumb
- **THEN** the file becomes a pinned report image with the next numberNo and disappears
  from the pool group; unpinning returns it to the pool without deleting the file

#### Scenario: Video remains a pool-only asset

- **WHEN** the operator views or double-clicks a video tile
- **THEN** the panel opens playback or offers pool delete, and no paste call is made
