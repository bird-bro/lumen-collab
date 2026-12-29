import type { ReportApi } from './report-contracts'
import { loadPrintRenderer } from '@/utils/renderer-asset'

/**
 * The DIRECT print path (user ruling 2026-12-10: the 打印 tile must not open
 * the preview dialog - it drives the printer straight away). The preview
 * dialog's print sequence verbatim, on a TRANSIENT off-screen iframe: fetch
 * the print view, mount the renderer asset, post the batch-5
 * `lumen:print-data` handshake, let the browser print dialog block, then
 * record the print action (IN_DIAGNOSIS rides the compound sign-and-print).
 * Throws verbatim - the caller owns the toast. The paint grace mirrors the
 * dialog's autoPrint arm (the renderer acks nothing).
 */

/** The renderer emits 210mm-wide pages (794px @96dpi); +48px carries the
 *  internal scrollbar so the A4 sheet never clips horizontally. */
const PAGE_WIDTH = 794

export function runDirectPrint(orderId: number, onPrinted: (status: string) => void, usReportApi: ReportApi): Promise<void> {
  return Promise.all([loadPrintRenderer(), usReportApi.printView(orderId)])
    .then(([html, view]) => new Promise<void>((resolve, reject) => {
      const frame = document.createElement('iframe')
      // off-screen, never display:none - the browser needs the frame rendered
      // for contentWindow.print() to reach the printer dialog
      frame.style.cssText = 'position:fixed;right:-9999px;bottom:0;width:'
        + (PAGE_WIDTH + 48) + 'px;height:100vh;border:none;'
      const drop = () => frame.remove()
      frame.onerror = () => {
        drop()
        reject(new Error('渲染器加载失败'))
      }
      frame.onload = () => {
        frame.contentWindow?.postMessage(
          { type: 'lumen:print-data', config: view.template?.config ?? undefined, report: view.report },
          '*',
        )
        window.setTimeout(() => {
          try {
            frame.contentWindow?.print?.()
          } catch (error) {
            drop()
            reject(error instanceof Error ? error : new Error('打印失败'))
            return
          }
          // window.print() blocks until the dialog closes - record after it
          usReportApi.print(orderId)
            .then((next) => {
              drop()
              onPrinted(next.status)
              resolve()
            })
            .catch((error) => {
              drop()
              reject(error)
            })
        }, 300)
      }
      frame.srcdoc = html
      document.body.appendChild(frame)
    }))
}
