# exam-report Delta

## ADDED Requirements

### Requirement: Multi-Report Compare Read

The US report surface SHALL provide a multi-report compare read for arbitrary signed reports:
`GET /api/v1/us/reports/compare/candidates` SHALL page `COMPLETED` and `PRINTED` reports
across patients and orders with the compare-list identity and exam metadata; optional filters
are a `keyword` OR-match over patient name, accession number, patient ID, and card number, an
`examItemName` contains match, and an inclusive `bookingStart`/`bookingEnd` day window over the
order's `bookingTime`. Results SHALL sort by `signedAt` descending, then `id` descending.
`GET /api/v1/us/reports/compare/{reportId}` SHALL return one signed report's full content and
paste list using the existing history-detail response shape. Both reads SHALL be lock-free,
side-effect-free, and gated by `us:report:history`. Unsigned or missing reports SHALL refuse the
not-found shape. The existing cross-order history read and its `COMPLETED`-only contract remain
unchanged.

#### Scenario: Candidates search signed reports across patients

- **WHEN** the operator requests compare candidates without a patient or same-name scope
- **THEN** the paged response contains only `COMPLETED` and `PRINTED` reports from any patient,
  newest diagnosed first, each carrying report/order identity, patient snapshot fields, exam
  item name, accession number, booking time, signing fields, and the report status token

#### Scenario: Candidate filters narrow the page

- **WHEN** the request carries a keyword, exam item text, and a complete booking date window
- **THEN** the candidate page matches the OR keyword predicate, the exam item contains
  predicate, and the inclusive booking-time window

#### Scenario: One-sided booking dates do not filter

- **WHEN** only one of `bookingStart` or `bookingEnd` is supplied
- **THEN** the booking window is not applied

#### Scenario: Compare detail reads a signed report

- **WHEN** the compare detail is requested for a `COMPLETED` or `PRINTED` report
- **THEN** the response returns that report's content document and its paste list in
  `numberNo` ascending order without touching the report lock or status

#### Scenario: Compare detail refuses an unsigned or missing report

- **WHEN** the compare detail is requested for a missing, `REGISTERED`, `IN_EXAM`, or
  `IN_DIAGNOSIS` report
- **THEN** the response is the not-found business-error shape and no report data is returned
