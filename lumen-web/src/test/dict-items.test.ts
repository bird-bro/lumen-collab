import { afterEach, describe, expect, it, vi } from 'vitest'

/**
 * Dict items lookup (role-type-dict-web tasks 1.1/1.2): the raw client hits
 * `GET /api/v1/system/dicts/detail/items/{catalogName}` with the catalog name
 * RAW in the path (the recorded contract: pre-encoded %XX segments land on the
 * security entry point - the browser/fetch layer encodes automatically); the
 * utils resolver wraps it in a session cache (one wire call per catalog name,
 * failed lookups NOT cached so the next call retries) and matches codes to
 * labels with a raw-number fallback.
 */
const ITEMS = [
  { code: 10, value: '系统角色' },
  { code: 11, value: 'RCP角色' },
]

function stubOk(data: unknown, rejectFirst = false): ReturnType<typeof vi.fn> {
  let callCount = 0
  const fetchMock = vi.fn(async () => {
    callCount += 1
    if (rejectFirst && callCount === 1) {
      return {
        json: async () => ({ timestamp: 'x', code: 'A0301', msg: 'denied', data: null }),
      }
    }
    return {
      json: async () => ({ timestamp: 'x', code: '200', msg: 'OK', data }),
    }
  })
  vi.stubGlobal('fetch', fetchMock)
  return fetchMock
}

async function freshResolver() {
  // Fresh module instance per test - the session cache is module state.
  return import('@/utils/dict-items')
}

describe('dict items client + session resolver (role-type-dict-web)', () => {
  afterEach(() => {
    vi.unstubAllGlobals()
    vi.resetModules()
  })

  it('fetchDictItemsByName GETs the raw-name items path and unwraps {code,value}[]', async () => {
    const { fetchDictItemsByName } = await import('@/api/dicts')
    const fetchMock = stubOk(ITEMS)
    const items = await fetchDictItemsByName('角色类型')
    const call = fetchMock.mock.calls[0] as unknown as [string, RequestInit]
    // RAW name in the path - the recorded cross-stack contract (api verify notes).
    expect(call[0]).toBe('/api/v1/system/dicts/detail/items/角色类型')
    expect(call[1]?.method).toBe('GET')
    expect(items).toEqual(ITEMS)
  })

  it('dictItemsByName caches per catalog name: two calls, one wire request', async () => {
    const fetchMock = stubOk(ITEMS)
    const { dictItemsByName } = await freshResolver()
    const first = await dictItemsByName('角色类型')
    const second = await dictItemsByName('角色类型')
    expect(fetchMock).toHaveBeenCalledTimes(1)
    expect(second).toBe(first) // the cached promise - same array identity
  })

  it('caches per distinct name: different names fetch separately', async () => {
    const fetchMock = stubOk(ITEMS)
    const { dictItemsByName } = await freshResolver()
    await dictItemsByName('角色类型')
    await dictItemsByName('性别')
    expect(fetchMock).toHaveBeenCalledTimes(2)
  })

  it('a failed lookup is NOT cached - the next call retries the wire', async () => {
    const fetchMock = stubOk(ITEMS, true)
    const { dictItemsByName } = await freshResolver()
    await expect(dictItemsByName('角色类型')).rejects.toMatchObject({ code: 'A0301' })
    const retry = await dictItemsByName('角色类型')
    expect(fetchMock).toHaveBeenCalledTimes(2)
    expect(retry).toEqual(ITEMS)
  })

  it('resolveDictLabel matches by code and falls back to the raw number', async () => {
    const { resolveDictLabel } = await freshResolver()
    expect(resolveDictLabel(ITEMS, 10)).toBe('系统角色')
    expect(resolveDictLabel(ITEMS, 11)).toBe('RCP角色')
    expect(resolveDictLabel(ITEMS, 42)).toBe('42')
    expect(resolveDictLabel([], 42)).toBe('42')
    expect(resolveDictLabel(ITEMS, 0)).toBe('0')
  })
})

