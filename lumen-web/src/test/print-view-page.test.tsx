import { act, fireEvent, render, screen, waitFor } from '@testing-library/react'
import { ConfigProvider } from 'antd'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import UsReportPrintPage from '@/pages/us/report/print-view'
import * as usReportApi from '@/api/us-report'
import type { ReportPrintView } from '@/api/us-report'
import * as printApi from '@/api/print-template'
import { useLocation, useNavigate, useParams } from 'react-router-dom'
import { themeConfig } from '@/theme'

/**
 * The report print view route (report-print-template batch 6 tasks 6.1/6.2;
 * spec delta `web-us-station` § Report Print Tile and Print View). The page
 * rides the REAL backend contract (api seam mocked here per the no-mock-layer
 * ruling's test carve-out): the resolved template + the REAL report data post
 * verbatim to the renderer iframe through `lumen:print-data` (the batch-5
 * handshake), preview mode has NO side effects, print mode auto-runs the
 * browser dialog through the iframe ONCE and records the print action, the
 * toolbar carries 返回 / 打印 and the archived PDF's download entry.
 */

vi.mock('@/api/us-report')
vi.mock('@/api/print-template')
vi.mock('react-router-dom', async (importOriginal) => ({
  ...(await importOriginal<typeof import('react-router-dom')>()),
  useNavigate: vi.fn(),
  useParams: vi.fn(),
  useLocation: vi.fn(),
}))

const navigateFn = vi.fn()

function printViewFixture(status = 'COMPLETED'): ReportPrintView {
  return {
    orderId: 33,
    reportId: 90,
    status,
    repTempId: 501,
    template: {
      id: 7,
      name: '标准版式',
      title: '超声检查报告单',
      isDefault: 1,
      enable: 1,
      config: { version: 1, header: { title: '超声检查报告单' } },
    },
    report: {
      patientStrip: { name: '张三', gender: '男', age: '45岁', imgno: 'P00000100', accno: 'US26000001' },
      content: {
        sections: [
          { name: '心腔', measures: [{ name: 'LAD', value: '41', normal: '23-35', unit: 'mm', overRange: true }] },
        ],
        findings: 'USRPT 打印所见文本',
        impression: 'USRPT 打印意见',
      },
      images: [{ numberNo: 1, captureFileId: 201, url: '/profile/c201.png', dataUri: null }],
      signing: { reportDoctor: '王医生', recordDoctor: null, reportTime: '2026-12-08 10:30:00' },
      critical: null,
      printTime: '2026-12-08 11:00:00',
    },
  }
}

/** Deferred print-view read: the test spies the iframe handshake BEFORE the
 * data lands, then resolves it inside act (the deterministic ordering). */
function deferPrintView() {
  let resolve!: (v: ReportPrintView) => void
  vi.mocked(usReportApi.printView).mockImplementation(
    () => new Promise<ReportPrintView>((res) => { resolve = res }),
  )
  return (view: ReportPrintView) => resolve(view)
}

function frame(): HTMLIFrameElement {
  return screen.getByTitle('报告打印预览') as HTMLIFrameElement
}

function spyPost(): ReturnType<typeof vi.fn> {
  const win = frame().contentWindow
  expect(win).toBeTruthy()
  return vi.spyOn(win as Window, 'postMessage').mockImplementation(() => undefined)
}

function spyFramePrint(): ReturnType<typeof vi.fn> {
  const win = frame().contentWindow
  expect(win).toBeTruthy()
  return vi.spyOn(win as Window, 'print').mockImplementation(() => undefined)
}

function renderPage(state: unknown = null) {
  vi.mocked(useParams).mockReturnValue({ orderId: '33' })
  vi.mocked(useLocation).mockReturnValue({
    pathname: '/us/report/33/print', search: '', hash: '', key: 'test', state,
  } as never)
  return render(
    <ConfigProvider theme={themeConfig}>
      <UsReportPrintPage />
    </ConfigProvider>,
  )
}

beforeEach(() => {
  vi.clearAllMocks()
  vi.mocked(useNavigate).mockReturnValue(navigateFn)
  vi.mocked(printApi.rendererAsset).mockResolvedValue('<html><body data-print-renderer="1"></body></html>')
  vi.mocked(usReportApi.latestPrintLog).mockResolvedValue(null)
  vi.mocked(usReportApi.print).mockImplementation(async () => printViewFixture('PRINTED'))
})

afterEach(() => {
  vi.useRealTimers()
})

