import { Badge, Button, Checkbox, Drawer, Empty, theme, Timeline } from 'antd'
import dayjs from 'dayjs'
import { useEffect, useState, type SVGProps } from 'react'
import * as reportApi from '@/api/us-report'
import type { OrderOperationItem, ReportHistoryDetail, ReportHistoryItem } from '@/api/us-report'

/** The fixed action display names (system tokens, not dict rows — unknown tokens fall back to the raw token). */
const OPERATION_ACTION_LABELS: Record<string, string> = {
  REGISTER: '登记', AMEND: '信息修改', CANCEL: '取消登记', ENTER: '进入诊断', REOPEN: '修改报告',
  SAVE_DRAFT: '保存草稿', SUBMIT: '签发', ABANDON: '放弃报告', PASTE: '贴图', UNPIN: '取消贴图',
  REORDER: '贴图排序', CAPTURE: '采集影像', DELETE_CAPTURE: '删除采集', PRINT: '打印',
}

/**
 * The far-right icon rail (us-report-workflow-web task 4.4 — the RCP
 * side-list 同构): 历史检查 / 同名检查 / 多人对比(占位) / 操作记录.
 * Every rail entry opens a right-side drawer (2026-12-14 ruling — rail
 * popups unified to drawers); the history entries' row checks drive the
 * compare drawer (read-only content + images, lock-free).
 */
/** The prototype `us-diagnosis-workbench.html` side-rail glyphs, verbatim (thin-stroke line icons — antd icons read too heavy here). */
function RailSvg(props: SVGProps<SVGSVGElement>) {
  return (
    <svg viewBox="0 0 16 16" fill="none" stroke="currentColor" strokeWidth={1.4} strokeLinecap="round" aria-hidden focusable="false" {...props} />
  )
}

function RailHistoryIcon(props: SVGProps<SVGSVGElement>) {
  return (
    <RailSvg {...props}>
      <path d="M13.4 8A5.4 5.4 0 1 1 8 2.6c2 0 3.8 1.1 4.8 2.7" />
      <path d="M13.3 2.3v3.1h-3.1" />
      <path d="M8 5.1V8l2.3 1.6" />
    </RailSvg>
  )
}

function RailSameNameIcon(props: SVGProps<SVGSVGElement>) {
  return (
    <RailSvg {...props}>
      <circle cx="6.2" cy="5.6" r="2.3" />
      <path d="M2.6 13.2c0-2.4 1.6-4 3.6-4s3.6 1.6 3.6 4" />
      <circle cx="11.6" cy="6.4" r="1.7" />
      <path d="M10.4 13.2c.1-1.8 1.2-3 2.6-3 1.2 0 2.2.9 2.4 2.3" />
    </RailSvg>
  )
}

function RailCompareIcon(props: SVGProps<SVGSVGElement>) {
  return (
    <RailSvg {...props}>
      <rect x="1.8" y="3.6" width="5.2" height="8.8" rx="1" />
      <rect x="9" y="3.6" width="5.2" height="8.8" rx="1" />
      <path d="M8 2.2v11.6" strokeDasharray="1.7 1.5" />
    </RailSvg>
  )
}

function RailLogIcon(props: SVGProps<SVGSVGElement>) {
  return (
    <RailSvg {...props}>
      <path d="M5.4 3.4h8.4M5.4 8h8.4M5.4 12.6h8.4" />
      <circle cx="2.6" cy="3.4" r="1" />
      <circle cx="2.6" cy="8" r="1" />
      <circle cx="2.6" cy="12.6" r="1" />
    </RailSvg>
  )
}

