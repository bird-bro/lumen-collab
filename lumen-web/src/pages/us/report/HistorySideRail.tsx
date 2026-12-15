import {
  CameraOutlined,
  CheckCircleOutlined,
  CloseCircleOutlined,
  DownOutlined,
  EditOutlined,
  FileAddOutlined,
  HistoryOutlined,
  LoginOutlined,
  PictureOutlined,
  PrinterOutlined,
  ReloadOutlined,
  RightOutlined,
  RollbackOutlined,
  SaveOutlined,
} from '@ant-design/icons'
import { Badge, Button, Checkbox, Drawer, Empty, Segmented, Spin, Tag, Timeline, Tooltip, theme } from 'antd'
import dayjs from 'dayjs'
import { useCallback, useEffect, useMemo, useRef, useState, type ReactNode, type SVGProps } from 'react'
import * as reportApi from '@/api/us-report'
import type { OperationFieldChange, OrderOperationItem, ReportHistoryDetail, ReportHistoryItem } from '@/api/us-report'

type RailPanel = 'history' | 'sameName' | 'log'
type LogFilter = 'all' | 'key' | 'changes'

/** The fixed action display names (system tokens, not dict rows — unknown tokens fall back to the raw token). */
const OPERATION_ACTION_LABELS: Record<string, string> = {
  REGISTER: '登记', AMEND: '信息修改', CANCEL: '取消登记', ENTER: '进入诊断', REOPEN: '修改报告',
  SAVE_DRAFT: '保存草稿', SUBMIT: '签发', ABANDON: '放弃报告', PASTE: '贴图', UNPIN: '取消贴图',
  REORDER: '贴图排序', CAPTURE: '采集影像', DELETE_CAPTURE: '删除采集', PRINT: '打印',
}

interface ActionVisual {
  tagColor: string
  icon: ReactNode
  accent: 'primary' | 'success' | 'warning' | 'error' | 'default'
}

const ACTION_VISUALS: Record<string, ActionVisual> = {
  REGISTER: { tagColor: 'blue', icon: <FileAddOutlined />, accent: 'primary' },
  AMEND: { tagColor: 'orange', icon: <EditOutlined />, accent: 'warning' },
  CANCEL: { tagColor: 'red', icon: <CloseCircleOutlined />, accent: 'error' },
  ENTER: { tagColor: 'default', icon: <LoginOutlined />, accent: 'default' },
  REOPEN: { tagColor: 'orange', icon: <RollbackOutlined />, accent: 'warning' },
  SAVE_DRAFT: { tagColor: 'cyan', icon: <SaveOutlined />, accent: 'primary' },
  SUBMIT: { tagColor: 'green', icon: <CheckCircleOutlined />, accent: 'success' },
  ABANDON: { tagColor: 'red', icon: <CloseCircleOutlined />, accent: 'error' },
  PASTE: { tagColor: 'geekblue', icon: <PictureOutlined />, accent: 'primary' },
  UNPIN: { tagColor: 'volcano', icon: <PictureOutlined />, accent: 'error' },
  REORDER: { tagColor: 'blue', icon: <PictureOutlined />, accent: 'primary' },
  CAPTURE: { tagColor: 'blue', icon: <CameraOutlined />, accent: 'primary' },
  DELETE_CAPTURE: { tagColor: 'volcano', icon: <CameraOutlined />, accent: 'error' },
  PRINT: { tagColor: 'purple', icon: <PrinterOutlined />, accent: 'primary' },
}

const NOISE_ACTIONS = new Set(['ENTER', 'SAVE_DRAFT'])
const CHANGE_ACTIONS = new Set(['AMEND', 'REOPEN', 'PASTE', 'UNPIN', 'REORDER'])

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

/** Parses legacy `字段: 旧→新；…` detail strings when structured `changes` is absent. */
function parseLegacyAmendDetail(detail: string): OperationFieldChange[] | null {
  if (!detail.includes('→')) return null
  const parts = detail.split('；').map((s) => s.trim()).filter(Boolean)
  const parsed: OperationFieldChange[] = []
  for (const part of parts) {
    const colonIdx = part.indexOf(':')
    const arrowIdx = part.indexOf('→')
    if (colonIdx <= 0 || arrowIdx <= colonIdx) return null
    parsed.push({
      field: part.slice(0, colonIdx).trim(),
      before: part.slice(colonIdx + 1, arrowIdx).trim() || null,
      after: part.slice(arrowIdx + 1).trim() || null,
    })
  }
  return parsed.length > 0 ? parsed : null
}

