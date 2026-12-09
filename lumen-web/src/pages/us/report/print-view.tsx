import { ArrowLeftOutlined, DownloadOutlined, PrinterOutlined } from '@ant-design/icons'
import { Button, message, theme } from 'antd'
import { useCallback, useEffect, useRef, useState } from 'react'
import { useLocation, useNavigate, useParams } from 'react-router-dom'
import * as usReportApi from '@/api/us-report'
import type { ReportPrintView } from '@/api/us-report'
import { ApiError } from '@/api/client'
import { cachedPrintRenderer, loadPrintRenderer } from '@/utils/renderer-asset'

/**
 * The report print view route (report-print-template batch 6 task 6.1; spec
 * delta `web-us-station` § Report Print Tile and Print View): the fullscreen
 * paper preview rendering the RESOLVED template + the REAL report data through
 * the backend renderer asset (the batch-5 `lumen:print-data` postMessage
 * handshake - the payload is a pure passthrough, the shapes are the renderer's
 * own contract verbatim). Preview mode (the default, deep-link safe) has NO
 * side effects; print mode (the 打印 tile's history carry) auto-runs the
 * browser dialog through the iframe and records the print action - the
 * workbench's signed re-enter then renders the 已打印 chip via its own dict
 * vocabulary. The editor font-size preference never reaches this surface.
 */

/** The renderer emits 210mm-wide pages (794px @96dpi); height fits the content. */
const PAGE_WIDTH = 794
const PAGE_HEIGHT = 1123

function pageCss(token: ReturnType<typeof theme.useToken>['token']): string {
  return `
  .uspv { height: 100vh; min-height: 0; box-sizing: border-box; display: flex; flex-direction: column;
    background: ${token.colorFillQuaternary}; }
  .uspv * { box-sizing: border-box; }
  .uspv .pv-bar { display: flex; align-items: center; gap: 8px; flex: none;
    padding: 8px 12px; background: ${token.colorBgContainer}; border-bottom: 1px solid ${token.colorBorderSecondary}; }
  .uspv .pv-bar .t { font-size: 15px; font-weight: 600; color: ${token.colorText}; margin-left: 4px;
    white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }
  .uspv .pv-bar .grow { flex: 1; }
  .uspv .pv-err { flex: none; padding: 8px 12px; font-size: 13px;
    background: ${token.colorErrorBg}; color: ${token.colorError}; }
  .uspv .pv-body { flex: 1; min-height: 0; overflow: auto; padding: 12px;
    display: flex; justify-content: center; align-items: flex-start; }
  .uspv .pv-body iframe { display: block; border: none; background: ${token.colorBgContainer}; }
  `
}

