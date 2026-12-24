import { act, fireEvent, render, screen, waitFor } from '@testing-library/react'
import { ConfigProvider } from 'antd'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import PrintPreviewDialog from '@/pages/us/report/print-preview-dialog'
import * as usReportApi from '@/api/us-report'
import type { ReportPrintView } from '@/api/us-report'
import * as printApi from '@/api/print-template'
import { themeConfig } from '@/theme'

/**
 * The report preview dialog (the RCP floating-dialog form, 2026-12-09; the
 * fullscreen print route is retired). The dialog rides the REAL backend
 * contract (api seam mocked here per the no-mock-layer ruling's test
 * carve-out): the resolved template + the REAL report data post verbatim to
 * the renderer iframe through `lumen:print-data` (the batch-5 handshake),
 * preview mode has NO side effects, print mode auto-runs the browser dialog
 * through the iframe ONCE and records the print action, the toolbar carries
 * 打印 and the archived PDF's download entry, and a recorded print reports
 * the post-action status through onPrinted (the workbench chip patch).
 */

vi.mock('@/api/us-report')
vi.mock('@/api/print-template')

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

function renderDialog(overrides: { autoPrint?: boolean; onPrinted?: (status: string) => void } = {}) {
  return render(
    <ConfigProvider theme={themeConfig}>
      <PrintPreviewDialog orderId={33} open {...overrides} onClose={() => undefined} />
    </ConfigProvider>,
  )
}

beforeEach(() => {
  vi.clearAllMocks()
  vi.mocked(printApi.rendererAsset).mockResolvedValue('<html><body data-print-renderer="1"></body></html>')
  vi.mocked(usReportApi.pdfArchiveLatest).mockResolvedValue(null)
  vi.mocked(usReportApi.print).mockImplementation(async () => printViewFixture('PRINTED'))
})

afterEach(() => {
  vi.useRealTimers()
})

describe('print preview dialog - preview mode (no side effects)', () => {
  it('renders the renderer iframe and posts the resolved template + report data verbatim; the print action never fires', async () => {
    const resolveView = deferPrintView()
    renderDialog()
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
    expect(screen.getByRole('button', { name: '打印' })).toBeInTheDocument()
    // no archived PDF -> the honest absence (没有数据不要显示)
    expect(screen.queryByRole('link', { name: '下载 PDF' })).not.toBeInTheDocument()
  })

  it('the toolbar 打印 records the print action through the iframe dialog, refreshes the archive read and reports the status', async () => {
    const onPrinted = vi.fn()
    const resolveView = deferPrintView()
    renderDialog({ onPrinted })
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
    expect(onPrinted).toHaveBeenCalledWith('PRINTED')
    // the archive read re-runs after the print (a just-landed PDF may appear)
    await waitFor(() => expect(usReportApi.pdfArchiveLatest).toHaveBeenCalledTimes(2))
  })

  it('下载 PDF rides the latest archived version url (new tab) and hides while nothing is archived', async () => {
    vi.mocked(usReportApi.printView).mockResolvedValue(printViewFixture())
    vi.mocked(usReportApi.pdfArchiveLatest).mockResolvedValue({
      version: 2, archiveStatus: 'ARCHIVED', pdfUrl: '/profile/print-pdf/2026/12/08/r90.pdf', generatedTime: '2026-12-08 11:00:00',
    })
    renderDialog()
    const link = await screen.findByRole('link', { name: '下载 PDF' })
    expect(link).toHaveAttribute('href', '/profile/print-pdf/2026/12/08/r90.pdf')
    expect(link).toHaveAttribute('target', '_blank')
  })

  it('下载 PDF stays hidden on a 诊断中 preview even when an older archive exists (2026-12-10 ruling)', async () => {
    vi.mocked(usReportApi.printView).mockResolvedValue(printViewFixture('IN_DIAGNOSIS'))
    vi.mocked(usReportApi.pdfArchiveLatest).mockResolvedValue({
      version: 2, archiveStatus: 'ARCHIVED', pdfUrl: '/profile/print-pdf/2026/12/08/r90.pdf', generatedTime: '2026-12-08 11:00:00',
    })
    renderDialog()
    await screen.findByTitle('报告打印预览')
    expect(screen.queryByRole('link', { name: '下载 PDF' })).not.toBeInTheDocument()
  })

  it('the close button dismisses the dialog through onClose', async () => {
    vi.mocked(usReportApi.printView).mockResolvedValue(printViewFixture())
    const onClose = vi.fn()
    render(
      <ConfigProvider theme={themeConfig}>
        <PrintPreviewDialog orderId={33} open onClose={onClose} />
      </ConfigProvider>,
    )
    await screen.findByTitle('报告打印预览')
    // AntD renders the close button twice (the a11y mirror) - click the real one
    fireEvent.click(screen.getAllByLabelText('Close')[0])
    expect(onClose).toHaveBeenCalledTimes(1)
  })

  it('a print-view refusal surfaces the verbatim banner', async () => {
    const { ApiError } = await import('@/api/client')
    vi.mocked(usReportApi.printView).mockRejectedValue(new ApiError('A0400', '报告尚未签发，无法预览'))
    vi.mocked(printApi.rendererAsset).mockRejectedValue(new Error('renderer down'))
    renderDialog()
    expect(await screen.findByText(/报告尚未签发，无法预览/)).toBeInTheDocument()
  })
})