describe('us order status labels (registration-order-status-dict-web task 1.2)', () => {
  afterEach(() => {
    vi.unstubAllGlobals()
    vi.resetModules()
  })

  it('usOrderStatusLabels resolves the six labels+hues in dict (sort) order', async () => {
    // the V55-seeded catalog 1031: code = the catalog-id-prefixed family
    // (103101-103106, the user's correction), value = the 中文 label, tag = the
    // DB-configured color - the array order the by-id endpoint returns IS the
    // dict sort order (the chip order)
    stubOk([
      { code: 103101, value: '已登记', tag: 'blue' },
      { code: 103102, value: '检查中', tag: 'amber' },
      { code: 103103, value: '诊断中', tag: 'amber' },
      { code: 103104, value: '已完成', tag: 'green' },
      { code: 103105, value: '已打印', tag: 'green' },
      { code: 103106, value: '已取消', tag: 'gray' },
    ])
    const { usOrderStatusLabels } = await freshResolver()
    const labels = await usOrderStatusLabels()
    expect(labels.map((l) => l.status)).toEqual([
      'REGISTERED', 'IN_EXAM', 'IN_DIAGNOSIS', 'COMPLETED', 'PRINTED', 'CANCELLED',
    ])
    expect(labels.map((l) => l.label)).toEqual(['已登记', '检查中', '诊断中', '已完成', '已打印', '已取消'])
    expect(labels.map((l) => l.hue)).toEqual(['blue', 'amber', 'amber', 'green', 'green', 'gray'])
    expect(labels.every((l) => l.fromDict)).toBe(true)
  })

  it('a dict item missing/disabled degrades that status to the bridge fallback, order preserved', async () => {
    // the operator disabled 已打印 (5) + 已取消 (6): the backend returns only the
    // enabled four - the disabled statuses fall back to the bridge labels appended
    // in code order (the meter always renders the six statuses)
    stubOk([
      { code: 103101, value: '已登记', tag: 'blue' },
      { code: 103102, value: '检查中', tag: 'amber' },
      { code: 103103, value: '诊断中', tag: 'amber' },
      { code: 103104, value: '已完成', tag: 'green' },
    ])
    const { usOrderStatusLabels } = await freshResolver()
    const labels = await usOrderStatusLabels()
    expect(labels.map((l) => l.status)).toEqual([
      'REGISTERED', 'IN_EXAM', 'IN_DIAGNOSIS', 'COMPLETED', 'PRINTED', 'CANCELLED',
    ])
    expect(labels[4]).toMatchObject({ status: 'PRINTED', label: '已打印', hue: null, fromDict: false })
    expect(labels[5]).toMatchObject({ status: 'CANCELLED', label: '已取消', hue: null, fromDict: false })
    expect(labels[0]).toMatchObject({ status: 'REGISTERED', label: '已登记', hue: 'blue', fromDict: true })
  })

  it('a dict failure PROPAGATES - the page owns the one error message + the fallback builder', async () => {
    stubOk([], true)
    const { usOrderStatusLabels, usOrderStatusFallbackLabels } = await freshResolver()
    await expect(usOrderStatusLabels()).rejects.toMatchObject({ code: 'A0301' })
    const fallback = usOrderStatusFallbackLabels()
    expect(fallback.map((l) => l.status)).toEqual([
      'REGISTERED', 'IN_EXAM', 'IN_DIAGNOSIS', 'COMPLETED', 'PRINTED', 'CANCELLED',
    ])
    expect(fallback.map((l) => l.label)).toEqual(['已登记', '检查中', '诊断中', '已完成', '已打印', '已取消'])
    expect(fallback.every((l) => !l.fromDict)).toBe(true)
    expect(fallback.every((l) => l.hue === null)).toBe(true)
  })
})

