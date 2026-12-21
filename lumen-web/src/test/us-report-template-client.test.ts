import { afterEach, describe, expect, it, vi } from 'vitest'
import {
  applyPersonalReportTemplate,
  listPersonalReportTemplates,
  listTemplateExpandKeys,
  savePersonalReportTemplate,
} from '@/api/us-report-template'
import type { ReportTemplateNode, SavePersonalReportTemplateBody } from '@/api/us-report-template'

afterEach(() => {
  vi.unstubAllGlobals()
})

function stubOk(data: unknown) {
  const fetchMock = vi.fn(async () => ({
    json: async () => ({ code: '200', msg: 'OK', data }),
  }))
  vi.stubGlobal('fetch', fetchMock)
  return fetchMock
}

function lastCall(fetchMock: ReturnType<typeof stubOk>) {
  const call = fetchMock.mock.calls[0] as unknown as [string, RequestInit]
  return { url: call[0], init: call[1] }
}

describe('US report personal template client', () => {
  it('lists the personal template tree from the personal subresource', async () => {
    const nodes: ReportTemplateNode[] = [{
      id: 903, name: '我的常用', flag: 0, upId: null, sectionCount: null, children: [],
    }]
    const fetchMock = stubOk(nodes)
    const tree = await listPersonalReportTemplates('US')
    const { url, init } = lastCall(fetchMock)
    expect(url).toBe('/api/v1/us/report-templates/personal/tree?modality=US')
    expect(init.method).toBe('GET')
    expect(tree).toEqual(nodes)
  })

  it('applies a personal template from its content subresource', async () => {
    const content = { version: 1, sections: [], findingsText: '个人所见', impression: '个人意见' }
    const fetchMock = stubOk(content)
    const result = await applyPersonalReportTemplate(906)
    const { url, init } = lastCall(fetchMock)
    expect(url).toBe('/api/v1/us/report-templates/personal/906/content')
    expect(init.method).toBe('GET')
    expect(result).toEqual(content)
  })

  it('saves a personal template leaf with section anchors only', async () => {
    const body: SavePersonalReportTemplateBody = {
      modality: 'US',
      name: '我的腹部常规',
      upId: 903,
      finding: '当前所见',
      impression: '当前意见',
      sections: [{
        name: '肝脏',
        measures: [{ label: '肝脏大小', unit: 'mm', normal: null }],
      }],
    }
    const fetchMock = stubOk(123)
    const id = await savePersonalReportTemplate(body)
    const { url, init } = lastCall(fetchMock)
    expect(url).toBe('/api/v1/us/report-templates/personal')
    expect(init.method).toBe('POST')
    expect(JSON.parse(String(init.body))).toEqual(body)
    expect(id).toBe(123)
  })

  it('lists the expand keys for one exam order', async () => {
    const fetchMock = stubOk([901, 903])
    const keys = await listTemplateExpandKeys(123, 'US')
    const { url, init } = lastCall(fetchMock)
    expect(url).toBe('/api/v1/us/report-templates/expand-keys?orderId=123&modality=US')
    expect(init.method).toBe('GET')
    expect(keys).toEqual([901, 903])
  })
})