describe('print preview dialog - print mode (the 打印 tile carry)', () => {
  it('auto-runs the browser dialog through the iframe ONCE and records the print', async () => {
    vi.useFakeTimers()
    const resolveView = deferPrintView()
    renderDialog({ autoPrint: true })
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

describe('download PDF waits out the pending archive (pdf-archive-latest-pending-web)', () => {
  /** Flush the open-effect's fetch microtasks on fake timers (waitFor hangs). */
  async function flushReads() {
    await act(async () => {
      await Promise.resolve()
      await Promise.resolve()
      await Promise.resolve()
    })
  }

  it('a PENDING newest row hides the download and polls until the fresh ARCHIVED url lands', async () => {
    vi.useFakeTimers()
    vi.mocked(usReportApi.printView).mockResolvedValue(printViewFixture())
    vi.mocked(usReportApi.pdfArchiveLatest)
      .mockResolvedValueOnce({ version: 2, archiveStatus: 'PENDING', pdfUrl: null, generatedTime: '2026-12-10 11:00:00' })
      .mockResolvedValueOnce({ version: 2, archiveStatus: 'ARCHIVED', pdfUrl: '/profile/print-pdf/2026/12/10/r90v2.pdf', generatedTime: '2026-12-10 11:00:05' })
    renderDialog()
    await flushReads()
    // the older archived url never substitutes the in-flight render (the stale-
    // download defect this change fixes) - the button stays hidden while PENDING
    expect(screen.queryByRole('link', { name: '下载 PDF' })).not.toBeInTheDocument()
    expect(usReportApi.pdfArchiveLatest).toHaveBeenCalledTimes(1)
    await act(async () => { await vi.advanceTimersByTimeAsync(1000) })
    const link = screen.getByRole('link', { name: '下载 PDF' })
    expect(link).toHaveAttribute('href', '/profile/print-pdf/2026/12/10/r90v2.pdf')
    expect(link).toHaveAttribute('target', '_blank')
    expect(usReportApi.pdfArchiveLatest).toHaveBeenCalledTimes(2)
  })

  it('a FAILED newest row over an older ARCHIVED version keeps the download hidden (no fallback)', async () => {
    vi.useFakeTimers()
    vi.mocked(usReportApi.printView).mockResolvedValue(printViewFixture())
    vi.mocked(usReportApi.pdfArchiveLatest).mockResolvedValue({
      version: 2, archiveStatus: 'FAILED', pdfUrl: null, generatedTime: '2026-12-10 11:00:00',
    })
    renderDialog()
    await flushReads()
    expect(screen.queryByRole('link', { name: '下载 PDF' })).not.toBeInTheDocument()
    // FAILED is terminal for that row - the poll stops (no 1s re-reads)
    await act(async () => { await vi.advanceTimersByTimeAsync(3000) })
    expect(usReportApi.pdfArchiveLatest).toHaveBeenCalledTimes(1)
    expect(screen.queryByRole('link', { name: '下载 PDF' })).not.toBeInTheDocument()
  })

  it('the poll caps out after 15 ticks and keeps the download hidden', async () => {
    vi.useFakeTimers()
    vi.mocked(usReportApi.printView).mockResolvedValue(printViewFixture())
    vi.mocked(usReportApi.pdfArchiveLatest).mockResolvedValue({
      version: 2, archiveStatus: 'PENDING', pdfUrl: null, generatedTime: '2026-12-10 11:00:00',
    })
    renderDialog()
    await flushReads()
    // 1 initial read + 15 capped interval reads; the wedged-sidecar loop must stop
    await act(async () => { await vi.advanceTimersByTimeAsync(16000) })
    expect(usReportApi.pdfArchiveLatest).toHaveBeenCalledTimes(16)
    await act(async () => { await vi.advanceTimersByTimeAsync(3000) })
    expect(usReportApi.pdfArchiveLatest).toHaveBeenCalledTimes(16)
    expect(screen.queryByRole('link', { name: '下载 PDF' })).not.toBeInTheDocument()
  })

  it('the print flow waits out the pending archive it just started - no stale url ever renders', async () => {
    vi.useFakeTimers()
    vi.mocked(usReportApi.printView).mockResolvedValue(printViewFixture())
    vi.mocked(usReportApi.print).mockResolvedValue(printViewFixture('PRINTED'))
    vi.mocked(usReportApi.pdfArchiveLatest)
      .mockResolvedValueOnce({ version: 1, archiveStatus: 'ARCHIVED', pdfUrl: '/profile/print-pdf/2026/12/09/r90v1.pdf', generatedTime: '2026-12-09 11:00:00' })
      .mockResolvedValueOnce({ version: 2, archiveStatus: 'PENDING', pdfUrl: null, generatedTime: '2026-12-10 11:00:00' })
      .mockResolvedValue({ version: 2, archiveStatus: 'ARCHIVED', pdfUrl: '/profile/print-pdf/2026/12/10/r90v2.pdf', generatedTime: '2026-12-10 11:00:05' })
    renderDialog()
    spyFramePrint()
    await flushReads()
    // v1 archived -> the entry shows v1's url BEFORE the reprint
    expect(screen.getByRole('link', { name: '下载 PDF' })).toHaveAttribute('href', '/profile/print-pdf/2026/12/09/r90v1.pdf')
    // 完成+打印: the POST resolves, the post-print read lands PENDING (the render
    // it just started) - the stale v1 url must VANISH, never stay offered
    fireEvent.click(screen.getByRole('button', { name: '打印' }))
    await act(async () => { await vi.advanceTimersByTimeAsync(0) })
    await act(async () => { await vi.advanceTimersByTimeAsync(0) })
    expect(usReportApi.print).toHaveBeenCalledTimes(1)
    expect(screen.queryByRole('link', { name: '下载 PDF' })).not.toBeInTheDocument()
    // the poll settles the fresh archive - the entry reappears on version 2's url
    await act(async () => { await vi.advanceTimersByTimeAsync(1000) })
    expect(screen.getByRole('link', { name: '下载 PDF' })).toHaveAttribute('href', '/profile/print-pdf/2026/12/10/r90v2.pdf')
  })
})
