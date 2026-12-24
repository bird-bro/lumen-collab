import dayjs, { type Dayjs } from 'dayjs'

export type DateRangePreset = { label: string; value: [Dayjs, Dayjs] }

// The house date-query preset family — every date query control shares ONE set
// (user ruling 2026-12-17). A function, not a module const: the dayjs bounds
// must recompute per render or a long-lived SPA session serves yesterday's
// 今天. 近7天/近30天 count the N days INCLUDING today.
export function rangePresets(): DateRangePreset[] {
  return [
    { label: '今天', value: [dayjs(), dayjs()] },
    { label: '昨天', value: [dayjs().subtract(1, 'day'), dayjs().subtract(1, 'day')] },
    { label: '近7天', value: [dayjs().subtract(6, 'day'), dayjs()] },
    { label: '近30天', value: [dayjs().subtract(29, 'day'), dayjs()] },
  ]
}
