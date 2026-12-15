# Design: us-birth-age-rules

## D1 — the 14-year granularity threshold (user ruling 2026-12-15)
`ageFieldsFromBirth` gates 月/天 on `years < 14`. Exactly-14 collapses to the
岁 alone; infants (<1 岁) keep the landed behavior (empty 岁, 月/天 carry the
detail).

## D2 — the empty-picker quick-fill supersedes the landed no-op
The landed `us-registration-birthdate-web` D2 refused to fabricate dates from an
age ("invented month/day would poison the archive"). The 2026-12-15 ruling
reverses that for the empty-picker case: the operator's quick path wins. The
fabricated date = `dayjs().subtract(years, 'year')` — today's month/day, an
honest estimate since the real birthday is unknown. A SET picker keeps the
landed year-pin: month/day preserved means a correcting age edit never destroys
known facts.

## D3 — required birth date sits behind the age rule
With the quick-fill live, an entered age always comes with a birth date, and
clearing the picker wipes its derived age (the existing shadow reset) — so the
UI cannot reach age-filled-but-birthdate-empty. `请选择出生日期` is the safety
net (programmatic states, future uncouplings); the user-visible first refusal
for a cleared workbench is `请填写年龄`. Both rules ship because both fields
are ruled required.

## D4 — the edit-drawer twin stays inert but synced
`RegistrationEditForm`'s year-pin handler never fires (locked identity block);
it syncs verbatim so the "carried verbatim" note stays honest if the block is
ever unlocked.
