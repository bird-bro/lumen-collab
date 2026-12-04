import { Button, InputNumber, Select, Tooltip, theme } from 'antd'
import { useEffect, useRef, useState } from 'react'
import { useNavigate, useParams } from 'react-router-dom'
import * as usOrdersApi from '@/api/us-orders'
import type { UsOrderStatus, UsOrderView } from '@/api/us-orders'
import * as usReportApi from '@/api/us-report'
import { ApiError } from '@/api/client'
import type { ReportInstanceView, ReportOverRangeFlag } from '@/api/us-report'
import { QueueOrderCard } from '../shared/QueueOrderCard'
import { AutoRefreshSwitch, CardListContainer, QuickSearchInput } from '../shared/QueueRail'
import { ConsoleAction } from '@/pages/system/console-shell'
import {
  GENDER_DICT_ID,
  reportStatusChipIndex,
  reportStatusFallbackLabels,
  reportStatusLabels,
  US_REPORT_STATUS_DICT_ID,
  type ReportStatusLabel,
} from '@/utils/dict-items'
import { useDictItems } from '@/hooks/use-dict-items'
import { resolveDictLabel } from '@/utils/dict-items'
import { CaptureFloatWindow } from './CaptureFloatWindow'
import { ImagePanel } from './ImagePanel'
import { TemplatePanel } from './TemplatePanel'
import { HistorySideRail } from './HistorySideRail'

/**
 * The US report workbench (us-report-workflow-web spec delta `web-us-station`
 * § Diagnosis Page Shell): the EIS three-column skeleton — left the FULL
 * diagnosis queue (station-anatomy cards, report slots), center the report
 * paper, right the template/image panel — plus the FAR-RIGHT icon rail (the
 * RCP side-list 同构; 偶发查阅靠边). The page locks viewport (2026-11-25
 * ruling): height fills the shell, scroll absorbs into the columns.
 *
 * Task 2.1 scope: the shell + the queue rail slots (1032 chips via the bridge,
 * 呼叫 action, 我·锁定 badge, the room dropdown) + the enter lock. The writing
 * surface / panels / popovers land in batches 3-4.
 */
const captureTestStream: (() => Promise<MediaStream>) | undefined =
  typeof window !== 'undefined' && '__usCaptureStream' in window
    ? (window as unknown as { __usCaptureStream: () => Promise<MediaStream> }).__usCaptureStream
    : undefined