export default function UsReportPrintPage() {
  const { orderId } = useParams()
  const navigate = useNavigate()
  const location = useLocation()
  const { token } = theme.useToken()
  const [messageApi, contextHolder] = message.useMessage()
  const orderIdNum = Number(orderId)
  // print mode rides the 打印 tile's history carry (the workbench-carry idiom);
  // a deep link lands in preview mode - the NO-side-effects default
  const printCarried = (location.state as { mode?: string } | null)?.mode === 'print'

  const [view, setView] = useState<ReportPrintView | null>(null)
  const [loadError, setLoadError] = useState<string | null>(null)
  const [rendererHtml, setRendererHtml] = useState<string | null>(cachedPrintRenderer())
  const [archiveUrl, setArchiveUrl] = useState<string | null>(null)
  const [printing, setPrinting] = useState(false)
  const [frameHeight, setFrameHeight] = useState(PAGE_HEIGHT)
  const frameRef = useRef<HTMLIFrameElement | null>(null)
  const autoArmed = useRef(false)

  useEffect(() => {
    let alive = true
    loadPrintRenderer()
      .then((html) => {
        if (alive) setRendererHtml(html)
      })
      .catch(() => undefined)
    return () => {
      alive = false
    }
  }, [])

  useEffect(() => {
    let alive = true
    if (!Number.isFinite(orderIdNum)) return undefined
    usReportApi
      .printView(orderIdNum)
      .then((data) => {
        if (alive) setView(data)
      })
      .catch((error: unknown) => {
        if (alive) setLoadError(error instanceof ApiError ? error.msg : '打印预览加载失败')
      })
    usReportApi
      .latestPrintLog(orderIdNum)
      .then((log) => {
        if (alive) setArchiveUrl(log?.pdfUrl ?? null)
      })
      .catch(() => undefined)
    return () => {
      alive = false
    }
  }, [orderIdNum])

  // the adaptive frame height (the renderer paginates into stacked pages -
  // a >3-page report must never clip); jsdom never loads srcdoc so the read
  // no-ops there
  const fitFrame = useCallback(() => {
    const doc = frameRef.current?.contentDocument
    if (doc?.body) setFrameHeight(Math.max(doc.body.scrollHeight, PAGE_HEIGHT))
  }, [])

  const postData = useCallback(() => {
    if (!view) return
    frameRef.current?.contentWindow?.postMessage(
      { type: 'lumen:print-data', config: view.template?.config ?? undefined, report: view.report },
      '*',
    )
    fitFrame()
    // a late re-fit for images whose loads grew the body after the first paint
    const timer = window.setTimeout(fitFrame, 600)
    return () => window.clearTimeout(timer)
  }, [view, fitFrame])

  useEffect(() => postData(), [postData])

  /** The print sequence: the browser dialog blocks window.print() until it
   * closes, then the print action records (log row + first-print transition). */
  const runPrint = useCallback(() => {
    frameRef.current?.contentWindow?.print?.()
    setPrinting(true)
    usReportApi
      .print(orderIdNum)
      .then((next) => {
        setView(next)
        return usReportApi
          .latestPrintLog(orderIdNum)
          .then((log) => setArchiveUrl(log?.pdfUrl ?? null))
          .catch(() => undefined)
      })
      .catch((error: unknown) => messageApi.error(error instanceof ApiError ? error.msg : '打印记录失败'))
      .finally(() => setPrinting(false))
  }, [orderIdNum, messageApi])

  // the 打印 tile's carry: ONE auto-run after the renderer paints - the guard
  // keeps re-renders from re-arming (the toolbar 打印 is the explicit reprint)
  useEffect(() => {
    if (!printCarried || !view || !rendererHtml || autoArmed.current) return undefined
    autoArmed.current = true
    const timer = window.setTimeout(runPrint, 300)
    return () => window.clearTimeout(timer)
  }, [printCarried, view, rendererHtml, runPrint])

  return (
    <div className="uspv">
      <style>{pageCss(token)}</style>
      {contextHolder}
      <div className="pv-bar">
        <Button icon={<ArrowLeftOutlined />} aria-label="返回" onClick={() => navigate(`/us/report/${orderIdNum}`)}>
          返回
        </Button>
        <span className="t">{view?.template?.title ?? '报告打印预览'}</span>
        <span className="grow" />
        {archiveUrl && (
          <Button icon={<DownloadOutlined />} aria-label="下载 PDF" href={archiveUrl} target="_blank">
            下载 PDF
          </Button>
        )}
        <Button
          type="primary"
          icon={<PrinterOutlined />}
          aria-label="打印"
          disabled={!view}
          loading={printing}
          onClick={runPrint}
        >
          打印
        </Button>
      </div>
      {loadError && <div className="pv-err">{loadError}</div>}
      <div className="pv-body">
        {rendererHtml && (
          <iframe
            ref={frameRef}
            title="报告打印预览"
            srcDoc={rendererHtml}
            onLoad={fitFrame}
            style={{ width: PAGE_WIDTH, height: frameHeight }}
          />
        )}
      </div>
    </div>
  )
}
