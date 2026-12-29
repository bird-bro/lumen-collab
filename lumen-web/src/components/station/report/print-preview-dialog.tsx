import { DownloadOutlined, PrinterOutlined } from '@ant-design/icons'
import { Button, Modal, message, theme } from 'antd'
import { useCallback, useEffect, useRef, useState } from 'react'
import { useReportWorkbench } from './report-runtime'
import type { ReportPrintView } from './report-contracts'
import { ApiError } from '@/api/client'
import { cachedPrintRenderer, loadPrintRenderer } from '@/utils/renderer-asset'

/**
 * The report preview dialog (user ruling 2026-12-09: the RCP
 * report-preview-dialog floating-dialog form replaces the fullscreen print
 * route - an AntD Modal hugging the A4 width, top-anchored, no footer, the
 * body scrolls). The machinery is the route page's verbatim: the resolved
 * template + report data post to the renderer iframe through the batch-5
 * `lumen:print-data` handshake; preview mode (the 预览 tile) has NO side
 * effects; print mode (the 打印 tile's carry) auto-runs the browser dialog
 * through the iframe ONCE and records the print action - the workbench
 * patches its status chip through onPrinted (the POST response carries the
 * post-action status, so no enterReport re-lock roundtrip).
 */

/** The renderer emits 210mm-wide pages (794px @96dpi); +48px carries the
 *  internal scrollbar so the A4 sheet never clips horizontally. */
const PAGE_WIDTH = 794

/** The archive-poll face (pdf-archive-latest-pending-web): a PENDING newest row
 *  means the after-commit render is still in flight - re-read every 1s until it
 *  settles; the 15-tick cap bounds a wedged sidecar (coordination ruling). */
const ARCHIVE_POLL_INTERVAL = 1000
const ARCHIVE_POLL_MAX = 15

function dialogCss(token: ReturnType<typeof theme.useToken>['token']): string {
  return `
  /* the content shell carries NO padding (AntD's 24px ate the A4 width - the
     paper must own the full modal box); the header leaves the close button's
     corner, title + X share the top row */
  .report-preview-dialog .ant-modal-content { padding: 0; }
  .report-preview-dialog .ant-modal-header { margin-bottom: 0px; padding: 12px 52px 12px 16px;
    border-bottom: 1px solid ${token.colorBorderSecondary}; }
  .report-preview-dialog .ant-modal-body { padding: 0px;
    background: ${token.colorFillQuaternary}; }
  .ppd-title-bar { display: flex; align-items: center; gap: 8px; min-width: 0; }
  .ppd-title-bar .t { font-size: 20px; font-weight: 500; color: ${token.colorText};
    white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }
  .ppd-title-bar .grow { flex: 1; }
  .ppd-err { flex: none; margin-bottom: 12px; padding: 8px 12px; font-size: 13px;
    background: ${token.colorErrorBg}; color: ${token.colorError}; }
  /* the scroll slack (15px vertical-bar) rides in the +48px width - the A4
     page must never clip horizontally */
  .ppd-body { height: calc(100vh - 158px); overflow: hidden; }
  .ppd-body iframe { display: block; border: none; background: ${token.colorBgContainer}; }
  `
}

interface PrintPreviewDialogProps {
  orderId: number
  open: boolean
  /** The 打印 tile's carry: ONE auto-run after the renderer paints (re-renders never re-arm). */
  autoPrint?: boolean
  onClose: () => void
  /** The (post-action) instance status of a recorded print - the workbench chip patch. */
  onPrinted?: (status: string) => void
}