describe('print view page - preview mode (no side effects)', () => {
  it('renders the renderer iframe and posts the resolved template + report data verbatim; the print action never fires', async () => {
    const resolveView = deferPrintView()
    renderPage()
    // the renderer asset rides the iframe's srcdoc (the batch-5 single source)
    await waitFor(() => expect(frame().getAttribute('srcdoc')).toContain('data-print-renderer'))
    const postSpy = spyPost()
    await act(async () => {
      resolveView(printViewFixture())
      await Promise.resolve()
    })
    await waitFor(() => expect(postSpy.mock.calls.length).toBeGreaterThan(0))
    const payload = postSpy.mock.calls.at(-1)?.[0] as {
      type: string
      config: { version: number; header: { title: string } }
      report: { content: { findings: string }; patientStrip: { name: string }; signing: { reportDoctor: string } }
    }
    expect(payload.type).toBe('lumen:print-data')
    // the mapping is a PURE passthrough: the renderer's own contract verbatim
    expect(payload.config).toEqual(printViewFixture().template?.config)
    expect(payload.report.content.findings).toBe('USRPT 打印所见文本')
    expect(payload.report.patientStrip.name).toBe('张三')
    expect(payload.report.signing.reportDoctor).toBe('王医生')
    // preview = NO side effects: no print action, no status row
    expect(usReportApi.print).not.toHaveBeenCalled()
    expect(screen.getByRole('button', { name: '返回' })).toBeInTheDocument()
    expect(screen.getByRole('button', { name: '打印' })).toBeInTheDocument()
    // no archived PDF -> the honest absence (没有数据不要显示)
    expect(screen.queryByRole('link', { name: '下载 PDF' })).not.toBeInTheDocument()
  })

  it('the toolbar 打印 records the print action through the iframe dialog and refreshes the archive read', async () => {
    const resolveView = deferPrintView()
    renderPage()
    await waitFor(() => expect(frame().getAttribute('srcdoc')).toContain('data-print-renderer'))
    const printSpy = spyFramePrint()
    await act(async () => {
      resolveView(printViewFixture())
      await Promise.resolve()
    })
    await waitFor(() => expect(usReportApi.printView).toHaveBeenCalled())
    fireEvent.click(screen.getByRole('button', { name: '打印' }))
    await waitFor(() => expect(usReportApi.print).toHaveBeenCalledWith(33))
    expect(printSpy).toHaveBeenCalledTimes(1)
    // the archive read re-runs after the print (a just-landed PDF may appear)
    await waitFor(() => expect(usReportApi.latestPrintLog).toHaveBeenCalledTimes(2))
  })

  it('下载 PDF rides the archived pdf url (new tab) and hides while nothing is archived', async () => {
    vi.mocked(usReportApi.printView).mockResolvedValue(printViewFixture())
    vi.mocked(usReportApi.latestPrintLog).mockResolvedValue({
      pdfUrl: '/profile/print-pdf/2026/12/08/r90.pdf', archiveStatus: 'ARCHIVED', printTime: '2026-12-08 11:00:00',
    })
    renderPage()
    const link = await screen.findByRole('link', { name: '下载 PDF' })
    expect(link).toHaveAttribute('href', '/profile/print-pdf/2026/12/08/r90.pdf')
    expect(link).toHaveAttribute('target', '_blank')
  })

  it('返回 navigates back to the workbench', async () => {
    vi.mocked(usReportApi.printView).mockResolvedValue(printViewFixture())
    renderPage()
    await screen.findByTitle('报告打印预览')
    fireEvent.click(screen.getByRole('button', { name: '返回' }))
    expect(navigateFn).toHaveBeenCalledWith('/us/report/33')
  })

  it('a print-view refusal surfaces the verbatim banner with the exit', async () => {
    const { ApiError } = await import('@/api/client')
    vi.mocked(usReportApi.printView).mockRejectedValue(new ApiError('A0400', '报告尚未签发，无法预览'))
    vi.mocked(printApi.rendererAsset).mockRejectedValue(new Error('renderer down'))
    renderPage()
    expect(await screen.findByText(/报告尚未签发，无法预览/)).toBeInTheDocument()
    expect(screen.getByRole('button', { name: '返回' })).toBeInTheDocument()
  })
})

describe('print view page - print mode (the 打印 tile carry)', () => {
  it('auto-runs the browser dialog through the iframe ONCE and records the print', async () => {
    vi.useFakeTimers()
    const resolveView = deferPrintView()
    renderPage({ mode: 'print' })
    // real waitFor polls on fake timers and would hang - flush the microtasks
    // that mount the iframe instead
    await act(async () => {
      await Promise.resolve()
      await Promise.resolve()
    })
    expect(frame().getAttribute('srcdoc')).toContain('data-print-renderer')
    const printSpy = spyFramePrint()
    await act(async () => {
      resolveView(printViewFixture())
      await Promise.resolve()
    })
    expect(usReportApi.print).not.toHaveBeenCalled()
    await act(async () => { await vi.advanceTimersByTimeAsync(300) })
    expect(printSpy).toHaveBeenCalledTimes(1)
    expect(usReportApi.print).toHaveBeenCalledTimes(1)
    expect(usReportApi.print).toHaveBeenCalledWith(33)
    // the auto-run never re-arms (re-renders after the print response re-run
    // the effect with the guard holding)
    await act(async () => { await vi.advanceTimersByTimeAsync(1000) })
    expect(usReportApi.print).toHaveBeenCalledTimes(1)
    // the toolbar 打印 is the EXPLICIT reprint verb (its own dialog + row)
    fireEvent.click(screen.getByRole('button', { name: '打印' }))
    await act(async () => { await vi.advanceTimersByTimeAsync(0) })
    expect(usReportApi.print).toHaveBeenCalledTimes(2)
  })
})
