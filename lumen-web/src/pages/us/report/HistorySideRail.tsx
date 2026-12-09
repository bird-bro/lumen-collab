import { Badge, Button, Checkbox, Drawer, Empty, Modal, Popover, theme } from 'antd'
import { useEffect, useState, type SVGProps } from 'react'
import * as reportApi from '@/api/us-report'
import type { ReportHistoryDetail, ReportHistoryItem } from '@/api/us-report'

/**
 * The far-right icon rail (us-report-workflow-web task 4.4 — the RCP
 * side-list 同构): 历史检查 / 同名检查 / 多人对比(占位) / 操作记录.
 * The two history entries open a leftward popover whose row checks drive
 * the compare drawer (read-only content + images, lock-free).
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

export function HistorySideRail({ patientUid, patientName, className }: { patientUid?: number; patientName?: string; className?: string }) {
  const { token } = theme.useToken()
  const [open, setOpen] = useState<'history' | 'sameName' | null>(null)
  const [history, setHistory] = useState<ReportHistoryItem[]>([])
  const [sameName, setSameName] = useState<ReportHistoryItem[]>([])
  const [checked, setChecked] = useState<Set<number>>(new Set())
  const [drawerReports, setDrawerReports] = useState<ReportHistoryDetail[]>([])
  const [drawerOpen, setDrawerOpen] = useState(false)
  const [logOpen, setLogOpen] = useState(false)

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
    setDrawerOpen(true)
  }

  const railButton = (label: string, icon: React.ReactNode, badge?: number, onClick?: () => void) => (
    <span role="button" aria-label={label} title={label} className="side-item" onClick={onClick}>
      <Badge count={badge} size="small" offset={[2, -2]}>
        {icon}
      </Badge>
    </span>
  )

  const popoverContent = (
    <div style={{ width: 298, display: 'flex', flexDirection: 'column', gap: 8 }}>
      <div style={{ maxHeight: 320, overflowY: 'auto', display: 'flex', flexDirection: 'column', gap: 6 }}>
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
        <Popover
          open={open === 'history'}
          onOpenChange={(visible) => setOpen(visible ? 'history' : null)}
          placement="left"
          title="历史检查"
          content={popoverContent}
          trigger="click"
        >
          <span role="button" aria-label="历史检查" title="历史检查" className={open === 'history' ? 'side-item on' : 'side-item'}>
            <Badge count={history.length || undefined} size="small" offset={[2, -2]}>
              <RailHistoryIcon />
            </Badge>
          </span>
        </Popover>
        <Popover
          open={open === 'sameName'}
          onOpenChange={(visible) => setOpen(visible ? 'sameName' : null)}
          placement="left"
          title="同名检查"
          content={popoverContent}
          trigger="click"
        >
          <span role="button" aria-label="同名检查" title="同名检查" className={open === 'sameName' ? 'side-item on' : 'side-item'}>
            <Badge count={sameName.length || undefined} size="small" offset={[2, -2]}>
              <RailSameNameIcon />
            </Badge>
          </span>
        </Popover>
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

      <Modal
        open={logOpen}
        title="操作记录"
        footer={null}
        onCancel={() => setLogOpen(false)}
        getContainer={false}
      >
        <Empty image={Empty.PRESENTED_IMAGE_SIMPLE} description="操作时间线（后续提案接入）" style={{ margin: '16px 0' }} />
      </Modal>
    </>
  )
}
