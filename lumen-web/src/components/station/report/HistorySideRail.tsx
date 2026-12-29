import {
  AlertOutlined,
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
import { Badge, Button, Checkbox, DatePicker, Drawer, Empty, Input, Modal, Segmented, Spin, Tag, Timeline, Tooltip, theme } from 'antd'
import dayjs, { type Dayjs } from 'dayjs'
import { useCallback, useEffect, useMemo, useRef, useState, type ReactNode, type SVGProps } from 'react'
import { QueueOrderCard } from '@/pages/us/shared/QueueOrderCard'
import { rangePresets } from '@/utils/date-presets'
import { GENDER_DICT_ID } from '@/utils/dict-items'
import { useDictItems } from '@/hooks/use-dict-items'
import { hueChipColors } from '@/pages/us/shared/chip-colors'
import { useReportWorkbench } from './report-runtime'
import type { OperationFieldChange, OrderOperationItem, ReportCompareCandidate, ReportHistoryItem,
  ReportOrderView, ReportOrderStatus, ReportStatusLabel } from './report-contracts'
import { ReportCompareDrawer, type CompareCurrentColumn, type CompareWritePair, type CompareWriteSource } from './ReportCompareDrawer'

const { RangePicker } = DatePicker

type RailPanel = 'history' | 'sameName' | 'multi' | 'log'
type LogFilter = 'all' | 'key' | 'changes'

/** The fixed action display names (system tokens, not dict rows — unknown tokens fall back to the raw token). */
const OPERATION_ACTION_LABELS: Record<string, string> = {
  REGISTER: '登记', AMEND: '信息修改', CANCEL: '取消登记', ENTER: '进入诊断', REOPEN: '修改报告',
  SAVE_DRAFT: '保存草稿', SUBMIT: '签发', ABANDON: '放弃报告', PASTE: '贴图', UNPIN: '取消贴图',
  REORDER: '贴图排序', CAPTURE: '采集影像', DELETE_CAPTURE: '删除采集', PRINT: '打印',
  CRITICAL_REPORT: '危急值上报', CRITICAL_REPLACE: '危急值更正', CRITICAL_CONFIRM: '危急值确认', CRITICAL_CANCEL: '危急值撤销',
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
  CRITICAL_REPORT: { tagColor: 'red', icon: <AlertOutlined />, accent: 'error' },
  CRITICAL_REPLACE: { tagColor: 'red', icon: <AlertOutlined />, accent: 'error' },
  CRITICAL_CONFIRM: { tagColor: 'green', icon: <AlertOutlined />, accent: 'success' },
  CRITICAL_CANCEL: { tagColor: 'default', icon: <AlertOutlined />, accent: 'default' },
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

type DiffSeg = { type: 'same' | 'del' | 'ins'; text: string }

type SegmenterLike = { segment(text: string): Iterable<{ segment: string }> }
const wordSegmenter = (() => {
  const Ctor = (Intl as unknown as { Segmenter?: new (locale: string, options: { granularity: string }) => SegmenterLike }).Segmenter
  try {
    return Ctor ? new Ctor('zh', { granularity: 'word' }) : null
  } catch {
    return null
  }
})()

function diffTokens(text: string): string[] {
  if (!wordSegmenter) return Array.from(text)
  return Array.from(wordSegmenter.segment(text), (s) => s.segment)
}

/** Word-level LCS diff (git word-diff); oversized inputs fall back to one del + one ins run. */
function diffSegments(before: string, after: string): DiffSeg[] {
  const a = diffTokens(before)
  const b = diffTokens(after)
  const n = a.length
  const m = b.length
  if (n === 0 || m === 0 || n * m > 4_000_000) {
    const segs: DiffSeg[] = []
    if (n > 0) segs.push({ type: 'del', text: before })
    if (m > 0) segs.push({ type: 'ins', text: after })
    return segs
  }
  const dp = Array.from({ length: n + 1 }, () => new Int32Array(m + 1))
  for (let i = n - 1; i >= 0; i--) {
    const ai = a[i]
    for (let j = m - 1; j >= 0; j--) {
      dp[i][j] = ai === b[j] ? dp[i + 1][j + 1] + 1 : Math.max(dp[i + 1][j], dp[i][j + 1])
    }
  }
  const segs: DiffSeg[] = []
  const push = (type: DiffSeg['type'], text: string) => {
    const last = segs[segs.length - 1]
    if (last && last.type === type) last.text += text
    else segs.push({ type, text })
  }
  let i = 0
  let j = 0
  while (i < n && j < m) {
    if (a[i] === b[j]) {
      push('same', a[i])
      i += 1
      j += 1
    } else if (dp[i + 1][j] >= dp[i][j + 1]) {
      push('del', a[i])
      i += 1
    } else {
      push('ins', b[j])
      j += 1
    }
  }
  while (i < n) {
    push('del', a[i])
    i += 1
  }
  while (j < m) {
    push('ins', b[j])
    j += 1
  }
  return segs
}

function LongDiffText({ before, after }: { before: string | null; after: string | null }) {
  const { token } = theme.useToken()
  const segs = useMemo(() => diffSegments(before ?? '', after ?? ''), [before, after])
  return (
    <div
      data-diff-text=""
      style={{
        padding: '6px 8px',
        borderRadius: token.borderRadiusSM,
        border: `1px solid ${token.colorBorderSecondary}`,
        background: token.colorFillQuaternary,
        fontSize: 16,
        lineHeight: 1.6,
        color: token.colorText,
        whiteSpace: 'pre-wrap',
        wordBreak: 'break-word',
      }}
    >
      {segs.map((seg, idx) =>
        seg.type === 'same' ? (
          <span key={idx}>{seg.text}</span>
        ) : seg.type === 'del' ? (
          <span
            key={idx}
            data-diff="del"
            style={{
              background: token.colorErrorBg,
              color: token.colorError,
              textDecoration: 'line-through',
              padding: '1px 4px',
              borderRadius: 4,
              boxDecorationBreak: 'clone',
              WebkitBoxDecorationBreak: 'clone',
            }}
          >
            {seg.text}
          </span>
        ) : (
          <span
            key={idx}
            data-diff="ins"
            style={{
              background: token.colorSuccessBg,
              color: token.colorSuccess,
              padding: '1px 4px',
              borderRadius: 4,
              boxDecorationBreak: 'clone',
              WebkitBoxDecorationBreak: 'clone',
            }}
          >
            {seg.text}
          </span>
        ),
      )}
    </div>
  )
}

/** Prose sections (所见/意见) render as word diff; short measurement values render as list rows. */
function isProseChange(change: OperationFieldChange): boolean {
  const b = change.before ?? ''
  const a = change.after ?? ''
  return b.includes('\n') || a.includes('\n') || b.length > 28 || a.length > 28
}

function OperationChangesBlock({ changes }: { changes: OperationFieldChange[] }) {
  const { token } = theme.useToken()
  const [compareOpen, setCompareOpen] = useState(false)
  // report order: the measure table sits above the findings/impression text sections;
  // fields are "节 · 项目" — the 节 prefix is dropped, the table lists item names only
  const measureChanges = changes.filter((c) => !isProseChange(c))
  const proseChanges = changes.filter(isProseChange)

  return (
    <div style={{ marginTop: 8 }}>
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
          onClick={() => setCompareOpen(true)}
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
            fontSize: 16,
            fontWeight: 500,
            color: token.colorPrimary,
            textAlign: 'left',
          }}
        >
          <span>查看修改内容</span>
          <RightOutlined aria-hidden style={{ fontSize: 12 }} />
        </button>
      </div>
      <Modal
        open={compareOpen}
        title="修改前后对比"
        width={760}
        footer={null}
        onCancel={() => setCompareOpen(false)}
        styles={{ body: { maxHeight: '60vh', overflowY: 'auto' } }}
      >
        <div style={{ display: 'flex', flexDirection: 'column', gap: 16 }}>
          {measureChanges.length > 0 && (
            <div style={{ border: `1px solid ${token.colorBorderSecondary}`, borderRadius: token.borderRadiusSM, overflow: 'hidden', fontSize: 16 }}>
              {Array.from({ length: Math.ceil(measureChanges.length / 2) }, (_, row) => measureChanges.slice(row * 2, row * 2 + 2)).map((pair, ri) => (
                <div
                  key={`m-row-${ri}`}
                  style={{
                    display: 'grid',
                    gridTemplateColumns: '1fr 1fr',
                    borderTop: ri > 0 ? `1px solid ${token.colorBorderSecondary}` : undefined,
                  }}
                >
                  {pair.map((c, ci) => {
                    const sep = c.field.indexOf(' · ')
                    const item = sep > 0 ? c.field.slice(sep + 3) : c.field
                    return (
                      <div
                        key={`${c.field}-${ci}`}
                        style={{
                          display: 'flex',
                          alignItems: 'baseline',
                          flexWrap: 'wrap',
                          gap: 6,
                          padding: '6px 10px',
                          minWidth: 0,
                          borderLeft: ci > 0 ? `1px solid ${token.colorBorderSecondary}` : undefined,
                        }}
                      >
                        <span style={{ color: token.colorText }}>{item}</span>
                        <span style={{ color: token.colorTextTertiary, textDecoration: c.before ? 'line-through' : undefined }}>
                          {c.before || '（空）'}
                        </span>
                        <span style={{ color: token.colorTextTertiary }}>→</span>
                        <span style={{ color: token.colorPrimary, fontWeight: 500 }}>{c.after || '（空）'}</span>
                      </div>
                    )
                  })}
                </div>
              ))}
            </div>
          )}
          {proseChanges.map((c, idx) => (
            <div key={`${c.field}-p-${idx}`} style={{ display: 'flex', flexDirection: 'column', gap: 6 }}>
              <div style={{ fontSize: 16, fontWeight: 600, color: token.colorText }}>{c.field}</div>
              <LongDiffText before={c.before} after={c.after} />
            </div>
          ))}
        </div>
      </Modal>
    </div>
  )
}

