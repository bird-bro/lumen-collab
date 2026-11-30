# Proposal: us-rail-chip-bounded-width

## Why

The compact rail's width bounds are fixed (`minWidth: 340` / `maxWidth: 480`, flex-basis
30%) and do not adapt to monitor size. On 27-inch-and-larger screens the rail caps at 480:
the six status chips wrap 4+2 and the registration bench's 3-column grid stretches its
controls very long. On small screens the 340 floor is actually BELOW the three-chips-per-row
width (~392 with 3-digit counts), so the rail can shrink into a 2+2+2 three-row wrap.
User ruling 2026-11-30: the status chips' wrap behavior becomes the width governor —
the rail's MAXIMUM is the width that keeps all six chips on ONE line, and the MINIMUM is
the width that keeps exactly three chips per row over two rows.

## What Changes

- **Chip-derived bounds**: compact rail `minWidth` 340 → **400** (3 chips/row × 2 rows,
  3-digit counts reserved); `maxWidth` stays **480** below a 1920px viewport and widens to
  **780** (six chips on one line) at ≥1920px — the user-confirmed threshold. The cap
  follows the viewport LIVE via a `matchMedia('(min-width: 1920px)')` change listener
  (window dragged across monitors).
- **The wide-list state is untouched** (`flex: 1 1 0%`, no min/max — full width either way).
- No API, no schema, no backend file. Single-stack frontend bypass (root CLAUDE.md:
  single lightweight proposal, one change, no coordination doc).

## Capabilities

### New Capabilities

(none)

### Modified Capabilities

- `web-us-station`: a sibling requirement「Compact Rail Width Bounds」ADDED under the
  registration-page-shell capability family; the existing Registration Page Shell
  requirement and its four scenarios untouched.

## Impact

- **Code**: `lumen-web/src/pages/us/registration/index.tsx` only — module constants
  (bounds + the media-query string), a ~10-line matchMedia hook, the two bound expressions,
  and a `data-rail-card` test anchor on the rail container.
- **Tests**: `lumen-web/src/test/us-registration-page.test.tsx` — the bounds scenarios
  (default cap, wide-viewport cap, live flip; the floor constant in all three).
- No API contract change; no other stack touched.