export default function PrintPreviewDialog({
  orderId, open, autoPrint, onClose, onPrinted,
}: PrintPreviewDialogProps) {
  const usReportApi = useReportWorkbench().api.report
  const { token } = theme.useToken()
  const [messageApi, contextHolder] = message.useMessage()
  const [view, setView] = useState<ReportPrintView | null>(null)
  const [loadError, setLoadError] = useState<string | null>(null)
  const [rendererHtml, setRendererHtml] = useState<string | null>(cachedPrintRenderer())
  const [archiveUrl, setArchiveUrl] = useState<string | null>(null)
  const [printing, setPrinting] = useState(false)
  const frameRef = useRef<HTMLIFrameElement | null>(null)
  const autoArmed = useRef(false)
  const archivePollRef = useRef<{ timer: number | null; arm: number }>({ timer: null, arm: 0 })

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

  const stopArchivePoll = useCallback(() => {
    const poll = archivePollRef.current
    if (poll.timer !== null) {
      window.clearInterval(poll.timer)
      poll.timer = null
    }
  }, [])

  /** One fetch+poll face for BOTH entry moments (dialog open; the print POST's
   *  immediate re-read): an ARCHIVED answer sets the fresh url; PENDING (render
   *  in flight) or FAILED keeps the url CLEARED - the older version's url never
   *  substitutes (the stale-download defect); FAILED/null stop the loop, PENDING
   *  re-reads on the capped interval. */
  const fetchArchive = useCallback((id: number) => {
    stopArchivePoll()
    const poll = archivePollRef.current
    const arm = ++poll.arm
    let polls = 0
    const read = (counted: boolean) => {
      usReportApi.pdfArchiveLatest(id).then((latest) => {
        if (poll.arm !== arm) return // a newer arm owns the state now
        if (latest?.archiveStatus === 'ARCHIVED' && latest.pdfUrl) {
          setArchiveUrl(latest.pdfUrl)
        } else {
          setArchiveUrl(null)
        }
        if (!latest || latest.archiveStatus !== 'PENDING') {
          stopArchivePoll()
        } else if (counted && ++polls >= ARCHIVE_POLL_MAX) {
          stopArchivePoll() // the cap counts the INTERVAL re-reads only
        }
      }).catch(() => {
        if (poll.arm === arm) stopArchivePoll()
      })
    }
    read(false)
    poll.timer = window.setInterval(() => read(true), ARCHIVE_POLL_INTERVAL)
  }, [stopArchivePoll])

  useEffect(() => {
    if (!open || !Number.isFinite(orderId)) return undefined
    let alive = true
    // reopen resets the carry guard and the stale reads (the dialog shell
    // stays mounted; only the open flip remounts the iframe)
    setView(null)
    setLoadError(null)
    setArchiveUrl(null)
    autoArmed.current = false
    usReportApi
      .printView(orderId)
      .then((data) => {
        if (alive) setView(data)
      })
      .catch((error: unknown) => {
        if (alive) setLoadError(error instanceof ApiError ? error.msg : '打印预览加载失败')
      })
    fetchArchive(orderId)
    return () => {
      alive = false
      archivePollRef.current.arm += 1
      stopArchivePoll()
    }
  }, [open, orderId, fetchArchive, stopArchivePoll])

  // The PREVIEW-ONLY paper chrome (the management page's own idiom): each
  // .pp-page reads as a distinct A4 sheet - shadow + grey gap, centered - while
  // paper print and the archive PDF stay chrome-free (the host injects it, the
  // renderer asset never does). NO border: the renderer is border-box and a
  // border would eat the sheet's content width (early text wrap). The iframe
  // scrolls INTERNALLY (its body bg is the grey) - the dialog's only scrollbar
  // is the iframe's own.
  const injectChrome = useCallback(() => {
    const doc = frameRef.current?.contentDocument
    if (doc && !doc.getElementById('ppd-paper-chrome')) {
      const style = doc.createElement('style')
      style.id = 'ppd-paper-chrome'
      style.textContent = 'body { background: ' + token.colorFillQuaternary + '; }'
        + ' .pp-page { box-shadow: ' + token.boxShadowSecondary
        + '; margin: 0 auto 16px !important; }'
      doc.head.appendChild(style)
    }
  }, [token])

  const postData = useCallback(() => {
    if (!open || !view) return
    frameRef.current?.contentWindow?.postMessage(
      { type: 'lumen:print-data', config: view.template?.config ?? undefined, report: view.report },
      '*',
    )
    injectChrome()
    // a late re-check for the renderer rebuilding its body after the first paint
    const timer = window.setTimeout(injectChrome, 600)
    return () => window.clearTimeout(timer)
  }, [open, view, injectChrome])

  useEffect(() => postData(), [postData])

  /** The print sequence: the browser dialog blocks window.print() until it
   * closes, then the print action records (log row + first-print transition). */
  const runPrint = useCallback(() => {
    frameRef.current?.contentWindow?.print?.()
    setPrinting(true)
    usReportApi
      .print(orderId)
      .then((next) => {
        setView(next)
        onPrinted?.(next.status)
        // the compound sign's archive is PENDING by construction - the poll
        // waits it out (the stale url clears, the fresh one takes its place)
        fetchArchive(orderId)
      })
      .catch((error: unknown) => messageApi.error(error instanceof ApiError ? error.msg : '打印记录失败'))
      .finally(() => setPrinting(false))
  }, [orderId, messageApi, onPrinted, fetchArchive])

  // the 打印 tile's carry: ONE auto-run after the renderer paints - the guard
  // keeps re-renders from re-arming (the toolbar 打印 is the explicit reprint)
  useEffect(() => {
    if (!open || !autoPrint || !view || !rendererHtml || autoArmed.current) return undefined
    autoArmed.current = true
    const timer = window.setTimeout(runPrint, 300)
    return () => window.clearTimeout(timer)
  }, [open, autoPrint, view, rendererHtml, runPrint])

  return (
    <>
      {contextHolder}
      <Modal
        title={(
          <div className="ppd-title-bar">
            {/* the modal's own verb (user ruling 2026-12-10: the title reads
               预览 - the paper's department-specific print header lives ON the paper) */}
            <span className="t">预览</span>
            <span className="grow" />
            {/* the archive download rides LEFT of 打印 (user ask 2026-12-10); it
               shows ONLY for a signed report with an archived PDF (2026-12-10
               rulings: no PDF file → no button; 诊断中 → no button either) */}
            {archiveUrl && (view?.status === 'COMPLETED' || view?.status === 'PRINTED') && (
              <Button icon={<DownloadOutlined />} aria-label="下载 PDF" href={archiveUrl} target="_blank">
                下载 PDF
              </Button>
            )}
            {/* the print gate rides the main tile's contract (signed || editable):
                REGISTERED/IN_EXAM hide the verb - a pending report cannot print */}
            {view && (view.status === 'IN_DIAGNOSIS' || view.status === 'COMPLETED' || view.status === 'PRINTED') && (
              <Button
                type="primary"
                icon={<PrinterOutlined />}
                aria-label="打印"
                loading={printing}
                onClick={runPrint}
              >
                打印
              </Button>
            )}
          </div>
        )}
        className="report-preview-dialog"
        width="calc(210mm + 96px)"
        style={{ top: 0, paddingBottom: 0 }}
        open={open}
        onCancel={onClose}
        footer={null}
        destroyOnHidden
      >
        <style>{dialogCss(token)}</style>
        {loadError && <div className="ppd-err">{loadError}</div>}
        <div className="ppd-body">
          {rendererHtml && (
            <iframe
              ref={frameRef}
              title="报告打印预览"
              srcDoc={rendererHtml}
              onLoad={injectChrome}
              style={{ width: PAGE_WIDTH + 48, height: '100%' }}
            />
          )}
        </div>
      </Modal>
    </>
  )
}
