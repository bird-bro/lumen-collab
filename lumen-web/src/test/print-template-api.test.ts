import { afterEach, describe, expect, it, vi } from 'vitest'

import {
  deletePrintTemplate,
  getPrintTemplate,
  listPrintTemplates,
  replacePrintBindings,
  rendererAsset,
  savePrintTemplate,
  setPrintDefault,
  updatePrintTemplate,
} from '@/api/print-template'

/**
 * Print-template typed clients (report-print-template batch 5 task 5.1). Paths
 * verbatim from PrintTemplateController (batch 1 landed PLAIN CRUD routes - no
 * /list|/save|/update suffixes); the renderer endpoint serves the design-D1
 * asset RAW (text/html, no envelope) through apiRawText. Fetch stubbed at the
 * transport seam; each client asserted on method + path + body and the
 * unwrapped payload shape (JSON-number ids).
 */

function stubOk(data: unknown): { mock: { calls: unknown[][] } } {
  const fetchMock = vi.fn(async () => ({
    text: async () => '',
    json: async () => ({ timestamp: '2026-12-08 10:00:00.000', code: '200', msg: 'OK', data }),
  }))
  vi.stubGlobal('fetch', fetchMock)
  return fetchMock
}

function lastCall(fetchMock: { mock: { calls: unknown[][] } }): { url: string; init: RequestInit } {
  const call = fetchMock.mock.calls.at(-1)
  return { url: call?.[0] as string, init: call?.[1] as RequestInit }
}

afterEach(() => {
  vi.unstubAllGlobals()
})

describe('print-template clients', () => {
  it('listPrintTemplates GETs the plain collection route', async () => {
    const row = { id: 1, name: '标准版式', title: '超声检查报告单', isDefault: 1, enable: 1, typeIds: [31], config: null }
    const fetchMock = stubOk([row])

    const rows = await listPrintTemplates()

    const { url, init } = lastCall(fetchMock)
    expect(url).toBe('/api/v1/setting/print-templates')
    expect(init.method).toBe('GET')
    expect(rows).toEqual([row])
  })

  it('getPrintTemplate GETs /{id} (detail carries the full config)', async () => {
    const detail = { id: 1, name: '标准版式', title: null, isDefault: 0, enable: 1, typeIds: [], config: { version: 1 } }
    const fetchMock = stubOk(detail)

    const row = await getPrintTemplate(1)

    expect(lastCall(fetchMock).url).toBe('/api/v1/setting/print-templates/1')
    expect(row.config).toEqual({ version: 1 })
  })

  it('savePrintTemplate POSTs the plain route and returns the JSON-number id', async () => {
    const fetchMock = stubOk(9)
    const body = { name: '大图版式', title: '超声检查报告单', config: { version: 1 }, enable: 1 }

    const id = await savePrintTemplate(body)

    const { url, init } = lastCall(fetchMock)
    expect(url).toBe('/api/v1/setting/print-templates')
    expect(init.method).toBe('POST')
    expect(JSON.parse(init.body as string)).toEqual(body)
    expect(id).toBe(9)
  })

  it('updatePrintTemplate PUTs /{id} full-replace; deletePrintTemplate DELETEs /{id}', async () => {
    const fetchMock = stubOk(true)

    await updatePrintTemplate(2, { name: '紧凑版式', enable: 0 })
    expect(lastCall(fetchMock).url).toBe('/api/v1/setting/print-templates/2')
    expect(lastCall(fetchMock).init.method).toBe('PUT')

    await deletePrintTemplate(2)
    expect(lastCall(fetchMock).url).toBe('/api/v1/setting/print-templates/2')
    expect(lastCall(fetchMock).init.method).toBe('DELETE')
  })

  it('replacePrintBindings PUTs /{id}/bindings with the full-replace type id set', async () => {
    const fetchMock = stubOk(true)

    await replacePrintBindings(1, [31, 33])

    const { url, init } = lastCall(fetchMock)
    expect(url).toBe('/api/v1/setting/print-templates/1/bindings')
    expect(init.method).toBe('PUT')
    expect(JSON.parse(init.body as string)).toEqual({ typeIds: [31, 33] })
  })

  it('setPrintDefault PUTs the atomic /{id}/default switch', async () => {
    const fetchMock = stubOk(true)

    await setPrintDefault(3)

    expect(lastCall(fetchMock).url).toBe('/api/v1/setting/print-templates/3/default')
    expect(lastCall(fetchMock).init.method).toBe('PUT')
  })

  it('rendererAsset reads the RAW text/html body (no envelope unwrap)', async () => {
    const fetchMock = vi.fn(async () => ({ text: async () => '<html>renderer</html>', json: async () => ({}) }))
    vi.stubGlobal('fetch', fetchMock)

    const html = await rendererAsset()

    expect(lastCall(fetchMock).url).toBe('/api/v1/setting/print-templates/renderer')
    expect(html).toBe('<html>renderer</html>')
  })
})