function isLongDiff(change: OperationFieldChange): boolean {
  const b = change.before ?? ''
  const a = change.after ?? ''
  return b.includes('\n') || a.includes('\n') || b.length > 28 || a.length > 28
}

function OperationChangesBlock({
  changes,
  defaultExpanded = false,
}: {
  changes: OperationFieldChange[]
  defaultExpanded?: boolean
}) {
  const { token } = theme.useToken()
  const [expanded, setExpanded] = useState(defaultExpanded)
  const longChanges = changes.filter(isLongDiff)
  const shortChanges = changes.filter((c) => !isLongDiff(c))

  return (
    <div style={{ display: 'flex', flexDirection: 'column', gap: 6, marginTop: 8 }}>
      {shortChanges.length > 0 && (
        <div style={{ display: 'flex', flexDirection: 'column', gap: 4 }}>
          {shortChanges.map((c, idx) => (
            <div
              key={`${c.field}-${idx}`}
              style={{
                display: 'flex',
                alignItems: 'baseline',
                flexWrap: 'wrap',
                gap: 6,
                fontSize: 12.5,
                lineHeight: 1.5,
                padding: '4px 8px',
                borderRadius: token.borderRadiusSM,
                background: token.colorFillQuaternary,
              }}
            >
              <span style={{ fontWeight: 600, color: token.colorTextSecondary }}>{c.field}</span>
              <span
                style={{
                  color: token.colorTextTertiary,
                  textDecoration: c.before ? 'line-through' : undefined,
                }}
              >
                {c.before || '（空）'}
              </span>
              <span style={{ color: token.colorTextTertiary }}>→</span>
              <span style={{ color: token.colorPrimary, fontWeight: 500 }}>
                {c.after || '（空）'}
              </span>
            </div>
          ))}
        </div>
      )}

      {longChanges.length > 0 && (
        <div
          style={{
            border: `1px solid ${token.colorBorderSecondary}`,
            borderRadius: token.borderRadiusSM,
            background: token.colorFillQuaternary,
            overflow: 'hidden',
          }}
        >
          <button
            type="button"
            onClick={() => setExpanded((prev) => !prev)}
            style={{
              width: '100%',
              display: 'flex',
              alignItems: 'center',
              justifyContent: 'space-between',
              gap: 8,
              padding: '6px 10px',
              border: 'none',
              background: 'transparent',
              cursor: 'pointer',
              fontSize: 12.5,
              fontWeight: 500,
              color: token.colorPrimary,
              textAlign: 'left',
            }}
          >
            <span>
              {expanded ? '收起修改前后对比' : `查看修改前后对比（${longChanges.map((c) => c.field).join('、')}）`}
            </span>
            {expanded ? <DownOutlined style={{ fontSize: 11 }} /> : <RightOutlined style={{ fontSize: 11 }} />}
          </button>

          {expanded && (
            <div
              style={{
                display: 'flex',
                flexDirection: 'column',
                gap: 8,
                padding: '8px 10px 10px',
                borderTop: `1px solid ${token.colorBorderSecondary}`,
                background: token.colorBgContainer,
              }}
            >
              {longChanges.map((c, idx) => (
                <div key={`${c.field}-long-${idx}`} style={{ display: 'flex', flexDirection: 'column', gap: 4 }}>
                  <div style={{ fontSize: 12.5, fontWeight: 600, color: token.colorText }}>{c.field}</div>
                  <div
                    style={{
                      padding: '6px 8px',
                      borderRadius: token.borderRadiusSM,
                      background: token.colorErrorBg,
                      border: `1px solid ${token.colorErrorBorder}`,
                      fontSize: 12.5,
                      color: token.colorTextSecondary,
                      whiteSpace: 'pre-wrap',
                      wordBreak: 'break-word',
                    }}
                  >
                    <span style={{ fontWeight: 600, color: token.colorError, marginRight: 6 }}>修改前</span>
                    {c.before || '（空）'}
                  </div>
                  <div
                    style={{
                      padding: '6px 8px',
                      borderRadius: token.borderRadiusSM,
                      background: token.colorSuccessBg,
                      border: `1px solid ${token.colorSuccessBorder}`,
                      fontSize: 12.5,
                      color: token.colorText,
                      whiteSpace: 'pre-wrap',
                      wordBreak: 'break-word',
                    }}
                  >
                    <span style={{ fontWeight: 600, color: token.colorSuccess, marginRight: 6 }}>修改后</span>
                    {c.after || '（空）'}
                  </div>
                </div>
              ))}
            </div>
          )}
        </div>
      )}
    </div>
  )
}