export function HistorySideRail({ patientUid, patientName, orderId, className }: { patientUid?: number; patientName?: string; orderId?: number; className?: string }) {
  const { token } = theme.useToken()
  const [open, setOpen] = useState<'history' | 'sameName' | null>(null)
  const [history, setHistory] = useState<ReportHistoryItem[]>([])
  const [sameName, setSameName] = useState<ReportHistoryItem[]>([])
  const [checked, setChecked] = useState<Set<number>>(new Set())
  const [drawerReports, setDrawerReports] = useState<ReportHistoryDetail[]>([])
  const [drawerOpen, setDrawerOpen] = useState(false)
  const [logOpen, setLogOpen] = useState(false)
  // null = this open's fetch still in flight (rows render once resolved)
  const [operations, setOperations] = useState<OrderOperationItem[] | null>(null)

  useEffect(() => {
    if (!logOpen) return
    let alive = true
    // fetch per open — the log grows while the workbench sits open, so unlike
    // the history buckets above there is no cache
    setOperations(null)
    const request = orderId != null && Number.isFinite(orderId)
      ? reportApi.listReportOperations(orderId)
      : Promise.resolve([])
    request
      .then((rows) => {
        if (alive) setOperations(rows)
      })
      .catch(() => {
        if (alive) setOperations([])
      })
    return () => {
      alive = false
    }
  }, [logOpen, orderId])

  useEffect(() => {
    if (!open) return
    let alive = true
    // cache: a loaded list survives the popover close/reopen (the effect
    // only fires while the matching bucket is empty — no refetch churn that
    // would re-render the rail while the popover layer is open)
    if ((open === 'history' && history.length > 0) || (open === 'sameName' && sameName.length > 0)) {
      return undefined
    }
    const request =
      open === 'history'
        ? patientUid != null
          ? reportApi.listReportHistory({ patUid: patientUid })
          : Promise.resolve([])
        : patientName
          ? reportApi.listReportHistory({ name: patientName })
          : Promise.resolve([])
    request
      .then((rows) => {
        if (!alive) return
        if (open === 'history') setHistory(rows)
        else setSameName(rows)
      })
      .catch(() => {
        if (alive) {
          if (open === 'history') setHistory([])
          else setSameName([])
        }
      })
    return () => {
      alive = false
    }
  }, [open, patientUid, patientName, history.length, sameName.length])

  const rows = open === 'history' ? history : sameName
  const toggleCheck = (id: number) => {
    setChecked((prev) => {
      const next = new Set(prev)
      if (next.has(id)) next.delete(id)
      else next.add(id)
      return next
    })
  }

  const openCompare = async () => {
    const ids = [...checked]
    const details = await Promise.all(
      ids.map((id) => {
        const row = [...history, ...sameName].find((item) => item.reportId === id)
        return reportApi.readReportHistoryDetail(row?.reportId ?? id)
      }),
    )
    setDrawerReports(details)
    setOpen(null)
    setDrawerOpen(true)
  }

  const railButton = (label: string, icon: React.ReactNode, badge?: number, onClick?: () => void) => (
    <span role="button" aria-label={label} title={label} className="side-item" onClick={onClick}>
      <Badge count={badge} size="small" offset={[2, -2]}>
        {icon}
      </Badge>
    </span>
  )

  const listBody = (
    <div style={{ display: 'flex', flexDirection: 'column', gap: 8 }}>
      <div style={{ display: 'flex', flexDirection: 'column', gap: 6 }}>
        {rows.length === 0 ? (
          <Empty image={Empty.PRESENTED_IMAGE_SIMPLE} description="暂无报告" style={{ margin: '12px 0' }} />
        ) : (
          rows.map((row) => (
            <label
              key={row.reportId}
              data-history-id={row.reportId}
              style={{
                display: 'flex', alignItems: 'center', gap: 8, padding: '8px 10px',
                border: `1px solid ${token.colorBorderSecondary}`, borderRadius: 8, cursor: 'pointer',
              }}
            >
              <Checkbox checked={checked.has(row.reportId)} onChange={() => toggleCheck(row.reportId)} />
              <span style={{ flex: 1, minWidth: 0 }}>
                <span style={{ display: 'block', fontSize: 13, fontWeight: 600, color: token.colorText }}>{row.examItemName}</span>
                <span style={{ display: 'block', fontSize: 12, color: token.colorTextTertiary, fontFamily: 'monospace' }}>
                  {row.accessionNo} · {row.signedByName} · {row.signedAt}
                </span>
              </span>
            </label>
          ))
        )}
      </div>
      <Button type="primary" disabled={checked.size === 0} onClick={() => void openCompare()}>
        对比（{checked.size}）
      </Button>
    </div>
  )

  // collapse runs of same-operator ENTER rows with nothing between —
  // re-opening without acting is browsing noise (×N + the most recent
  // time); different operators never merge (lock preemption stays visible)
  const displayOps: { op: OrderOperationItem; count: number }[] = []
  if (operations) {
    for (const op of operations) {
      const prev = displayOps[displayOps.length - 1]
      if (op.action === 'ENTER' && prev?.op.action === 'ENTER' && prev.op.operatorName === op.operatorName) prev.count += 1
      else displayOps.push({ op, count: 1 })
    }
  }

  const logBody = operations === null ? null : operations.length === 0 ? (
    <Empty image={Empty.PRESENTED_IMAGE_SIMPLE} description="暂无操作记录" style={{ margin: '16px 0' }} />
  ) : (
    <Timeline
      items={displayOps.map(({ op, count }) => ({
        children: (
          <div key={op.id} data-operation-id={op.id} style={{ paddingBottom: 4 }}>
            <div style={{ fontSize: 16, fontWeight: 600, color: token.colorText }}>
              {OPERATION_ACTION_LABELS[op.action] ?? op.action}
              {count > 1 ? ` ×${count}` : ''}
            </div>
            {/* an unresolved operator renders as a blank slot — never a dash or placeholder */}
            <div style={{ fontSize: 14, color: token.colorTextTertiary }}>
              {op.operatorName} · {dayjs(op.operateTime).format('YYYY-MM-DD HH:mm')}
            </div>
            {op.detail && (
              <div style={{ fontSize: 14, color: token.colorTextSecondary }}>{op.detail}</div>
            )}
          </div>
        ),
      }))}
    />
  )

  return (
    <>
      <nav
        aria-label="报告侧栏"
        className={className}
        style={{
          flex: '0 0 52px', width: 52, display: 'flex', flexDirection: 'column', alignItems: 'center',
          gap: 10, padding: '10px 0', background: token.colorBgContainer,
          border: `1px solid ${token.colorBorderSecondary}`, borderRadius: 8,
        }}
      >
        <span
          role="button"
          aria-label="历史检查"
          title="历史检查"
          className={open === 'history' ? 'side-item on' : 'side-item'}
          onClick={() => setOpen(open === 'history' ? null : 'history')}
        >
          <Badge count={history.length || undefined} size="small" offset={[2, -2]}>
            <RailHistoryIcon />
          </Badge>
        </span>
        <span
          role="button"
          aria-label="同名检查"
          title="同名检查"
          className={open === 'sameName' ? 'side-item on' : 'side-item'}
          onClick={() => setOpen(open === 'sameName' ? null : 'sameName')}
        >
          <Badge count={sameName.length || undefined} size="small" offset={[2, -2]}>
            <RailSameNameIcon />
          </Badge>
        </span>
        {railButton('多人对比', <RailCompareIcon />, undefined, () => undefined)}
        {railButton('操作记录', <RailLogIcon />, undefined, () => setLogOpen(true))}
      </nav>

      <Drawer
        open={drawerOpen}
        title="历史对比"
        width={960}
        onClose={() => setDrawerOpen(false)}
        styles={{ body: { background: token.colorFillQuaternary } }}
      >
        <div style={{ display: 'grid', gridTemplateColumns: drawerReports.length > 1 ? '1fr 1fr' : '1fr', gap: 12 }}>
          {drawerReports.map((detail) => (
            <div
              key={detail.reportId}
              style={{ background: token.colorBgContainer, border: `1px solid ${token.colorBorderSecondary}`, borderRadius: 8, padding: 12, display: 'flex', flexDirection: 'column', gap: 10 }}
            >
              <div style={{ fontSize: 13, fontWeight: 600 }}>报告 #{detail.reportId} · 单 {detail.orderId}</div>
              <div>
                <div style={{ fontSize: 12, fontWeight: 600, color: token.colorTextSecondary, marginBottom: 4 }}>影像学所见</div>
                <div style={{ fontSize: 13, whiteSpace: 'pre-wrap', color: token.colorText }}>{detail.content.findingsText}</div>
              </div>
              <div>
                <div style={{ fontSize: 12, fontWeight: 600, color: token.colorTextSecondary, marginBottom: 4 }}>影像学意见</div>
                <div style={{ fontSize: 13, whiteSpace: 'pre-wrap', color: token.colorText }}>{detail.content.impression}</div>
              </div>
              {detail.images.length > 0 && (
                <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fill, minmax(96px, 1fr))', gap: 8 }}>
                  {detail.images.map((image) => (
                    <img key={image.id} src={image.url} alt={`贴图 ${image.numberNo}`} style={{ width: '100%', height: 72, objectFit: 'cover', borderRadius: 6 }} />
                  ))}
                </div>
              )}
            </div>
          ))}
        </div>
      </Drawer>

      <Drawer
        open={open === 'history'}
        title="历史检查"
        placement="right"
        width={320}
        onClose={() => setOpen(null)}
        maskClosable={false}
        closable={{ placement: 'end' }}
      >
        {listBody}
      </Drawer>

      <Drawer
        open={open === 'sameName'}
        title="同名检查"
        placement="right"
        width={320}
        onClose={() => setOpen(null)}
        maskClosable={false}
        closable={{ placement: 'end' }}
      >
        {listBody}
      </Drawer>

      <Drawer
        open={logOpen}
        title="操作记录"
        placement="right"
        width={560}
        // clear synchronously on close — the fetch effect's own reset runs
        // after paint, which would flash the previous open's rows on reopen
        onClose={() => {
          setLogOpen(false)
          setOperations(null)
        }}
        maskClosable={false}
        closable={{ placement: 'end' }}
      >
        {logBody}
      </Drawer>
    </>
  )
}
