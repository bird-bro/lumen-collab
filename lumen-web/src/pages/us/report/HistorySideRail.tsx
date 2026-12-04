import { HistoryOutlined, MoreOutlined, SwapOutlined, TeamOutlined } from '@ant-design/icons'
import { Badge, Button, Checkbox, Drawer, Empty, Modal, Popover, theme } from 'antd'
import { useEffect, useState } from 'react'
import * as reportApi from '@/api/us-report'
import type { ReportHistoryDetail, ReportHistoryItem } from '@/api/us-report'

/**
 * The far-right icon rail (us-report-workflow-web task 4.4 — the RCP
 * side-list 同构): 历史检查 / 同名检查 / 多人对比(占位) / 操作记录.
 * The two history entries open a leftward popover whose row checks drive
 * the compare drawer (read-only content + images, lock-free).
 */
export function HistorySideRail({ patientUid, patientName }: { patientUid?: number; patientName?: string }) {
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
    <span
      role="button"
      aria-label={label}
      title={label}
      onClick={onClick}
      style={{
        width: 32, height: 32, borderRadius: 8, display: 'inline-flex', alignItems: 'center',
        justifyContent: 'center', color: token.colorTextTertiary, cursor: 'pointer', fontSize: 16,
      }}
    >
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
        style={{
          flex: '0 0 44px', width: 44, display: 'flex', flexDirection: 'column', alignItems: 'center',
          gap: 8, padding: '10px 0', background: token.colorBgContainer,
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
          <span
            role="button"
            aria-label="历史检查"
            title="历史检查"
            style={{
              width: 32, height: 32, borderRadius: 8, display: 'inline-flex', alignItems: 'center',
              justifyContent: 'center', color: token.colorTextTertiary, cursor: 'pointer', fontSize: 16,
            }}
          >
            <Badge count={history.length || undefined} size="small" offset={[2, -2]}>
              <HistoryOutlined />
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
          <span
            role="button"
            aria-label="同名检查"
            title="同名检查"
            style={{
              width: 32, height: 32, borderRadius: 8, display: 'inline-flex', alignItems: 'center',
              justifyContent: 'center', color: token.colorTextTertiary, cursor: 'pointer', fontSize: 16,
            }}
          >
            <Badge count={sameName.length || undefined} size="small" offset={[2, -2]}>
              <TeamOutlined />
            </Badge>
          </span>
        </Popover>
        {railButton('多人对比', <SwapOutlined />, undefined, () => undefined)}
        {railButton('操作记录', <MoreOutlined />, undefined, () => setLogOpen(true))}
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
