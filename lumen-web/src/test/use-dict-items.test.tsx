import { afterEach, describe, expect, it, vi } from 'vitest'
import { render, waitFor } from '@testing-library/react'
import type { MessageInstance } from 'antd/es/message/interface'

/**
 * useDictItems hook (dict-batch-map-web task 2.1): one hook call resolves N
 * catalogs through the session batch; a batch failure degrades every requested
 * vocabulary to empty with ONE error toast on the page's messageApi. Each test
 * imports the hook DYNAMICALLY - the session batch cache is module state.
 */
function stubOk(data: unknown, rejectFirst = false): ReturnType<typeof vi.fn> {
  let callCount = 0
  const fetchMock = vi.fn(async () => {
    callCount += 1
    if (rejectFirst && callCount === 1) {
      return { json: async () => ({ timestamp: 'x', code: 'A0301', msg: 'denied', data: null }) }
    }
    return { json: async () => ({ timestamp: 'x', code: '200', msg: 'OK', data }) }
  })
  vi.stubGlobal('fetch', fetchMock)
  return fetchMock
}

const MAP_DATA = {
  '1004': [{ code: 100401, value: '男' }, { code: 100402, value: '女' }],
  '1031': [{ code: 103101, value: '已登记', tag: 'blue' }],
}

function screenText(): string {
  return document.querySelector('[data-testid="out"]')?.textContent ?? '{}'
}

describe('useDictItems hook (dict-batch-map-web)', () => {
  afterEach(() => {
    vi.unstubAllGlobals()
    vi.resetModules()
  })

  it('one hook call resolves N catalogs from the session batch', async () => {
    const fetchMock = stubOk(MAP_DATA)
    const { useDictItems } = await import('@/hooks/use-dict-items')
    const api = { error: vi.fn() } as unknown as MessageInstance
    function Probe() {
      const items = useDictItems([1004, 1031], api)
      return <div data-testid="out">{JSON.stringify(items)}</div>
    }
    render(<Probe />)
    await waitFor(() => {
      const parsed = JSON.parse(screenText())
      expect(parsed['1004']).toEqual(MAP_DATA['1004'])
      expect(parsed['1031']).toEqual(MAP_DATA['1031'])
    })
    expect(fetchMock).toHaveBeenCalledTimes(1)
    expect(api.error).not.toHaveBeenCalled()
  })

  it('a batch failure degrades every vocabulary to empty with ONE toast', async () => {
    stubOk(MAP_DATA, true)
    const { useDictItems } = await import('@/hooks/use-dict-items')
    const api = { error: vi.fn() } as unknown as MessageInstance
    function Probe() {
      const items = useDictItems([1004, 1031], api)
      return <div data-testid="out">{JSON.stringify(items)}</div>
    }
    render(<Probe />)
    await waitFor(() => {
      expect(api.error).toHaveBeenCalledTimes(1)
    })
    const parsed = JSON.parse(screenText())
    expect(parsed['1004']).toEqual([])
    expect(parsed['1031']).toEqual([])
  })
})