export default function UsReportPage() {
  const { orderId } = useParams()
  const navigate = useNavigate()
  const { token } = theme.useToken()
  const orderIdNum = Number(orderId)

  // the enter lock (the page's own data fetch — enter IS the read): the
  // lock-conflict path renders the frosted mask (task 2.2).
  const [instance, setInstance] = useState<ReportInstanceView | null>(null)
  const [enterError, setEnterError] = useState<ApiError | null>(null)
  const [content, setContent] = useState<ReportInstanceView['content'] | null>(null)
  const [overRangeFlags, setOverRangeFlags] = useState<ReportOverRangeFlag[]>([])
  const [savedAt, setSavedAt] = useState<Date | null>(null)
  const [captureOpen, setCaptureOpen] = useState(false)
  const [criticalReported, setCriticalReported] = useState(false)
  // the test seam: a fake stream for jsdom (no camera); production
  // leaves it undefined so the component uses navigator.mediaDevices
  const dirtyTimer = useRef<ReturnType<typeof setTimeout> | null>(null)
  const contentRef = useRef(content)
  contentRef.current = content

  // ── the queue rail state (the worklist idiom's mirror, report slots) ──────
  const [statusLabels, setStatusLabels] = useState<ReportStatusLabel[]>(
    reportStatusFallbackLabels(US_REPORT_STATUS_DICT_ID),
  )
  const [counts, setCounts] = useState<Record<UsOrderStatus, number> | null>(null)
  const [rows, setRows] = useState<UsOrderView[]>([])
  const [loading, setLoading] = useState(true)
  const [railSearch, setRailSearch] = useState('')
  const [roomId, setRoomId] = useState<number | null>(null)
  const [rooms, setRooms] = useState<{ id: number; name: string }[]>([])
  const [expandedItems, setExpandedItems] = useState<Record<number, boolean>>({})
  // every chip starts selected (the worklist default — deselecting is the
  // explicit narrowing act)
  const [activeTokens, setActiveTokens] = useState<UsOrderStatus[]>([])

  const dicts = useDictItems([GENDER_DICT_ID])
  const genderItems = dicts[GENDER_DICT_ID]

  const chipIndex = reportStatusChipIndex(statusLabels)

  useEffect(() => {
    let alive = true
    reportStatusLabels(US_REPORT_STATUS_DICT_ID)
      .then((labels) => {
        if (alive) setStatusLabels(labels)
      })
      .catch(() => {
        if (alive) setStatusLabels(reportStatusFallbackLabels(US_REPORT_STATUS_DICT_ID))
      })
    return () => {
      alive = false
    }
  }, [])

  // the 5s autosave (design #2): any content change schedules ONE full-content
  // PUT; the save is IN_DIAGNOSIS-only (the draft endpoint owns the stage gate)
  const scheduleAutosave = (next: ReportInstanceView['content']) => {
    // eslint-disable-next-line no-console
    console.log('DBG scheduleAutosave', next?.findingsText)
    if (dirtyTimer.current) clearTimeout(dirtyTimer.current)
    dirtyTimer.current = setTimeout(() => {
      if (!next || !Number.isFinite(orderIdNum)) return
      usReportApi
        .saveDraft(orderIdNum, next)
        .then((result) => {
          setOverRangeFlags(result.overRangeFlags ?? [])
          setSavedAt(new Date())
        })
        .catch(() => {
          // the next dirty change reschedules — a single missed save never
          // blocks the writing surface (the draft endpoint's failures surface
          // through the indicator's absence, not a modal)
        })
    }, 5000)
  }
  useEffect(() => () => {
    if (dirtyTimer.current) clearTimeout(dirtyTimer.current)
  }, [])

  // the enter lock: once per order id
  useEffect(() => {
    let alive = true
    if (!Number.isFinite(orderIdNum)) return undefined
    usReportApi
      .enterReport(orderIdNum)
      .then((view) => {
        if (alive) {
          setInstance(view)
          setContent(view.content)
          // the enter view MAY carry flags (the draft envelope's steady state);
          // absent = no prior verdicts (the first enter's empty skeleton)
          setOverRangeFlags((view as { overRangeFlags?: ReportOverRangeFlag[] }).overRangeFlags ?? [])
        }
      })
      .catch((error: unknown) => {
        if (error instanceof ApiError && error.code === 'A0440') setEnterError(error)
      })
    return () => {
      alive = false
    }
  }, [orderIdNum])

  // the queue load: the selected chips' token union drives the status IN-set
  useEffect(() => {
    let alive = true
    const status = activeTokens.length ? activeTokens : undefined
    setLoading(true)
    usOrdersApi
      .pageOrders({ pageNum: 1, pageSize: 20, status, roomId: roomId ? [roomId] : null, keyword: railSearch.trim() || null })
      .then((page) => {
        if (!alive) return
        setRows(page.records)
        setLoading(false)
      })
      .catch(() => {
        if (alive) setLoading(false)
      })
    usOrdersApi.statusCounts({ status, roomId: roomId ? [roomId] : null, keyword: railSearch.trim() || null }).then((c) => {
      if (alive) setCounts(c)
    })
    return () => {
      alive = false
    }
  }, [activeTokens, roomId, railSearch])

  useEffect(() => {
    let alive = true
    usOrdersApi.listStationRooms().then((list) => {
      if (alive) setRooms(list)
    })
    return () => {
      alive = false
    }
  }, [])

  const chipCount = (chip: ReportStatusLabel) => chip.tokens.reduce((sum, item) => sum + (counts?.[item] ?? 0), 0)
  const toggleChip = (chip: ReportStatusLabel) => {
    setActiveTokens((prev) =>
      prev.length && chip.tokens.every((item) => prev.includes(item))
        ? prev.filter((item) => !chip.tokens.includes(item))
        : [...new Set([...prev, ...chip.tokens.filter((item) => !prev.includes(item))])],
    )
  }
  const statusHue = (status: UsOrderStatus) => chipIndex.get(status)?.hue ?? null
  // the worklist hueChipColors mirror (the token-name → color pair map — the
  // hue rides the chip pill grammar, never raw hex)
  const hueChipColors = (hue: string | null | undefined, tk: typeof token) => {
    if (hue === 'blue') return { background: tk.colorPrimaryBgHover, color: tk.colorPrimary }
    if (hue === 'green') return { background: tk.colorSuccessBgHover, color: tk.colorSuccess }
    if (hue === 'amber') return { background: tk.colorWarningBgHover, color: tk.colorWarning }
    if (hue === 'red') return { background: tk.colorErrorBgHover, color: tk.colorError }
    return { background: tk.colorFillSecondary, color: tk.colorTextTertiary }
  }
  const reportStatusChip = (row: UsOrderView) => {
    const hue = statusHue(row.status)
    const label = chipIndex.get(row.status)?.label ?? row.status
    const pair = hueChipColors(hue, token)
    return (
      <span
        data-status-hue={hue}
        style={{
          display: 'inline-flex', alignItems: 'center', padding: '6px 12px', lineHeight: 1,
          borderRadius: 999, whiteSpace: 'nowrap', fontWeight: 500,
          border: `1px solid ${pair.color}`, background: pair.background, color: token.colorText,
        }}
      >
        {label}
      </span>
    )
  }

  const chipActive = (chip: ReportStatusLabel) => chip.tokens.every((item) => activeTokens.includes(item))
  const setMeasureValue = (sectionIndex: number, measureIndex: number, value: string) => {
    setContent((prev) => {
      if (!prev) return prev
      const sections = prev.sections.map((section, si) =>
        si !== sectionIndex
          ? section
          : {
              ...section,
              measures: section.measures.map((measure, mi) => (mi !== measureIndex ? measure : { ...measure, value })),
            },
      )
      const next = { ...prev, sections }
      scheduleAutosave(next)
      return next
    })
  }
  const currentRow = rows.find((row) => row.orderId === orderIdNum) ?? null

  return (
    <section style={{ position: 'relative', height: '100%', minHeight: 0, display: 'flex', gap: 4 }}>
      <style>{`.us-over-range.ant-input-number { border-color: ${token.colorError} !important; } .us-over-range input { color: ${token.colorError} !important; }`}</style>
      {enterError && (
        <div
          role="dialog"
          aria-label="报告锁定冲突"
          style={{
            position: 'absolute', inset: 0, zIndex: 100,
            display: 'flex', alignItems: 'center', justifyContent: 'center',
            background: 'rgba(255, 255, 255, 0.72)', backdropFilter: 'blur(6px)',
          }}
        >
          <div style={{ maxWidth: 420, textAlign: 'center', display: 'flex', flexDirection: 'column', gap: 12, padding: '24px 28px', background: token.colorBgContainer, border: `1px solid ${token.colorBorderSecondary}`, borderRadius: 10, boxShadow: token.boxShadowTertiary }}>
            <div style={{ fontSize: 15, fontWeight: 600, color: token.colorText }}>报告锁定冲突</div>
            <div style={{ fontSize: 13, color: token.colorTextSecondary, lineHeight: 1.7 }}>{enterError.msg}</div>
            <Button type="primary" aria-label="退出诊断" onClick={() => navigate('/us/worklist')}>
              退出诊断
            </Button>
          </div>
        </div>
      )}
      {/* ── left: the full diagnosis queue (station-anatomy cards, report slots) ── */}
      <aside
        aria-label="诊断队列"
        style={{ flex: '0 0 400px', width: 400, display: 'flex', flexDirection: 'column', minHeight: 0 }}
      >
        <div
          role="group"
          aria-label="日期导航"
          style={{ display: 'flex', alignItems: 'center', gap: 8, padding: '8px 10px', borderBottom: `1px solid ${token.colorBorderSecondary}`, background: token.colorFillQuaternary, flexWrap: 'nowrap' }}
        >
          <span style={{ display: 'inline-flex', alignItems: 'center', gap: 5, fontSize: 20, minWidth: 0 }}>
            诊断队列
          </span>
          <AutoRefreshSwitch checked onChange={() => undefined} />
        </div>
        <div style={{ display: 'flex', alignItems: 'center', gap: 6, flexWrap: 'wrap', padding: '7px 10px', borderBottom: `1px solid ${token.colorBorderSecondary}`, background: token.colorBgContainer }}>
          {statusLabels.map((chip) => {
            const active = chipActive(chip)
            const pair = hueChipColors(active ? chip.hue : null, token)
            const border = active ? pair.color : token.colorBorder
            return (
              <span
                key={chip.label}
                role="button"
                aria-label={`${chip.label} ${chipCount(chip)}`}
                data-status-hue={chip.hue}
                aria-pressed={active}
                onClick={() => toggleChip(chip)}
                style={{
                  display: 'inline-flex', alignItems: 'center', gap: 6, height: 28, padding: '0 10px',
                  borderRadius: 999, cursor: 'pointer', userSelect: 'none', fontSize: token.fontSize,
                  lineHeight: 1.2, whiteSpace: 'nowrap',
                  border: `1px solid ${border}`,
                  background: active ? pair.background : token.colorBgContainer,
                  color: active ? token.colorText : token.colorTextSecondary,
                }}
              >
                {chip.label}
                <span style={{ fontFamily: 'monospace', fontSize: 11 }}>{chipCount(chip)}</span>
              </span>
            )
          })}
        </div>
        <div style={{ display: 'flex', alignItems: 'center', gap: 6, padding: '7px 10px', borderBottom: `1px solid ${token.colorBorderSecondary}`, background: token.colorBgContainer }}>
          <QuickSearchInput value={railSearch} onChange={(e) => setRailSearch(e.target.value)} />
          <Select
            aria-label="检查室条件"
            allowClear
            placeholder="全部检查室"
            style={{ flex: 'none', minWidth: 128 }}
            size="middle"
            value={roomId ?? undefined}
            onChange={(v) => setRoomId(v ?? null)}
            options={rooms.map((room) => ({ value: room.id, label: room.name }))}
          />
        </div>
        <CardListContainer emptyText="暂无诊断单" loading={loading} count={rows.length}>
          {rows.map((row) => (
            <QueueOrderCard
              key={row.orderId}
              row={row}
              genderItems={genderItems}
              statusHue={statusHue}
              statusChip={reportStatusChip}
              actions={
                <ConsoleAction
                  label="呼叫"
                  icon="call"
                  onClick={() => undefined}
                />
              }
              bandChip={row.orderId === orderIdNum ? <span style={{ fontSize: 12, color: token.colorPrimary, whiteSpace: 'nowrap' }}>我 · 锁定</span> : undefined}
              expanded={!!expandedItems[row.orderId]}
              onToggleItems={() => setExpandedItems((prev) => ({ ...prev, [row.orderId]: !prev[row.orderId] }))}
                          />
          ))}
        </CardListContainer>
      </aside>

      {/* ── center: the report paper (batch 3 fills the writing surface) ── */}
      <main
        aria-label="报告纸面"
        style={{ flex: 1, minWidth: 0, display: 'flex', flexDirection: 'column', background: token.colorBgContainer, border: `1px solid ${token.colorBorderSecondary}`, borderRadius: 8, overflow: 'hidden' }}
      >
        {instance ? (
          <div style={{ padding: 12, display: 'flex', flexDirection: 'column', gap: 8, overflowY: 'auto', minHeight: 0 }}>
            {/* the action bar: the exit tile leads (the navigation action),
                the document actions follow (the enablement matrix rides
                IN_DIAGNOSIS; print is COMPLETED-gated) */}
            <div
              aria-label="动作条"
              style={{ display: 'flex', alignItems: 'center', gap: 6, paddingBottom: 8, borderBottom: `1px solid ${token.colorBorderSecondary}` }}
            >
              <Button aria-label="退出诊断" onClick={() => navigate('/us/worklist')}>退出</Button>
              <Tooltip title={criticalReported ? '危急值已上报（打印将加危急标记）' : '上报后打印版式加危急标记行'}>
                <Button
                  aria-label="危急值"
                  danger={criticalReported}
                  type={criticalReported ? 'primary' : 'default'}
                  onClick={() => setCriticalReported((prev) => !prev)}
                >
                  危急值
                </Button>
              </Tooltip>
              <Tooltip title="提交即签后可用（入口保留，版式/机制归打印提案）">
                <Button aria-label="打印" disabled={instance.status !== 'COMPLETED'}>打印</Button>
              </Tooltip>
              <span style={{ flex: 1 }} />
              <Button
                aria-label="保存草稿"
                onClick={() => content && usReportApi.saveDraft(orderIdNum, content).then((result) => {
                  setOverRangeFlags(result.overRangeFlags ?? [])
                  setSavedAt(new Date())
                }).catch(() => undefined)}
              >
                保存草稿
              </Button>
              <Button
                aria-label="完成报告"
                type="primary"
                disabled={instance.status !== 'IN_DIAGNOSIS'}
                onClick={() => usReportApi.submitReport(orderIdNum).then((view) => {
                  setInstance(view)
                  setContent(view.content)
                }).catch(() => undefined)}
              >
                完成报告
              </Button>
              <Button
                aria-label="放弃"
                danger
                disabled={instance.status !== 'IN_DIAGNOSIS'}
                onClick={() => usReportApi.abandonReport(orderIdNum).then((view) => {
                  setInstance(view)
                  setContent(view.content)
                }).catch(() => undefined)}
              >
                放弃
              </Button>
            </div>
            {savedAt && (
              <span aria-label="已自动保存" style={{ alignSelf: 'flex-end', fontSize: 12, color: token.colorSuccess, display: 'inline-flex', alignItems: 'center', gap: 4 }}>
                <span style={{ width: 6, height: 6, borderRadius: 999, background: token.colorSuccess }} />
                已自动保存 {savedAt.toLocaleTimeString('zh-CN', { hour12: false })}
              </span>
            )}
            <div style={{ fontSize: 13, color: token.colorTextSecondary }}>
              报告 #{instance.id} · 单 {instance.orderId} · {instance.status}
            </div>
            {currentRow && (
              <div
                aria-label="患者条"
                style={{ position: 'relative', border: `1px solid ${token.colorBorderSecondary}`, borderRadius: 8, padding: '10px 14px 11px', background: token.colorFillQuaternary, display: 'flex', flexDirection: 'column', gap: 7 }}
              >
                {/* row 1: identity ‖ the status chip (top-right; no document-title row) */}
                <div data-strip-row style={{ display: 'flex', alignItems: 'center', gap: 12, flexWrap: 'wrap' }}>
                  <span style={{ fontSize: 20, fontWeight: 500 }}>{currentRow.patientSnapshot?.name ?? '无名氏'}</span>
                  {currentRow.patientSnapshot?.gender != null && (
                    <span style={{ fontSize: 16, color: token.colorText }}>
                      {resolveDictLabel(genderItems, currentRow.patientSnapshot.gender)}
                      {currentRow.patientSnapshot.age ? ` · ${currentRow.patientSnapshot.age}` : ''}
                    </span>
                  )}
                  {currentRow.patientSnapshot?.patId && (
                    <span style={{ fontSize: 16, color: token.colorTextTertiary, fontFamily: 'monospace' }}>影像号 {currentRow.patientSnapshot.patId}</span>
                  )}
                  <span style={{ fontSize: 16, color: token.colorTextTertiary, fontFamily: 'monospace' }}>检查号 {currentRow.accessionNo}</span>
                  <span style={{ marginLeft: 'auto', display: 'inline-flex' }}>{reportStatusChip(currentRow)}</span>
                </div>
                {/* row 2: 检查室·设备 ‖ 申请医生 · 申请科室 ‖ 临床诊断 */}
                <div data-strip-row style={{ display: 'flex', alignItems: 'center', gap: 12, flexWrap: 'wrap', fontSize: 13 }}>
                  {currentRow.roomName && (
                    <span style={{ color: token.colorTextSecondary }}>
                      检查室·设备 <b style={{ color: token.colorText, fontWeight: 500 }}>{currentRow.roomName}</b>
                    </span>
                  )}
                  {currentRow.applyDoctor && <span style={{ color: token.colorTextSecondary }}>申请医生 <b style={{ color: token.colorText, fontWeight: 500 }}>{currentRow.applyDoctor}</b></span>}
                  {currentRow.applyDept && <span style={{ color: token.colorTextSecondary }}>申请科室 <b style={{ color: token.colorText, fontWeight: 500 }}>{currentRow.applyDept}</b></span>}
                  {currentRow.note && <span style={{ color: token.colorTextSecondary }}>临床诊断 <b style={{ color: token.colorText, fontWeight: 500 }}>{currentRow.note}</b></span>}
                </div>
                {/* row 3: 检查项目 alone; the US watermark rides the strip's bottom-right */}
                <div data-strip-row style={{ display: 'flex', alignItems: 'center', gap: 8, fontSize: 14 }}>
                  <span style={{ flex: 1, minWidth: 0, color: token.colorTextSecondary }}>
                    检查项目 {currentRow.examItems.map((item) => item.itemName).join('、')}
                  </span>
                  <span
                    data-watermark
                    style={{ flex: 'none', fontSize: 26, fontWeight: 800, letterSpacing: 1, color: 'rgba(43, 95, 217, 0.10)', userSelect: 'none' }}
                  >
                    US
                  </span>
                </div>
              </div>
            )}
            {content && (
              <div className="us-report-paper" style={{ display: 'flex', flexDirection: 'column', gap: 10 }}>
                {/* block 1: 节 — measure-section paragraphs, bare name leads,
                    no 节 N numbering, no card chrome, no add/delete controls (the
                    writing surface cannot mutate the template structure) */}
                {content.sections.map((section, sectionIndex) => (
                  <div key={`${section.name}-${sectionIndex}`} style={{ border: `1px solid ${token.colorBorderSecondary}`, borderRadius: 8, background: token.colorFillQuaternary, padding: '10px 12px' }}>
                    <span
                      style={{ display: 'block', fontSize: 13, fontWeight: 600, color: token.colorText, marginBottom: 8 }}
                    >
                      {section.name}
                    </span>
                    <div
                      style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fill, minmax(300px, 1fr))', gap: 8 }}
                    >
                      {section.measures.map((measure, measureIndex) => {
                        const flagged = overRangeFlags.some(
                          (flag) => flag.sectionIndex === sectionIndex && flag.measureIndex === measureIndex && flag.overRange,
                        )
                        return (
                          <div key={measure.code} style={{ display: 'flex', alignItems: 'center', gap: 6, fontSize: 12.5 }}>
                            <span style={{ flex: 1, minWidth: 0, color: token.colorTextSecondary, overflow: 'hidden', textOverflow: 'ellipsis', whiteSpace: 'nowrap' }}>
                              {measure.label}
                            </span>
                            <span className={flagged ? 'us-over-range ant-input-number-group-wrapper' : undefined} style={{ display: 'inline-flex' }}>
                              <InputNumber
                                aria-label={measure.label}
                                size="small"
                                style={{ flex: 'none', width: 110, ...(flagged ? { borderColor: token.colorError, color: token.colorError } : {}) }}
                                value={measure.value === '' || measure.value == null ? null : Number(measure.value)}
                                onChange={(next) => setMeasureValue(sectionIndex, measureIndex, next == null ? '' : String(next))}
                                suffix={<span style={{ color: token.colorTextTertiary }}>{measure.unit}</span>}
                              />
                            </span>
                          </div>
                        )
                      })}
                    </div>
                  </div>
                ))}
                {/* block 2: 影像学所见 — the findings-level free text, the
                    SINGLE home for prose outside measure rows (260px min) */}
                <label style={{ display: 'flex', flexDirection: 'column', gap: 6 }}>
                  <span style={{ fontSize: 13, fontWeight: 600, color: token.colorText }}>影像学所见</span>
                  <textarea
                    aria-label="影像学所见"
                    style={{ minHeight: 260, border: `1px solid ${token.colorBorderSecondary}`, borderRadius: 8, padding: '10px 12px', fontSize: 13, lineHeight: 1.9, resize: 'vertical', outline: 'none', background: token.colorBgContainer }}
                    value={content.findingsText}
                    onChange={(e) => setContent((prev) => {
                      if (!prev) return prev
                      const next = { ...prev, findingsText: e.target.value }
                      scheduleAutosave(next)
                      return next
                    })}
                  />
                </label>
                {/* block 3: 影像学意见 — the global verdict (160px min, shorter than findings) */}
                <label style={{ display: 'flex', flexDirection: 'column', gap: 6 }}>
                  <span style={{ fontSize: 13, fontWeight: 600, color: token.colorText }}>影像学意见</span>
                  <textarea
                    aria-label="影像学意见"
                    style={{ minHeight: 160, border: `1px solid ${token.colorBorderSecondary}`, borderRadius: 8, padding: '10px 12px', fontSize: 13, lineHeight: 1.9, resize: 'vertical', outline: 'none', background: token.colorBgContainer }}
                    value={content.impression}
                    onChange={(e) => setContent((prev) => {
                      if (!prev) return prev
                      const next = { ...prev, impression: e.target.value }
                      scheduleAutosave(next)
                      return next
                    })}
                  />
                </label>
              </div>
            )}
          </div>
        ) : (
          <div style={{ margin: 'auto', color: token.colorTextTertiary, fontSize: 13 }}>进入报告中…</div>
        )}
      </main>

      {/* ── right: 模板库 + 影像 (batches 3-4 fill) ── */}
      <aside
        aria-label="模板与影像"
        style={{ flex: '0 0 316px', width: 316, display: 'flex', flexDirection: 'column', gap: 4, minHeight: 0 }}
      >
        <div style={{ flex: 1, border: `1px solid ${token.colorBorderSecondary}`, borderRadius: 8, padding: 10, background: token.colorBgContainer, minHeight: 0, display: 'flex', flexDirection: 'column' }}>
          <TemplatePanel onApply={(next) => setContent(next)} />
        </div>
        <div style={{ flex: 1, border: `1px solid ${token.colorBorderSecondary}`, borderRadius: 8, padding: 10, background: token.colorBgContainer, minHeight: 0, display: 'flex', flexDirection: 'column' }}>
          <Button type="primary" aria-label="采集影像" onClick={() => setCaptureOpen(true)} style={{ marginBottom: 10 }}>采集影像</Button>
          <div style={{ flex: 1, minHeight: 0 }}>
            <ImagePanel orderId={orderIdNum} />
          </div>
        </div>
        {captureOpen && (
          <CaptureFloatWindow
            orderId={orderIdNum}
            onClose={() => setCaptureOpen(false)}
            getMediaStream={captureTestStream}
          />
        )}
        {!captureOpen && (
          <button
            type="button"
            aria-label="影像采集 · 已最小化"
            style={{ position: 'fixed', right: 60, bottom: 24, zIndex: 1100, borderRadius: 8, border: `1px solid ${token.colorPrimaryBorder}`, background: token.colorBgContainer, padding: '8px 12px', color: token.colorPrimary, cursor: 'pointer' }}
            onClick={() => setCaptureOpen(true)}
          >
            影像采集 · 已最小化
          </button>
        )}
      </aside>

      {/* ── far right: the icon rail (RCP side-list 同构) ── */}
      <HistorySideRail
        patientUid={currentRow?.patientUid}
        patientName={currentRow?.patientSnapshot?.name ?? undefined}
      />
    </section>
  )
}
