# Proposal: remove-archive-correction-entry

## Why

The registration edit surface should stay focused on exam facts; the user confirmed the
档案纠错 entry is not needed on that surface.

## What Changes

- Remove the "档案纠错 ↗" button and deep-link navigation from the shared registration
  amendment form.
- Keep the patient archive page and its correction drawer unchanged; identity remains
  read-only inside registration.
- Update the registration edit tests to assert the entry no longer renders.

## Capabilities

### New Capabilities

- None.

### Modified Capabilities

- `web-patient-archive`: removes the amendment-drawer deep-link entry requirement.

## Impact

- **Code**: shared registration edit form and its tests.
- **API**: none.
- **Data**: none.
