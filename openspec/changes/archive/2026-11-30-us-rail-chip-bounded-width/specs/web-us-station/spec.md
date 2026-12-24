# Spec Delta — web-us-station

## ADDED Requirements

### Requirement: Compact Rail Width Bounds

The compact state's rail SHALL size itself between chip-derived bounds: the MINIMUM width
SHALL be 400px — the width at which the six status chips wrap as exactly three per row over
two rows (3-digit counts reserved) — and the MAXIMUM width SHALL follow the viewport: below
a 1920px-wide viewport the cap stays 480px (the legacy bound), at 1920px or wider the cap
widens to 780px — the width that keeps all six chips on ONE line — so the registration bench
keeps the reclaimed width and its 3-column controls stop over-stretching. The cap SHALL
track the viewport live through a media-query change listener (no reload needed), and the
WIDE-LIST state SHALL stay exempt (full-width flex, no min/max). The chip geometry itself
(16px three-char labels, the checkbox glyph, the monospace count) is unchanged.

#### Scenario: The rail caps at the chip line width on a large monitor

- **WHEN** the viewport matches `(min-width: 1920px)` and the page renders the compact state
- **THEN** the rail card's max-width is 780 (all six chips fit one line) and its min-width is 400

#### Scenario: The rail keeps the legacy cap on narrower viewports

- **WHEN** the viewport does not match `(min-width: 1920px)` and the page renders the compact state
- **THEN** the rail card's max-width is 480 and its min-width is 400 (the chips may wrap freely)

#### Scenario: The cap follows a live viewport change

- **WHEN** the window crosses the 1920px boundary while the compact state is showing
- **THEN** the rail card's max-width flips between 480 and 780 without a reload and the
  min-width stays 400
