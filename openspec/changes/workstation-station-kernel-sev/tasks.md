# Tasks

## 1. Kernel seam preparation

- [x] 1.1 Add `StationRegistrationDescriptor` and extension-seam contracts in `lumen-core`; verify compilation and a null-department fail-closed unit test pass.
- [x] 1.2 Add a core architecture test asserting no controller, no application entry point, and no `us.station` import under `org.birdbro.lumen.core.station`; confirm it fails while the logic is still in `lumen-us`.

## 2. Shared domain extraction

- [x] 2.1 Move registration/slot/room services and DTOs into `org.birdbro.lumen.core.station`, replacing US-named department binding with the descriptor; verify the moved services compile and core seam tests pass.
- [x] 2.2 Move patient/number Feign adapters and the snapshot poller to the shared kernel while preserving fallback/retry semantics; verify the moved adapter/poller tests pass.
- [x] 2.3 Keep US extension entity, mapper, hook, request/view specialization, and view enrichment in `lumen-us`; verify a core import scan finds no `UsRegistrationExt` reference and US extension tests still pass.

## 3. Host thinning and API parity

- [x] 3.1 Replace the old US service implementations with thin US wiring over the shared kernel while preserving controller paths, permissions, request/response DTOs, and error messages; verify US HTTP registration, room, slot, amendment, and snapshot tests pass.
- [x] 3.2 Remove duplicate old implementations and stale imports; verify a source scan finds no registration-service copy outside `lumen-core` and the reactor compiles.

## 4. Test ownership and regression

- [x] 4.1 Move transport-independent registration/slot/room/poller tests to `lumen-core`; keep HTTP/permission/menu/extension integration tests in `lumen-us`; verify both modules run their relevant suites.
- [ ] 4.2 Run `cd lumen-sev && ./mvnw test -q`; record exit code, test counts, and the log path in `verify.md`.