export function HistorySideRail({
  patientUid,
  patientName,
  orderId,
  refreshTrigger,
  className,
}: {
  patientUid?: number
  patientName?: string
  orderId?: number
  refreshTrigger?: string | number
  className?: string
}) {
  const { token } = theme.useToken()
  const [activePanel, setActivePanel] = useState<RailPanel | null>(null)
  const [history, setHistory] = useState<ReportHistoryItem[]>([])
  const [sameName, setSameName] = useState<ReportHistoryItem[]>([])
  const [checked, setChecked] = useState<Set<number>>(new Set())
  const [drawerReports, setDrawerReports] = useState<ReportHistoryDetail[]>([])
  const [drawerOpen, setDrawerOpen] = useState(false)
  const [operations, setOperations] = useState<OrderOperationItem[] | null>(null)
  const [logLoading, setLogLoading] = useState(false)
  const [logFilter, setLogFilter] = useState<LogFilter>('all')
  const [toggledDates, setToggledDates] = useState<Record<string, boolean>>({})
  const fetchedOrderIdRef = useRef<number | undefined>(undefined)

  const togglePanel = (panel: RailPanel) => {
    setActivePanel((prev) => (prev === panel ? null : panel))
  }

  const fetchOperations = useCallback((targetOrderId?: number) => {
    if (targetOrderId == null || !Number.isFinite(targetOrderId)) {
      fetchedOrderIdRef.current = targetOrderId
      setOperations([])
      setLogLoading(false)
      return () => undefined
    }
    let alive = true
    setLogLoading(true)
    reportApi.listReportOperations(targetOrderId)
      .then((rows) => {
        if (!alive) return
        fetchedOrderIdRef.current = targetOrderId
        setOperations(rows)
      })
      .catch(() => {
        if (!alive) return
        if (fetchedOrderIdRef.current !== targetOrderId) setOperations([])
      })
      .finally(() => {
        if (alive) setLogLoading(false)
      })
    return () => {
      alive = false
    }
  }, [])

  // Clear stale rows only when orderId actually switches (avoid close/reopen flicker for the same order)
  useEffect(() => {
    if (fetchedOrderIdRef.current !== undefined && fetchedOrderIdRef.current !== orderId) {
      setOperations(null)
      setToggledDates({})
    }
  }, [orderId])

  useEffect(() => {
    if (activePanel !== 'log') return undefined
    return fetchOperations(orderId)
  }, [activePanel, orderId, refreshTrigger, fetchOperations])

  useEffect(() => {
    if (activePanel !== 'history' && activePanel !== 'sameName') return undefined
    let alive = true
    if ((activePanel === 'history' && history.length > 0) || (activePanel === 'sameName' && sameName.length > 0)) {
      return undefined
    }
    const request =
      activePanel === 'history'
        ? patientUid != null
          ? reportApi.listReportHistory({ patUid: patientUid })
          : Promise.resolve([])
        : patientName
          ? reportApi.listReportHistory({ name: patientName })
          : Promise.resolve([])
    request
      .then((rows) => {
        if (!alive) return
        if (activePanel === 'history') setHistory(rows)
        else setSameName(rows)
      })
      .catch(() => {
        if (alive) {
          if (activePanel === 'history') setHistory([])
          else setSameName([])
        }
      })
    return () => {
      alive = false
    }
  }, [activePanel, patientUid, patientName, history.length, sameName.length])

  const rows = activePanel === 'history' ? history : sameName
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
    setActivePanel(null)
    setDrawerOpen(true)
  }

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

  // Collapse runs of same-operator ENTER rows with nothing between —
  // re-opening without acting is browsing noise (×N + the most recent time)
  const displayOps = useMemo(() => {
    const folded: { op: OrderOperationItem; count: number }[] = []
    if (!operations) return folded
    for (const op of operations) {
      const prev = folded[folded.length - 1]
      if (op.action === 'ENTER' && prev?.op.action === 'ENTER' && prev.op.operatorName === op.operatorName) {
        prev.count += 1
      } else {
        folded.push({ op, count: 1 })
      }
    }
    return folded
  }, [operations])

  const filteredOps = useMemo(() => {
    if (logFilter === 'all') return displayOps
    if (logFilter === 'key') {
      return displayOps.filter(({ op }) => !NOISE_ACTIONS.has(op.action))
    }
    return displayOps.filter(
      ({ op }) => (op.changes && op.changes.length > 0) || CHANGE_ACTIONS.has(op.action),
    )
  }, [displayOps, logFilter])

  const dateGroups = useMemo(() => {
    const groups: { dateKey: string; items: { op: OrderOperationItem; count: number }[] }[] = []
    const byDate = new Map<string, { op: OrderOperationItem; count: number }[]>()
    for (const entry of filteredOps) {
      const parsed = dayjs(entry.op.operateTime)
      const dateKey = parsed.isValid() ? parsed.format('YYYY-MM-DD') : '未知日期'
      let bucket = byDate.get(dateKey)
      if (!bucket) {
        bucket = []
        byDate.set(dateKey, bucket)
        groups.push({ dateKey, items: bucket })
      }
      bucket.push(entry)
    }
    return groups
  }, [filteredOps])

  const todayKey = dayjs().format('YYYY-MM-DD')
  const yesterdayKey = dayjs().subtract(1, 'day').format('YYYY-MM-DD')
  const dateBadgeText = (dateKey: string) => {
    if (dateKey === todayKey) return '今天'
    if (dateKey === yesterdayKey) return '昨天'
    return null
  }

  const accentColor = (accent: ActionVisual['accent']) => {
    if (accent === 'primary') return token.colorPrimary
    if (accent === 'success') return token.colorSuccess
    if (accent === 'warning') return token.colorWarning
    if (accent === 'error') return token.colorError
    return token.colorTextTertiary
  }

  const accentBg = (accent: ActionVisual['accent']) => {
    if (accent === 'primary') return token.colorPrimaryBg
    if (accent === 'success') return token.colorSuccessBg
    if (accent === 'warning') return token.colorWarningBg
    if (accent === 'error') return token.colorErrorBg
    return token.colorBgContainer
  }

  const foldedCount = operations ? operations.length - displayOps.length : 0

  const logBody = operations === null ? (
    <div style={{ display: 'flex', flexDirection: 'column', alignItems: 'center', gap: 8, padding: '56px 16px' }}>
      <Spin />
      <span style={{ fontSize: 12.5, color: token.colorTextTertiary }}>加载操作记录…</span>
    </div>
  ) : operations.length === 0 ? (
    <Empty image={Empty.PRESENTED_IMAGE_SIMPLE} description="暂无操作记录" style={{ margin: '40px 16px' }} />
  ) : (
    <div style={{ display: 'flex', flexDirection: 'column', minHeight: '100%' }}>
      <div
        style={{
          position: 'sticky',
          top: 0,
          zIndex: 2,
          display: 'flex',
          alignItems: 'center',
          justifyContent: 'space-between',
          gap: 12,
          padding: '10px 16px',
          background: token.colorBgContainer,
          borderBottom: `1px solid ${token.colorBorderSecondary}`,
        }}
      >
        <Segmented<LogFilter>
          size="middle"
          value={logFilter}
          onChange={(next) => {
            setLogFilter(next)
            setToggledDates({})
          }}
          options={[
            { label: '全部', value: 'all' },
            { label: '关键节点', value: 'key' },
            { label: '仅改内容', value: 'changes' },
          ]}
        />
        <Tooltip
          title={foldedCount > 0 ? `原始 ${operations.length} 条记录，已合并 ${foldedCount} 次重复进入诊断` : undefined}
        >
          <span style={{ fontSize: 12.5, color: token.colorTextTertiary, whiteSpace: 'nowrap' }}>
            共 <span style={{ color: token.colorTextSecondary, fontWeight: 500 }}>{filteredOps.length}</span> 项
          </span>
        </Tooltip>
      </div>

      <div style={{ padding: '16px 16px 20px' }}>
        {filteredOps.length === 0 ? (
        <Empty
          image={Empty.PRESENTED_IMAGE_SIMPLE}
          description="当前筛选条件下暂无记录"
          style={{ margin: '24px 0' }}
        >
          <Button size="small" onClick={() => setLogFilter('all')}>查看全部</Button>
        </Empty>
      ) : (
        <>
          <style>{`
            .us-oplog-timeline .ant-timeline-item { padding-bottom: 0; margin-bottom: 12px; }
            .us-oplog-timeline .ant-timeline-item:last-child { margin-bottom: 0; }
            .us-oplog-timeline .ant-timeline-item-content { inset-block-start: 0; min-height: 0; margin-inline-start: 36px; }
            .us-oplog-timeline .ant-timeline-item-head-custom { background: transparent; padding-block: 0; inset-block-start: 50%; inset-inline-start: 12px; transform: translate(-50%, -50%); }
            .us-oplog-timeline .ant-timeline-item-tail { inset-inline-start: 11px; }
            .us-oplog-timeline .ant-timeline-item:first-child:not(:last-child) > .ant-timeline-item-tail { inset-block-start: 50%; height: calc(50% + 12px); }
            .us-oplog-timeline .ant-timeline-item:not(:first-child):not(:last-child) > .ant-timeline-item-tail { inset-block-start: 0; height: calc(100% + 12px); }
            .us-oplog-timeline .ant-timeline-item:last-child:not(:first-child) > .ant-timeline-item-tail { display: block; inset-block-start: 0; height: 50%; }
            .us-oplog-timeline .ant-timeline-item:only-child > .ant-timeline-item-tail { display: none; }
          `}</style>
          <div style={{ display: 'flex', flexDirection: 'column', gap: 14 }}>
            {dateGroups.map(({ dateKey, items }, groupIndex) => {
              const expanded = toggledDates[dateKey] ?? (groupIndex === 0)
              const relBadge = dateBadgeText(dateKey)
              return (
                <div key={dateKey} data-operation-date={dateKey} style={{ display: 'flex', flexDirection: 'column', gap: 10 }}>
                  <button
                    type="button"
                    aria-expanded={expanded}
                    onClick={() => setToggledDates((prev) => ({ ...prev, [dateKey]: !expanded }))}
                    style={{
                      display: 'flex',
                      alignItems: 'center',
                      justifyContent: 'space-between',
                      gap: 8,
                      width: '100%',
                      padding: '7px 12px',
                      borderRadius: token.borderRadiusLG,
                      border: `1px solid ${token.colorBorderSecondary}`,
                      background: token.colorBgContainer,
                      cursor: 'pointer',
                      textAlign: 'left',
                    }}
                  >
                    <span style={{ display: 'inline-flex', alignItems: 'center', gap: 8 }}>
                      {expanded
                        ? <DownOutlined style={{ fontSize: 11, color: token.colorTextTertiary }} />
                        : <RightOutlined style={{ fontSize: 11, color: token.colorTextTertiary }} />}
                      <span style={{ fontSize: 13, fontWeight: 600, fontFamily: 'monospace', color: token.colorText }}>
                        {dateKey}
                      </span>
                      {relBadge && (
                        <Tag color="blue" style={{ margin: 0, fontSize: 11.5, lineHeight: '18px' }}>
                          {relBadge}
                        </Tag>
                      )}
                    </span>
                    <span style={{ fontSize: 12, color: token.colorTextTertiary }}>
                      {items.length} 项
                    </span>
                  </button>

                  {expanded && (
                    <Timeline
                      className="us-oplog-timeline"
                      style={{ paddingTop: 2 }}
                      items={items.map(({ op, count }) => {
                        const visual = ACTION_VISUALS[op.action] ?? {
                          tagColor: 'default',
                          icon: <HistoryOutlined />,
                          accent: 'default' as const,
                        }
                        const dotFg = accentColor(visual.accent)
                        const dotFill = accentBg(visual.accent)
                        const structuredChanges =
                          op.changes && op.changes.length > 0
                            ? op.changes
                            : op.detail
                              ? parseLegacyAmendDetail(op.detail)
                              : null
                        const showPlainDetail = Boolean(op.detail && (!structuredChanges || op.action !== 'AMEND'))
                        const detailText =
                          op.action === 'REOPEN' && (op.detail === '已诊断' || op.detail === '已打印')
                            ? `重开前状态：${op.detail}`
                            : op.detail

                        return {
                          dot: (
                            <span
                              style={{
                                width: 24,
                                height: 24,
                                borderRadius: '50%',
                                display: 'inline-flex',
                                alignItems: 'center',
                                justifyContent: 'center',
                                background: token.colorBgContainer,
                              }}
                            >
                              <span
                                style={{
                                  width: 24,
                                  height: 24,
                                  borderRadius: '50%',
                                  display: 'inline-flex',
                                  alignItems: 'center',
                                  justifyContent: 'center',
                                  fontSize: 12,
                                  color: dotFg,
                                  background: dotFill,
                                  border: `1px solid ${token.colorBorderSecondary}`,
                                }}
                              >
                                {visual.icon}
                              </span>
                            </span>
                          ),
                          children: (
                            <div
                              key={op.id}
                              data-operation-id={op.id}
                              style={{
                                padding: '10px 12px',
                                borderRadius: token.borderRadiusLG,
                                background: token.colorBgContainer,
                                border: `1px solid ${token.colorBorderSecondary}`,
                                borderLeft: `3px solid ${dotFg}`,
                                boxShadow: token.boxShadowTertiary,
                              }}
                            >
                              <div
                                style={{
                                  display: 'flex',
                                  alignItems: 'center',
                                  justifyContent: 'space-between',
                                  gap: 8,
                                  flexWrap: 'wrap',
                                }}
                              >
                                <div style={{ display: 'inline-flex', alignItems: 'center', gap: 6 }}>
                                  <Tag
                                    color={visual.tagColor}
                                    style={{ margin: 0, fontWeight: 600, fontSize: 13, lineHeight: '20px' }}
                                  >
                                    {OPERATION_ACTION_LABELS[op.action] ?? op.action}
                                  </Tag>
                                  {count > 1 && (
                                    <Tag style={{ margin: 0, fontSize: 12 }}>×{count}</Tag>
                                  )}
                                </div>
                                <div style={{ fontSize: 12.5, color: token.colorTextTertiary }}>
                                  {op.operatorName ? (
                                    <>
                                      <span style={{ color: token.colorTextSecondary, fontWeight: 500 }}>
                                        {op.operatorName}
                                      </span>
                                      {' · '}
                                    </>
                                  ) : null}
                                  <span style={{ fontFamily: 'monospace' }}>
                                    {dayjs(op.operateTime).format('HH:mm')}
                                  </span>
                                </div>
                              </div>

                              {showPlainDetail && detailText && (
                                <div
                                  style={{
                                    marginTop: 6,
                                    fontSize: 13,
                                    lineHeight: 1.55,
                                    color: token.colorTextSecondary,
                                  }}
                                >
                                  {detailText}
                                </div>
                              )}

                              {structuredChanges && structuredChanges.length > 0 && (
                                <OperationChangesBlock
                                  changes={structuredChanges}
                                  defaultExpanded={op.action === 'SUBMIT'}
                                />
                              )}
                            </div>
                          ),
                        }
                      })}
                    />
                  )}
                </div>
              )
            })}
          </div>
        </>
        )}
      </div>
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
        <span
          role="button"
          aria-label="历史检查"
          title="历史检查"
          className={activePanel === 'history' ? 'side-item on' : 'side-item'}
          onClick={() => togglePanel('history')}
        >
          <Badge count={history.length || undefined} size="small" offset={[2, -2]}>
            <RailHistoryIcon />
          </Badge>
        </span>
        <span
          role="button"
          aria-label="同名检查"
          title="同名检查"
          className={activePanel === 'sameName' ? 'side-item on' : 'side-item'}
          onClick={() => togglePanel('sameName')}
        >
          <Badge count={sameName.length || undefined} size="small" offset={[2, -2]}>
            <RailSameNameIcon />
          </Badge>
        </span>
        <span
          role="button"
          aria-label="多人对比"
          title="多人对比"
          className="side-item"
          onClick={() => undefined}
        >
          <RailCompareIcon />
        </span>
        <span
          role="button"
          aria-label="操作记录"
          title="操作记录"
          className={activePanel === 'log' ? 'side-item on' : 'side-item'}
          onClick={() => togglePanel('log')}
        >
          <RailLogIcon />
        </span>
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
        open={activePanel === 'history'}
        title="历史检查"
        placement="right"
        width={340}
        mask={false}
        onClose={() => setActivePanel(null)}
        closable={{ placement: 'end' }}
      >
        {listBody}
      </Drawer>

      <Drawer
        open={activePanel === 'sameName'}
        title="同名检查"
        placement="right"
        width={340}
        mask={false}
        onClose={() => setActivePanel(null)}
        closable={{ placement: 'end' }}
      >
        {listBody}
      </Drawer>

      <Drawer
        open={activePanel === 'log'}
        title="操作记录"
        placement="right"
        width={540}
        mask={false}
        onClose={() => setActivePanel(null)}
        closable={{ placement: 'end' }}
        extra={(
          <Tooltip title="刷新">
            <Button
              type="text"
              size="small"
              aria-label="刷新操作记录"
              icon={<ReloadOutlined spin={logLoading} />}
              onClick={() => void fetchOperations(orderId)}
            />
          </Tooltip>
        )}
        styles={{ body: { background: token.colorBgLayout, padding: 0 } }}
      >
        {logBody}
      </Drawer>
    </>
  )
}