describe('report status bridges (us-report-status-dict-web task 1.1)', () => {
  afterEach(() => {
    vi.unstubAllGlobals()
    vi.resetModules()
  })

  it('the 1032 bridge carries the FIVE report chips with the MERGED first chip', async () => {
    const { REPORT_STATUS_BRIDGES, US_REPORT_STATUS_DICT_ID } = await freshResolver()
    expect(US_REPORT_STATUS_DICT_ID).toBe(1032)
    const chips = REPORT_STATUS_BRIDGES[1032]
    expect(chips.map((c) => c.code)).toEqual([103201, 103202, 103203, 103204, 103205])
    expect(chips.map((c) => c.fallback)).toEqual(['待诊断', '诊断中', '已诊断', '已打印', '已取消'])
    // the merged chip covers BOTH not-yet-reported machine tokens (the coordination
    // bridge table: 待诊断 = REGISTERED + IN_EXAM); every other chip is 1:1
    expect(chips[0].tokens).toEqual(['REGISTERED', 'IN_EXAM'])
    expect(chips.slice(1).map((c) => c.tokens)).toEqual([
      ['IN_DIAGNOSIS'], ['COMPLETED'], ['PRINTED'], ['CANCELLED'],
    ])
  })

  it('the 1033/1034 bridges carry the EIGHT-state audit chain; dormant rows ride empty token sets', async () => {
    const { REPORT_STATUS_BRIDGES, ENDO_REPORT_STATUS_DICT_ID, RADIOLOGY_REPORT_STATUS_DICT_ID } = await freshResolver()
    expect(ENDO_REPORT_STATUS_DICT_ID).toBe(1033)
    expect(RADIOLOGY_REPORT_STATUS_DICT_ID).toBe(1034)
    for (const catalogId of [1033, 1034]) {
      const chips = REPORT_STATUS_BRIDGES[catalogId]
      expect(chips.map((c) => c.fallback)).toEqual([
        '待诊断', '诊断中', '待初审', '待终审', '审核中', '已审核', '已打印', '已拒绝',
      ])
      // the machine-backed rows: x01 REGISTERED / x02 IN_DIAGNOSIS / x07 PRINTED;
      // the audit-chain rows (待初审/待终审/审核中/已审核/已拒绝) have NO producing
      // machine state yet - the dormant vocabulary rides empty token sets
      expect(chips.map((c) => c.tokens)).toEqual([
        ['REGISTERED'], ['IN_DIAGNOSIS'], [], [], [], [], ['PRINTED'], [],
      ])
    }
    expect(REPORT_STATUS_BRIDGES[1033].map((c) => c.code)).toEqual(
      [103301, 103302, 103303, 103304, 103305, 103306, 103307, 103308],
    )
    expect(REPORT_STATUS_BRIDGES[1034].map((c) => c.code)).toEqual(
      [103401, 103402, 103403, 103404, 103405, 103406, 103407, 103408],
    )
  })

  it('reportStatusLabels(1032) resolves the dict order + hues through the id-anchored lookup', async () => {
    stubOk([
      { code: 103201, value: '待诊断', tag: 'blue' },
      { code: 103202, value: '诊断中', tag: 'amber' },
      { code: 103203, value: '已诊断', tag: 'green' },
      { code: 103204, value: '已打印', tag: 'green' },
      { code: 103205, value: '已取消', tag: 'gray' },
    ])
    const { reportStatusLabels, US_REPORT_STATUS_DICT_ID } = await freshResolver()
    const labels = await reportStatusLabels(US_REPORT_STATUS_DICT_ID)
    expect(labels.map((l) => l.label)).toEqual(['待诊断', '诊断中', '已诊断', '已打印', '已取消'])
    expect(labels.map((l) => l.hue)).toEqual(['blue', 'amber', 'green', 'green', 'gray'])
    expect(labels.map((l) => l.code)).toEqual([103201, 103202, 103203, 103204, 103205])
    expect(labels.every((l) => l.fromDict)).toBe(true)
    // the merged chip's token set rides the resolved row
    expect(labels[0].tokens).toEqual(['REGISTERED', 'IN_EXAM'])
  })

  it('a missing/disabled dict item degrades that chip to the bridge fallback, order preserved', async () => {
    // the operator disabled 已打印 (103204) + 已取消 (103205): the enabled three ride
    // the dict block, the uncovered chips append in code order (the meter always renders)
    stubOk([
      { code: 103201, value: '待诊断', tag: 'blue' },
      { code: 103202, value: '诊断中', tag: 'amber' },
      { code: 103203, value: '已诊断', tag: 'green' },
    ])
    const { reportStatusLabels, US_REPORT_STATUS_DICT_ID } = await freshResolver()
    const labels = await reportStatusLabels(US_REPORT_STATUS_DICT_ID)
    expect(labels.map((l) => l.label)).toEqual(['待诊断', '诊断中', '已诊断', '已打印', '已取消'])
    expect(labels[3]).toMatchObject({ code: 103204, hue: null, fromDict: false })
    expect(labels[4]).toMatchObject({ code: 103205, hue: null, fromDict: false })
  })

  it('a dict failure PROPAGATES for the report resolver too - the page owns the degradation', async () => {
    stubOk([], true)
    const { reportStatusLabels, reportStatusFallbackLabels, US_REPORT_STATUS_DICT_ID } = await freshResolver()
    await expect(reportStatusLabels(US_REPORT_STATUS_DICT_ID)).rejects.toMatchObject({ code: 'A0301' })
    const fallback = reportStatusFallbackLabels(US_REPORT_STATUS_DICT_ID)
    expect(fallback.map((l) => l.label)).toEqual(['待诊断', '诊断中', '已诊断', '已打印', '已取消'])
    expect(fallback.every((l) => !l.fromDict && l.hue === null)).toBe(true)
    expect(fallback[0].tokens).toEqual(['REGISTERED', 'IN_EXAM'])
  })

  it('reportStatusChipIndex maps every machine token to its covering chip (the merged chip answers twice)', async () => {
    stubOk([
      { code: 103201, value: '待诊断', tag: 'blue' },
      { code: 103202, value: '诊断中', tag: 'amber' },
      { code: 103203, value: '已诊断', tag: 'green' },
      { code: 103204, value: '已打印', tag: 'green' },
      { code: 103205, value: '已取消', tag: 'gray' },
    ])
    const { reportStatusLabels, reportStatusChipIndex, US_REPORT_STATUS_DICT_ID } = await freshResolver()
    const labels = await reportStatusLabels(US_REPORT_STATUS_DICT_ID)
    const index = reportStatusChipIndex(labels)
    expect(index.get('REGISTERED')?.code).toBe(103201)
    expect(index.get('IN_EXAM')?.code).toBe(103201) // the merged chip answers for BOTH tokens
    expect(index.get('IN_DIAGNOSIS')?.code).toBe(103202)
    expect(index.get('COMPLETED')?.code).toBe(103203)
    expect(index.get('PRINTED')?.code).toBe(103204)
    expect(index.get('CANCELLED')?.code).toBe(103205)
  })
})
