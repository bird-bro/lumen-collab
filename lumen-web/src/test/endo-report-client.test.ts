import { afterEach, describe, expect, it, vi } from 'vitest'
import {
  applyReportTemplate,
  enterReport,
  listTemplateExpandKeys,
  savePersonalReportTemplate,
  uploadCapture,
} from '@/api/endo-reports'

afterEach(() => {
  vi.unstubAllGlobals()
})

function stubOk(data: unknown) {
  const fetchMock = vi.fn(async () => ({ json: async () => ({ code: '200', msg: 'OK', data }) }))
  vi.stubGlobal('fetch', fetchMock)
  return fetchMock
}

function lastCall(fetchMock: ReturnType<typeof stubOk>) {
  const call = fetchMock.mock.calls[0] as unknown as [string, RequestInit]
  return { url: call[0], init: call[1] }
}

describe('ENDO report client', () => {
  it('targets the ENDO report lifecycle surface', async () => {
    const fetchMock = stubOk({ id: 90, orderId: 33 })
    await enterReport(33)
    const { url, init } = lastCall(fetchMock)
    expect(url).toBe('/api/v1/endo/reports/33/enter')
    expect(init.method).toBe('POST')
  })

  it('targets the ENDO capture pool', async () => {
    const fetchMock = stubOk({ id: 8, url: '/x.png', mime: 'image/png', fileName: 'x.png' })
    await uploadCapture(33, new File([new Blob()], 'x.png'), 'upload-1')
    const { url, init } = lastCall(fetchMock)
    expect(url).toContain('/api/v1/endo/captures?orderId=33&uploadId=upload-1')
    expect(init.method).toBe('POST')
  })

  it('targets the ENDO report-template surface', async () => {
    const fetchMock = stubOk([601, 602])
    await listTemplateExpandKeys(33, 'ENDO')
    const { url, init } = lastCall(fetchMock)
    expect(url).toBe('/api/v1/endo/report-templates/expand-keys?orderId=33&modality=ENDO')
    expect(init.method).toBe('GET')
  })

  it('uses the ENDO personal-template subresources', async () => {
    const fetchMock = stubOk(123)
    await savePersonalReportTemplate({ modality: 'ENDO', name: '胃镜常规' })
    const { url, init } = lastCall(fetchMock)
    expect(url).toBe('/api/v1/endo/report-templates/personal')
    expect(init.method).toBe('POST')
    await applyReportTemplate(601)
    const latest = fetchMock.mock.calls.at(-1) as unknown as [string, RequestInit]
    expect(latest[0]).toBe('/api/v1/endo/report-templates/601/content')
  })

  it('never emits a US transport path', async () => {
    const fetchMock = stubOk([])
    await listTemplateExpandKeys(33, 'ENDO')
    expect(lastCall(fetchMock).url).not.toContain('/api/v1/us')
  })
})
