# Delta: web-us-station

## MODIFIED Requirements

### Requirement: Birth Date Field

The registration form SHALL offer an editable 出生日期 DatePicker in the
患者信息 section next to 年龄, with two-way conversion — picking a date
recomputes the age against today (under-14s as exact 岁/月/天; ages of 14 and
above collapse to the 岁 alone); editing 岁 re-derives the picker: a SET picker
re-pins its year only (month/day preserved), an EMPTY picker quick-fills the
full birth date as today minus the entered years. Future dates are disabled. A
matched identity backfills both the picker and the converted age fields.
Submission carries the date as `yyyy-MM-dd`. BOTH 出生日期 and 年龄
(岁 or 月 or 天) are required.

#### Scenario: Birth date and age convert both ways

- **WHEN** the operator picks a birth date
- **THEN** the age inputs recompute exactly against today
- **WHEN** the picked age is under 14 years
- **THEN** the 岁/月/天 inputs carry the exact detail
- **WHEN** the picked age is 14 years or more
- **THEN** only the 岁 input fills and 月/天 stay empty
- **WHEN** the operator edits the 岁 value while a birth date is set
- **THEN** the picker re-pins its year to match while month/day are preserved
- **WHEN** the operator enters a 岁 while the picker is empty
- **THEN** the picker fills with today's date shifted back the entered years

#### Scenario: Matched identity backfills birth date and age

- **WHEN** the resolution flow matches an identity carrying `birthDate`
- **THEN** the form fills the picker with that date and the age inputs with
  the converted values (the same granularity rule applies)

#### Scenario: Create posts the birth date

- **WHEN** the form submits with a birth date set
- **THEN** the create body carries it as `yyyy-MM-dd`
- **AND** a submit with the birth date missing is refused client-side — the
  required rule fires (in practice behind the age rule: clearing the picker
  also wipes its derived age)

#### Scenario: Future birth dates are refused

- **WHEN** the picker renders
- **THEN** dates after today are disabled and cannot be committed