export function HistorySideRail({
  patientUid,
  patientName,
  orderId,
  refreshTrigger,
  compareCurrent,
  editable,
  onWriteBack,
  className,
}: {
  patientUid?: number
  patientName?: string
  orderId?: number
  refreshTrigger?: string | number
  compareCurrent?: CompareCurrentColumn | null
  editable?: boolean
  onWriteBack?: (mode: 'replace' | 'insert', pair: CompareWritePair, source: CompareWriteSource) => void
  className?: string
}) {
  const reportApi = useReportWorkbench().api.report
  const statusResolver = useReportWorkbench().statusResolver
  const { token } = theme.useToken()
  const [activePanel, setActivePanel] = useState<RailPanel | null>(null)
  const [statusLabels, setStatusLabels] = useState<ReportStatusLabel[]>(() =>
    statusResolver.fallbackLabels())
  const chipIndex = useMemo(() => statusResolver.chipIndex(statusLabels), [statusLabels])
  const dicts = useDictItems([GENDER_DICT_ID])
  const genderItems = dicts[GENDER_DICT_ID]
  const statusHue = (status: ReportOrderStatus) => chipIndex.get(status)?.hue ?? null
  const reportStatusChip = (status: ReportOrderStatus) => {
    const pair = hueChipColors(statusHue(status), token)
    return (
      <span
        data-status-hue={statusHue(status)}
        style={{
          display: 'inline-flex', alignItems: 'center', padding: '6px 12px', lineHeight: 1,
          borderRadius: 999, whiteSpace: 'nowrap', fontWeight: 500, fontSize: 16,
          border: `1px solid ${pair.color}`, background: pair.background, color: token.colorText,
        }}
      >
        {chipIndex.get(status)?.label ?? status}
      </span>
    )
  }

  useEffect(() => {
    let alive = true
    statusResolver.labels()
      .then((labels) => { if (alive) setStatusLabels(labels) })
      .catch(() => { if (alive) setStatusLabels(statusResolver.fallbackLabels()) })
    return () => { alive = false }
  }, [])
  const [history, setHistory] = useState<ReportHistoryItem[]>([])
  const [sameName, setSameName] = useState<ReportHistoryItem[]>([])
  // per-tab selection sets (user ruling 2026-12-16): 历史 and 同名 keep INDEPENDENT
  // picks — the pure-name same-name list includes the patient's own reports, so the
  // same reportId can render in both popovers and must never carry its checked
  // state across tabs; the compare acts on the ACTIVE tab's selection
  const [historyChecked, setHistoryChecked] = useState<Set<number>>(new Set())
  const [sameNameChecked, setSameNameChecked] = useState<Set<number>>(new Set())
  const checked = activePanel === 'sameName' ? sameNameChecked : historyChecked
  const setChecked = activePanel === 'sameName' ? setSameNameChecked : setHistoryChecked
  // the manual same-name window query (user ruling 2026-12-16): the panel opens
  // on an empty unqueried state and only 查询 fires the name+window request —
  // no prefetch, no rail dot (same-name hits carry no signal)
  const [sameNameRange, setSameNameRange] = useState<[Dayjs | null, Dayjs | null] | null>(null)
  const [sameNameQueried, setSameNameQueried] = useState(false)
  const [sameNameLoading, setSameNameLoading] = useState(false)
  // bumps on patient switch to orphan a late query response from the old patient
  const sameNameQueryTokenRef = useRef(0)
  const [comparePicked, setComparePicked] = useState<ReportHistoryItem[]>([])
  const [compareOpen, setCompareOpen] = useState(false)
  const [compareSource, setCompareSource] = useState<'history' | 'multi'>('history')

  // multi compare state is ORDER-scoped and independent of history/same-name
  // picks; checked rows survive pagination via the selected row map
  const [multiKeyword, setMultiKeyword] = useState('')
  const [multiExamItem, setMultiExamItem] = useState('')
  const [multiRange, setMultiRange] = useState<[Dayjs | null, Dayjs | null] | null>(null)
  const [multiPage, setMultiPage] = useState(1)
  const [multiTotal, setMultiTotal] = useState(0)
  const [multiPages, setMultiPages] = useState(1)
  const [multiRows, setMultiRows] = useState<ReportCompareCandidate[]>([])
  const [multiQueried, setMultiQueried] = useState(false)
  const [multiLoading, setMultiLoading] = useState(false)
  const [multiSelected, setMultiSelected] = useState<Record<number, ReportCompareCandidate>>({})
  const multiQueryTokenRef = useRef(0)
  const [multiExpanded, setMultiExpanded] = useState<Record<number, boolean>>({})
  const [cardExpanded, setCardExpanded] = useState<Record<string, boolean>>({})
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

  // Prefetch the patient's history on page entry so the rail dot is live before
  // any drawer opens; the 同名 panel is a manual date-window query — it fetches
  // on 查询 only (no prefetch, no dot)
  useEffect(() => {
    let alive = true
    if (patientUid != null) {
      reportApi.listReportHistory({ patUid: patientUid })
        .then((rows) => { if (alive) setHistory(rows) })
        .catch(() => { if (alive) setHistory([]) })
    } else {
      setHistory([])
    }
    return () => {
      alive = false
    }
  }, [patientUid])

  // the current order's own signed report is the compare drawer's pinned 当前 panel,
  // never a list row; filtered at render so an order switch re-applies it without
  // refetching (the prefetch is per patient)
  const historyRows = useMemo(
    () => history.filter((row) => row.orderId !== orderId),
    [history, orderId],
  )
  const sameNameRows = useMemo(
    () => sameName.filter((row) => row.orderId !== orderId),
    [sameName, orderId],
  )

  const rows = activePanel === 'history' ? historyRows : sameNameRows

  // the compare button counts picks that actually exist in the DISPLAYED rows —
  // the checked set persists across patient/order switches, and a stale id (or the
  // current order's own report, filtered out above) must not light it up
  // (user bug report 2026-12-16)
  const pickableCount = useMemo(
    () => rows.filter((item) => checked.has(item.reportId)).length,
    [rows, checked],
  )

  // clear stale picks when the patient scope switches (the lists refetch per patient)
  useEffect(() => {
    setHistoryChecked(new Set())
    setSameNameChecked(new Set())
    // the manual query's scope ends with the patient: results, picked dates, and
    // row picks all return to the unqueried state; the token bump orphans an
    // in-flight 查询 response from the old patient
    sameNameQueryTokenRef.current += 1
    // the orphaned response's finally skips on the token mismatch - loading must
    // release here or the 查询 button spins forever (review finding 2026-12-17)
    setSameNameLoading(false)
    setSameName([])
    setSameNameQueried(false)
    setSameNameRange(null)
  }, [patientUid, patientName])

  // the multi picker follows the current report: a new order invalidates both the
  // checked candidate rows and the unresolved modal picks
  useEffect(() => {
    setMultiSelected({})
    setComparePicked([])
    setCompareOpen(false)
  }, [orderId])
  const toggleCheck = (id: number) => {
    setChecked((prev) => {
      const next = new Set(prev)
      if (next.has(id)) next.delete(id)
      else next.add(id)
      return next
    })
  }

  // a COMPLETED range fires the query immediately (user ruling 2026-12-17: no
  // separate 查询 click); clearing the picker returns the panel to unqueried
  const handleSameNameRange = (range: [Dayjs | null, Dayjs | null] | null) => {
    setSameNameRange(range)
    const [start, end] = range ?? []
    if (start && end) querySameName(start, end)
    else {
      sameNameQueryTokenRef.current += 1
      setSameNameLoading(false)
      setSameName([])
      setSameNameQueried(false)
    }
  }

  const querySameName = (start: Dayjs, end: Dayjs) => {
    if (!patientName) return
    const token = ++sameNameQueryTokenRef.current
    setSameNameLoading(true)
    reportApi.listReportHistory({
      name: patientName,
      bookingStart: start.format('YYYY-MM-DD'),
      bookingEnd: end.format('YYYY-MM-DD'),
    })
      .then((rows) => {
        if (sameNameQueryTokenRef.current !== token) return
        setSameName(rows)
        setSameNameQueried(true)
      })
      .catch(() => {
        if (sameNameQueryTokenRef.current !== token) return
        setSameName([])
        setSameNameQueried(true)
      })
      .finally(() => {
        if (sameNameQueryTokenRef.current === token) setSameNameLoading(false)
      })
  }

  // the picked rows ride to the compare modal unresolved — it fetches details
  // fresh per open (design decision 7). Same-name is a pure name query (user ruling
  // 2026-12-16), so the two lists can overlap — the id dedupe absorbs it. The
  // selection panel STAYS open behind the modal (user ruling 2026-12-16) — re-picking
  // rows and re-comparing happens in place, no reopen.
  const openCompare = () => {
    setCompareSource('history')
    const seen = new Set<number>()
    setComparePicked(rows.filter((item) => {
      if (!checked.has(item.reportId) || seen.has(item.reportId)) return false
      seen.add(item.reportId)
      return true
    }))
    setCompareOpen(true)
  }

  const queryMulti = (page = 1) => {
    const token = ++multiQueryTokenRef.current
    setMultiLoading(true)
    const [start, end] = multiRange ?? [null, null]
    reportApi.listCompareCandidates({
      keyword: multiKeyword || undefined,
      examItemName: multiExamItem || undefined,
      bookingStart: start && end ? start.format('YYYY-MM-DD') : undefined,
      bookingEnd: start && end ? end.format('YYYY-MM-DD') : undefined,
      pageNum: page,
      pageSize: 10,
    })
      .then((result) => {
        if (multiQueryTokenRef.current !== token) return
        setMultiRows(result.records ?? [])
        setMultiTotal(result.total ?? 0)
        setMultiPages(result.pages ?? Math.max(1, Math.ceil((result.total ?? 0) / 10)))
        setMultiPage(result.current ?? page)
        setMultiQueried(true)
      })
      .catch(() => {
        if (multiQueryTokenRef.current !== token) return
        setMultiRows([])
        setMultiTotal(0)
        setMultiQueried(true)
      })
      .finally(() => {
        if (multiQueryTokenRef.current === token) setMultiLoading(false)
      })
  }

  const toggleMulti = (row: ReportCompareCandidate) => {
    setMultiSelected((prev) => {
      const next = { ...prev }
      if (next[row.reportId]) delete next[row.reportId]
      else next[row.reportId] = row
      return next
    })
  }

  const openMultiCompare = () => {
    const rows = Object.values(multiSelected).filter((row) => row.orderId !== orderId)
    setComparePicked(rows)
    setCompareSource('multi')
    setCompareOpen(true)
  }

  const multiRowsShown = multiRows.filter((row) => row.orderId !== orderId)
  const multiPickableCount = Object.values(multiSelected)
    .filter((row) => row.orderId !== orderId).length
  const rowToQueueOrder = (row: ReportHistoryItem, status: ReportOrderStatus = 'COMPLETED'): ReportOrderView => ({
    orderId: row.orderId,
    accessionNo: row.accessionNo ?? '',
    status,
    patientUid: row.patUid,
    patientSnapshot: { name: row.patientName, gender: row.gender, patId: row.patId ?? null, cardNo: null },
    examItems: (row.examItemName ?? '').split('、').filter(Boolean).map((itemName, index) => ({
      itemId: index + 1,
      itemName,
    })),
    emgFlag: 0,
    cancelReason: null,
    createTime: row.signedAt ?? '',
    createBy: null,
    registrarName: null,
    registrationType: null,
    bookingTime: null,
    roomId: null,
    roomName: null,
    deviceId: null,
    deviceName: null,
    note: null,
    applyDept: null,
    applyDoctor: null,
    applyTime: null,
    applyDeptId: null,
    applyDoctorId: null,
    examType: null,
    examBody: null,
  })

  const renderMultiRow = (row: ReportCompareCandidate) => {
    const selected = Boolean(multiSelected[row.reportId])
    return (
      <div
        key={row.reportId}
        data-multi-id={row.reportId}
        onClick={(event) => {
          if ((event.target as HTMLElement).closest('button')) return
          toggleMulti(row)
        }}
        style={{
          cursor: 'pointer', borderRadius: 8, transition: 'background 0.2s',
          background: selected ? token.colorPrimaryBg : 'transparent',
        }}
      >
        <QueueOrderCard
          row={rowToQueueOrder(row, row.status) as unknown as Parameters<typeof QueueOrderCard>[0]['row']}
          genderItems={genderItems}
          statusHue={statusHue}
          actions={<></>}
          leadingChip={(
            <Checkbox
              aria-label={`选择报告 ${row.accessionNo ?? row.reportId}`}
              checked={selected}
              onClick={(event) => event.stopPropagation()}
              onChange={() => toggleMulti(row)}
            />
          )}
          statusChip={() => reportStatusChip(row.status)}
          expanded={Boolean(multiExpanded[row.reportId])}
          showIdentity={false}
          timeLabel="诊断时间"
          timeFormat="YYYY-MM-DD HH:mm:ss"
          secondaryTimeLabel="检查时间"
          secondaryTime={row.bookingTime}
          onToggleItems={() => setMultiExpanded((prev) => ({ ...prev, [row.reportId]: !prev[row.reportId] }))}
        />
      </div>
    )
  }

  const multiBody = (
    <div style={{ display: 'flex', flexDirection: 'column', gap: 8 }}>
      <Input aria-label="关键字" placeholder="姓名 / 检查号 / 影像号" value={multiKeyword}
        onChange={(event) => setMultiKeyword(event.target.value)} />
      <Input aria-label="检查项目" placeholder="检查项目" value={multiExamItem}
        onChange={(event) => setMultiExamItem(event.target.value)} />
      <RangePicker value={multiRange} onChange={setMultiRange} format="YYYY-MM-DD" presets={rangePresets()} style={{ width: '100%' }} />
      <Button type="primary" loading={multiLoading} onClick={() => queryMulti(1)}>查询</Button>
      {!multiQueried ? (
        <div style={{ padding: '12px 0', fontSize: 16, color: token.colorTextTertiary }}>
          输入条件查询已签发报告
        </div>
      ) : multiRowsShown.length === 0 ? (
        <div style={{ padding: '12px 0', fontSize: 16, color: token.colorTextTertiary }}>
          无符合条件的已签发报告
        </div>
      ) : (
        <div style={{ display: 'flex', flexDirection: 'column', gap: 6 }}>
          <style>{`.us-ocard:hover { background: ${token.colorPrimaryBg} !important; }`}</style>
          {multiRowsShown.map(renderMultiRow)}
          <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between' }}>
            <span style={{ fontSize: 13, color: token.colorTextTertiary }}>共 {multiTotal} 条</span>
            <span style={{ display: 'inline-flex', gap: 6 }}>
              <Button size="small" disabled={multiPage <= 1} onClick={() => queryMulti(multiPage - 1)}>上一页</Button>
              <span style={{ fontSize: 13, lineHeight: '24px' }}>{multiPage} / {multiPages}</span>
              <Button size="small" disabled={multiPage >= multiPages}
                onClick={() => queryMulti(multiPage + 1)}>下一页</Button>
            </span>
          </div>
          {multiPickableCount > 0 && (
            <Button type="primary" onClick={openMultiCompare}>对比（{multiPickableCount}）</Button>
          )}
        </div>
      )}
    </div>
  )

  // The compare cards show both report moments (诊断时间 + 检查时间), unlike the
  // queue cards; a null booking time renders no secondary band (no-data-no-display).
  const sameNamePanel = activePanel === 'sameName'

  const renderRow = (row: ReportHistoryItem) => {
    const mode = sameNamePanel ? 'sameName' : 'history'
    const selected = checked.has(row.reportId)
    const expandedKey = `${mode}:${row.reportId}`
    return (
      <div
        key={row.reportId}
        data-history-id={row.reportId}
        onClick={(event) => {
          if ((event.target as HTMLElement).closest('button')) return
          toggleCheck(row.reportId)
        }}
        style={{
          cursor: 'pointer', borderRadius: 8, transition: 'background 0.2s',
          background: selected ? token.colorPrimaryBg : 'transparent',
        }}
      >
        <QueueOrderCard
          row={rowToQueueOrder(row, 'COMPLETED') as unknown as Parameters<typeof QueueOrderCard>[0]['row']}
          genderItems={genderItems}
          statusHue={statusHue}
          actions={<></>}
          leadingChip={(
            <Checkbox
              aria-label={`选择报告 ${row.accessionNo ?? row.reportId}`}
              checked={selected}
              onClick={(event) => event.stopPropagation()}
              onChange={() => toggleCheck(row.reportId)}
            />
          )}
          statusChip={() => reportStatusChip('COMPLETED')}
          expanded={Boolean(cardExpanded[expandedKey])}
          showIdentity={false}
          timeLabel="诊断时间"
          timeFormat="YYYY-MM-DD HH:mm:ss"
          secondaryTimeLabel="检查时间"
          secondaryTime={row.bookingTime}
          onToggleItems={() => setCardExpanded((prev) => ({ ...prev, [expandedKey]: !prev[expandedKey] }))}
        />
      </div>
    )
  }

  const rowsBlock = (
    <div style={{ display: 'flex', flexDirection: 'column', gap: 6 }}>
      <style>{`.us-ocard:hover { background: ${token.colorPrimaryBg} !important; }`}</style>
      {rows.map(renderRow)}
    </div>
  )
  const compareButton = (
    <Button type="primary" disabled={pickableCount === 0} onClick={() => openCompare()}>
      对比（{pickableCount}）
    </Button>
  )

  const listBody = (
    <div style={{ display: 'flex', flexDirection: 'column', gap: 8 }}>
      {historyRows.length === 0 ? (
        <Empty image={Empty.PRESENTED_IMAGE_SIMPLE} description="暂无报告" style={{ margin: '12px 0' }} />
      ) : (
        rowsBlock
      )}
      {compareButton}
    </div>
  )

  const sameNameBody = (
    <div style={{ display: 'flex', flexDirection: 'column', gap: 8 }}>
      <div style={{
        display: 'flex', gap: 8, padding: 8, borderRadius: token.borderRadiusLG,
        background: token.colorFillQuaternary, alignItems: 'center',
      }}>
        <RangePicker
          value={sameNameRange}
          onChange={handleSameNameRange}
          format="YYYY-MM-DD"
          presets={rangePresets()}
          style={{ flex: 1 }}
        />
        {sameNameLoading && <Spin size="small" spinning={sameNameLoading} />}
      </div>
      {!sameNameQueried ? (
        <div style={{ padding: '12px 0', fontSize: 16, color: token.colorTextTertiary }}>
          选择检查时间范围后查询同名检查
        </div>
      ) : rows.length === 0 ? (
        <div style={{ padding: '12px 0', fontSize: 16, color: token.colorTextTertiary }}>
          该时间段内无同名检查
        </div>
      ) : (
        <>
          {rowsBlock}
          {compareButton}
        </>
      )}
    </div>
  )

  // Collapse display noise: runs of same-operator ENTER rows with nothing between
  // (re-opening without acting is browsing noise, ×N + the most recent time), and a
  // same-operator SAVE_DRAFT directly under a SUBMIT (newest-first list) — the 完成
  // flush autosave PUT that signed the just-saved draft. The backend diffs both rows
  // against the same base, so the 签发 row usually already carries the session delta;
  // adopt the flush row's changes only when the SUBMIT row has none of its own.
  const displayOps = useMemo(() => {
    const folded: { op: OrderOperationItem; count: number }[] = []
    if (!operations) return folded
    for (const op of operations) {
      const prev = folded[folded.length - 1]
      if (op.action === 'ENTER' && prev?.op.action === 'ENTER' && prev.op.operatorName === op.operatorName) {
        prev.count += 1
      } else if (op.action === 'SAVE_DRAFT' && prev?.op.action === 'SUBMIT' && prev.op.operatorName === op.operatorName) {
        const own = prev.op.changes ?? []
        folded[folded.length - 1] = {
          op: { ...prev.op, changes: own.length > 0 ? own : (op.changes ?? []) },
          count: prev.count,
        }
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
      <span style={{ fontSize: 13, color: token.colorTextTertiary }}>加载操作记录…</span>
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
          title={foldedCount > 0 ? `原始 ${operations.length} 条记录，已合并 ${foldedCount} 条` : undefined}
        >
          <span style={{ fontSize: 13, color: token.colorTextTertiary, whiteSpace: 'nowrap' }}>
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
            .us-oplog-timeline .ant-timeline-item-content { inset-block-start: 0; min-height: 0; margin-inline-start: 40px; }
            .us-oplog-timeline .ant-timeline-item-head-custom { background: transparent; padding-block: 0; inset-block-start: 50%; inset-inline-start: 14px; transform: translate(-50%, -50%); }
            .us-oplog-timeline .ant-timeline-item-tail { inset-inline-start: 13px; }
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
                        ? <DownOutlined style={{ fontSize: 12, color: token.colorTextTertiary }} />
                        : <RightOutlined style={{ fontSize: 12, color: token.colorTextTertiary }} />}
                      <span style={{ fontSize: 16, fontWeight: 600, fontFamily: 'monospace', color: token.colorText }}>
                        {dateKey}
                      </span>
                      {relBadge && (
                        <Tag color="blue" style={{ margin: 0, fontSize: 12, lineHeight: '20px' }}>
                          {relBadge}
                        </Tag>
                      )}
                    </span>
                    <span style={{ fontSize: 12.5, color: token.colorTextTertiary }}>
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
                        // enumeration-style details ("修改内容：…", "重开后修改：…") repeat what the
                        // diff button already offers — the card keeps only state lines (重开前状态：…)
                        const showPlainDetail = Boolean(
                          op.detail
                          && (!structuredChanges
                            || (op.action !== 'AMEND' && !/^(修改内容|重开后修改)：/.test(op.detail))),
                        )
                        const detailText =
                          op.action === 'REOPEN' && (op.detail === '已诊断' || op.detail === '已打印')
                            ? `重开前状态：${op.detail}`
                            : op.detail

                        return {
                          dot: (
                            <span
                              style={{
                                width: 28,
                                height: 28,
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
                                  fontSize: 18,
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
                                    style={{ margin: 0, fontWeight: 600, fontSize: 16, lineHeight: '24px' }}
                                  >
                                    {OPERATION_ACTION_LABELS[op.action] ?? op.action}
                                  </Tag>
                                  {count > 1 && (
                                    <Tag style={{ margin: 0, fontSize: 16 }}>×{count}</Tag>
                                  )}
                                </div>
                                <div style={{ fontSize: 16, color: token.colorTextTertiary }}>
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
                                    fontSize: 16,
                                    lineHeight: 1.55,
                                    color: token.colorTextSecondary,
                                  }}
                                >
                                  {detailText}
                                </div>
                              )}

                              {structuredChanges && structuredChanges.length > 0 && (
                                <OperationChangesBlock changes={structuredChanges} />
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
          <Badge dot={historyRows.length > 0} offset={[2, -2]}>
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
          <RailSameNameIcon />
        </span>
        <span
          role="button"
          aria-label="多人对比"
          title="多人对比"
          className={activePanel === 'multi' ? 'side-item on' : 'side-item'}
          onClick={() => togglePanel('multi')}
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

      <ReportCompareDrawer
        open={compareOpen}
        onClose={() => setCompareOpen(false)}
        picked={comparePicked}
        current={compareCurrent ?? null}
        editable={!!editable}
        detailReader={compareSource === 'multi' ? reportApi.readReportCompareDetail : undefined}
        onWriteBack={onWriteBack ?? (() => undefined)}
      />

      <Drawer
        open={activePanel === 'history'}
        title="历史检查"
        placement="right"
        width={540}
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
        width={540}
        mask={false}
        onClose={() => setActivePanel(null)}
        closable={{ placement: 'end' }}
        styles={{ body: { padding: 6 } }}
      >
        {sameNameBody}
      </Drawer>

      <Drawer
        open={activePanel === 'multi'}
        title="多人对比"
        placement="right"
        width={540}
        mask={false}
        onClose={() => setActivePanel(null)}
        closable={{ placement: 'end' }}
        styles={{ body: { padding: 6 } }}
      >
        {multiBody}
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

export default HistorySideRail
