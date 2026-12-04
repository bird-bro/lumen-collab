import { AlertOutlined, CameraOutlined, CheckOutlined, CloseOutlined, FileTextOutlined, LeftOutlined, PrinterOutlined, SaveOutlined, StarOutlined } from '@ant-design/icons'
import { Button, InputNumber, Select, Switch, theme } from 'antd'
import { useEffect, useRef, useState } from 'react'
import { useNavigate, useParams } from 'react-router-dom'
import * as usOrdersApi from '@/api/us-orders'
import type { UsOrderStatus, UsOrderView } from '@/api/us-orders'
import * as usReportApi from '@/api/us-report'
import { ApiError } from '@/api/client'
import type { ReportInstanceView, ReportOverRangeFlag } from '@/api/us-report'
import { QueueOrderCard } from '../shared/QueueOrderCard'
import { QuickSearchInput } from '../shared/QueueRail'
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
 * The US report workbench (us-report-workflow-web; the EIS three-column
 * skeleton with the far-right icon rail — the prototype
 * `docs/prototypes/us-diagnosis-workbench.html` verbatim, token-mapped).
 * The page locks viewport (2026-11-25 ruling): height fills the shell,
 * scroll absorbs into the columns. Logic (state/effects/api/autosave) is
 * unchanged from the verified implementation — this file's JSX/styles ride
 * the prototype's class anatomy via the page-level stylesheet.
 */

/** The prototype's CSS custom properties, token-mapped at runtime. */
function pageCss(token: ReturnType<typeof theme.useToken>['token']): string {
  const WHITE = token.colorTextLightSolid       // the on-dark ink
  const PAPER = token.colorBgContainer          // the op-box/mini-sel fill
  const WHITE_BG = token.colorBgContainer       // the mini-sel/room-sel fill
  const v = {
    card: token.colorBgContainer,
    pageBg: token.colorFillQuaternary,
    line: token.colorBorderSecondary,
    lineStrong: token.colorBorder,
    ink: token.colorText,
    ink2: token.colorTextSecondary,
    ink3: token.colorTextTertiary,
    ink4: token.colorTextQuaternary,
    primary: token.colorPrimary,
    primaryWeak: token.colorPrimaryBg,
    primaryLine: token.colorPrimaryBorder,
    primaryDeep: token.colorPrimaryBgHover,
    green: token.colorSuccess,
    greenWeak: token.colorSuccessBg,
    cyan: token.colorInfo,
    cyanWeak: token.colorInfoBg,
    orange: token.colorWarning,
    orangeWeak: token.colorWarningBg,
    grayWeak: token.colorFillQuaternary,
    danger: token.colorError,
    dangerWeak: token.colorErrorBg,
    paperEcho: token.colorFillQuaternary,
    radius: '8px',
    shadow: token.boxShadowTertiary,
    mono: `'SF Mono', Menlo, Consolas, monospace`,
    fontSize: `${token.fontSize}px`,
  }
  return `
  .usrp { padding: 12px; height: 100%; min-height: 0;
    background: ${v.pageBg}; }
  .usrp * { box-sizing: border-box; }
  .usrp .workbench { display: flex; gap: 4px; align-items: stretch; height: 100%; min-height: 0; }
  .usrp .wb-card { background: ${v.card}; border: 1px solid ${v.line}; border-radius: ${v.radius};
    box-shadow: ${v.shadow}; overflow: hidden; display: flex; flex-direction: column; }

  /* ── left rail ── */
  .usrp .rail { flex: 0 0 400px; width: 400px; }
  .usrp .rail-head { display: flex; align-items: center; gap: 6px; flex-wrap: wrap;
    padding: 8px 10px; border-bottom: 1px solid ${v.line}; background: ${v.grayWeak}; flex-wrap: nowrap; }
  .usrp .datenav { display: inline-flex; align-items: center; gap: 5px; font-size: ${v.fontSize}; color: ${v.ink};
    min-width: 0; }
  .usrp .datenav-title { font-size: 20px; font-weight: 500; color: ${v.ink}; white-space: nowrap; }
  .usrp .datenav .spacer { flex: 1; }
  .usrp .rail-chips { display: flex; align-items: center; gap: 6px; flex-wrap: wrap;
    padding: 7px 10px; border-bottom: 1px solid ${v.line}; background: ${v.card}; }
  .usrp .schip { display: inline-flex; align-items: center; gap: 5px; height: 28px; padding: 0 10px;
    border-radius: 999px; font-size: ${v.fontSize}; border: 1px solid ${v.lineStrong};
    background: ${v.card}; color: ${v.ink2}; cursor: pointer; user-select: none;
    line-height: 1.2; white-space: nowrap; }
  .usrp .schip.active { border-color: ${v.primaryLine}; color: ${v.ink}; font-weight: 500; }
  .usrp .schip .n { font-family: ${v.mono}; font-size: 11px; color: ${v.ink3}; }
  .usrp .schip.active .n { color: ${v.ink2}; }
  .usrp .rail-search { flex-basis: 100%; display: flex; align-items: center; gap: 6px; }
  .usrp .room-sel { flex: none; min-width: 128px; }
  .usrp .rail-cards { flex: 1; overflow-y: auto; min-height: 0;
    display: flex; flex-direction: column; gap: 8px; padding: 9px 10px; }
  .usrp .ocard.cur { border-color: ${v.primary}; background: ${v.primaryWeak}; }
  .usrp .band-chip { font-size: 12px; color: ${v.primary}; white-space: nowrap; }

  /* ── center bench ── */
  .usrp .bench { flex: 1; min-width: 0; }
  .usrp .bench-top { display: flex; align-items: center; gap: 10px;
    padding: 4px; border-bottom: 1px solid ${v.line}; background: ${v.grayWeak}; }
  .usrp .tilegrp { display: flex; gap: 3px; padding: 3px; background: ${v.card};
    border: 1px solid ${v.line}; border-radius: 8px; }
  .usrp .tilegrp .tilegrp-inner { display: flex; gap: 3px; }
  .usrp .tile { width: 66px; height: 52px; border: none; background: transparent; border-radius: 6px;
    display: flex; flex-direction: column; align-items: center; justify-content: center; gap: 4px;
    font-size: 11.5px; color: ${v.primary}; cursor: pointer; user-select: none; }
  .usrp .tile:hover { background: ${v.primaryWeak}; }
  .usrp .tile svg { width: 17px; height: 17px; }
  .usrp .tile.warn { color: ${v.orange}; }
  .usrp .tile.warn:hover { background: ${v.orangeWeak}; }
  .usrp .tile.danger { color: ${v.danger}; }
  .usrp .tile.danger:hover { background: ${v.dangerWeak}; }
  .usrp .tile.off { color: ${v.ink3}; opacity: .55; cursor: default; }
  .usrp .tile.off:hover { background: transparent; }
  .usrp .tile.on-primary { color: ${WHITE}; background: ${v.primary}; }
  .usrp .tile.on-primary:hover { background: ${v.primaryDeep}; }
  .usrp .tile.crit { color: ${v.ink2}; }
  .usrp .tile.crit:hover { background: ${v.dangerWeak}; color: ${v.danger}; }
  .usrp .tile.crit.on, .usrp .tile.crit.on:hover { color: ${WHITE}; background: ${v.danger}; }
  .usrp .autosave { margin-left: auto; display: inline-flex; align-items: center; gap: 6px;
    font-size: 11.5px; color: ${v.green}; background: ${v.greenWeak};
    border: 1px solid ${v.greenWeak}; border-radius: 999px; padding: 3px 10px; }
  .usrp .autosave .dot { width: 6px; height: 6px; border-radius: 50%; background: ${v.green};
    animation: usrp-apulse 2.4s ease-in-out infinite; }
  @keyframes usrp-apulse { 0%,100% { opacity: .35 } 50% { opacity: 1 } }
  .usrp .autosave .t { font-family: ${v.mono}; font-size: 10.5px; color: ${v.ink2}; }
  .usrp .bench-body { flex: 1; min-height: 0; overflow-y: auto; background: ${v.pageBg}; padding: 4px; }

  /* ── paper ── */
  .usrp .paper { max-width: none; margin: 0; background: ${v.card};
    border: 1px solid ${v.line}; border-radius: ${v.radius}; box-shadow: ${v.shadow};
    padding: 4px; position: relative; }
  .usrp .paper-actions { display: flex; align-items: center; gap: 6px; padding: 8px 10px;
    border-bottom: 1px solid ${v.line}; background: ${v.grayWeak}; }
  .usrp .paper-actions .ant-btn + .ant-btn { margin-left: 6px; }
  .usrp .paper-scroll { padding: 12px; display: flex; flex-direction: column; gap: 8px;
    overflow-y: auto; min-height: 0; }
  .usrp .pstrip { background: ${v.paperEcho}; border-radius: ${v.radius}; padding: 10px 14px;
    display: flex; flex-direction: column; gap: 7px; position: relative; }
  .usrp .pstrip-row { position: relative; display: flex; align-items: center; gap: 18px;
    flex-wrap: wrap; font-size: 13px; }
  .usrp .pstrip-row .pf { display: inline-flex; align-items: baseline; gap: 6px; min-width: 0; }
  .usrp .pstrip-row .pf .k { color: ${v.ink3}; font-size: 12px; flex: none; }
  .usrp .pstrip-row .pf .v { color: ${v.ink}; font-weight: 500; }
  .usrp .pstrip-row .pf .v.strong { font-size: 15px; font-weight: 700; }
  .usrp .paper-watermark { position: absolute; right: 10px; bottom: 4px; font-size: 26px;
    font-weight: 800; letter-spacing: 1px; color: rgba(43, 95, 217, .10); user-select: none; line-height: 1; }
  .usrp .sec-cap { display: flex; align-items: center; gap: 8px; margin: 16px 0 8px;
    font-size: 13px; font-weight: 600; color: ${v.ink}; }
  .usrp .sec-cap::before { content: "▎"; color: ${v.primary}; font-size: 12px; }
  .usrp .sec-cap .cap-hint { font-weight: 400; font-size: 11.5px; color: ${v.ink3}; margin-left: auto; }
  .usrp .pimgs { display: flex; flex-wrap: wrap; gap: 10px; }
  .usrp .pimg { position: relative; width: 118px; height: 88px; border-radius: 6px; overflow: hidden;
    border: 2px solid ${v.primary}; box-shadow: 0 2px 8px rgba(43, 95, 217, .18); cursor: grab; }
  .usrp .pimg img { width: 100%; height: 100%; object-fit: cover; display: block; }
  .usrp .pimg .no { position: absolute; right: 4px; bottom: 4px; min-width: 16px; height: 16px;
    padding: 0 4px; background: ${v.primary}; color: ${WHITE}; border-radius: 4px; font-size: 10px;
    font-weight: 700; display: inline-flex; align-items: center; justify-content: center; font-family: ${v.mono}; }
  .usrp .pimg .unpin { position: absolute; left: 4px; top: 4px; width: 20px; height: 20px;
    border-radius: 50%; background: ${v.danger}; color: ${WHITE}; font-size: 11px;
    border: none; cursor: pointer; display: none; align-items: center; justify-content: center; }
  .usrp .pimg:hover .unpin { display: inline-flex; }
  .usrp .pimgs-empty { border: 1px dashed ${v.lineStrong}; border-radius: 6px; padding: 12px;
    font-size: 12px; color: ${v.ink3}; text-align: center; flex: 1; }
  .usrp .m-para { display: grid; grid-template-columns: repeat(auto-fill, minmax(300px, 1fr));
    gap: 8px 12px; margin: 14px 0 12px; border: 1px solid ${v.line}; border-radius: 8px;
    background: ${v.grayWeak}; padding: 10px 12px; }
  .usrp .m-para-name { grid-column: 1 / -1; font-size: 13px; font-weight: 600; color: ${v.ink}; }
  .usrp .m-para-name::before { content: "▎"; color: ${v.primary}; font-size: 12px; margin-right: 6px; }
  .usrp .m-row { display: flex; align-items: center; gap: 6px; font-size: 12.5px; min-width: 0; }
  .usrp .m-cell { flex: 1; min-width: 96px; overflow: hidden; text-overflow: ellipsis;
    white-space: nowrap; color: ${v.ink2}; }
  .usrp .m-num-wrap { display: inline-flex; }
  .usrp .m-num-wrap.over .ant-input-number { border-color: ${v.danger} !important; }
  .usrp .m-num-wrap.over .ant-input-number input { color: ${v.danger} !important; }
  .usrp .op-box { border: 1px solid ${v.lineStrong}; border-radius: 8px; padding: 10px 12px;
    min-height: 160px; font-size: 13px; line-height: 1.9; background: ${PAPER}; }
  .usrp .op-box.big { min-height: 260px; }
  .usrp .op-box textarea { width: 100%; height: 100%; min-height: inherit; border: none;
    background: transparent; font-size: inherit; line-height: inherit; outline: none;
    resize: vertical; color: ${v.ink}; font-family: inherit; padding: 0; }
  .usrp .sign-strip { display: flex; justify-content: space-between; align-items: center;
    gap: 14px; flex-wrap: wrap; margin-top: 16px; padding-top: 12px;
    border-top: 1px solid ${v.lineStrong}; font-size: 12.5px; color: ${v.ink2}; }
  .usrp .sign-strip .sig-slot { display: inline-flex; align-items: center; gap: 8px; }
  .usrp .sign-strip .sig-slot .k { color: ${v.ink3}; margin-right: 2px; }
  .usrp .echo-txt { color: ${v.ink3}; font-size: 12.5px; }
  .usrp .mini-sel { height: 28px; padding: 0 10px; display: inline-flex; align-items: center;
    justify-content: space-between; gap: 6px; min-width: 128px; font-size: 12.5px; color: ${v.ink};
    background: ${WHITE_BG}; border: 1px solid ${v.lineStrong}; border-radius: 6px; cursor: pointer; }
  .usrp .mini-sel .caret { color: ${v.ink3}; font-size: 10px; }

  /* ── right side ── */
  .usrp .side { flex: 0 0 316px; width: 316px; }
  .usrp .side-block { display: flex; flex-direction: column; min-height: 0; padding: 10px; }
  .usrp .side-block.tpl { flex: 3; border-bottom: 1px solid ${v.line}; }
  .usrp .side-block.img { flex: 2; }
  .usrp .side-head { display: flex; align-items: center; gap: 8px; padding: 0 0 8px; }
  .usrp .side-head .st { font-size: 12.5px; font-weight: 600; }
  .usrp .side-head .hs-btn { margin-left: auto; }
  .usrp .igrid-wrap { flex: 1; overflow-y: auto; min-height: 0; }
  .usrp .igsub { display: flex; align-items: baseline; gap: 7px; margin: 3px 0 7px;
    font-size: 11.5px; font-weight: 700; color: ${v.ink2}; }
  .usrp .igsub .n { font-family: ${v.mono}; color: ${v.primary}; font-size: 11px; }
  .usrp .igsub i { font-style: normal; font-weight: 400; color: ${v.ink3}; font-size: 10.5px;
    margin-left: auto; }
  .usrp .igrid { display: grid; grid-template-columns: repeat(2, 1fr); gap: 8px; }
  .usrp .ithumb { position: relative; border-radius: 6px; overflow: hidden;
    border: 2px solid transparent; cursor: pointer; aspect-ratio: 4 / 3; background: ${v.ink}; }
  .usrp .ithumb img { width: 100%; height: 100%; object-fit: cover; display: block; }
  .usrp .ithumb.pinned { border-color: ${v.primary}; box-shadow: 0 1px 6px rgba(43, 95, 217, .25); }
  .usrp .ithumb .ino { position: absolute; right: 3px; bottom: 3px; min-width: 15px; height: 15px;
    padding: 0 3px; background: ${v.primary}; color: ${WHITE}; border-radius: 4px; font-size: 9.5px;
    font-weight: 700; display: inline-flex; align-items: center; justify-content: center;
    font-family: ${v.mono}; }
  .usrp .ithumb .iun { position: absolute; left: 3px; top: 3px; width: 18px; height: 18px;
    border-radius: 50%; background: ${v.danger}; color: ${WHITE}; font-size: 10px;
    border: none; cursor: pointer; display: none; align-items: center; justify-content: center; }
  .usrp .ithumb:hover .iun { display: inline-flex; }
  .usrp .ithumb .iun2 { position: absolute; right: 3px; top: 3px; width: 18px; height: 18px;
    border-radius: 5px; background: ${v.ink3}; color: ${WHITE}; font-size: 10px;
    border: none; cursor: pointer; display: none; align-items: center; justify-content: center; }
  .usrp .ithumb:hover .iun2 { display: inline-flex; }
  .usrp .img-foot { padding: 6px 0 0; font-size: 10.5px; color: ${v.ink3}; line-height: 1.6; }
  .usrp .paper-strip-flag { display: none; }

  /* ── far-right icon rail ── */
  .usrp .side-list { flex: 0 0 44px; width: 44px; padding: 10px 0; gap: 8px;
    align-items: center; overflow: visible; }
  .usrp .side-item { position: relative; width: 32px; height: 32px; border-radius: 8px; flex: none;
    display: inline-flex; align-items: center; justify-content: center;
    color: ${v.ink3}; cursor: pointer; user-select: none; font-size: 16px; }
  .usrp .side-item:hover { background: ${v.grayWeak}; color: ${v.primary}; }
  .usrp .side-item svg { width: 17px; height: 17px; }
  .usrp .side-item .dot { position: absolute; right: 4px; top: 4px; width: 7px; height: 7px;
    border-radius: 50%; background: ${v.danger}; }
  .usrp .spop { width: 298px; display: flex; flex-direction: column; text-align: left; }
  .usrp .spop-head { display: flex; align-items: center; gap: 8px; padding: 0 0 8px;
    font-size: 12.5px; font-weight: 600; border-bottom: 1px solid ${v.line}; }
  .usrp .spop-head .who { font-weight: 400; font-size: 11px; color: ${v.ink3};
    margin-left: auto; font-family: ${v.mono}; }
  .usrp .spop-body { padding: 8px 0; overflow-y: auto; display: flex; flex-direction: column;
    gap: 6px; max-height: 320px; }
  .usrp .spop-foot { padding: 8px 0 0; border-top: 1px solid ${v.line}; }
  .usrp .hitem { display: flex; align-items: center; gap: 8px; background: ${v.card};
    border: 1px solid ${v.line}; border-radius: 7px; padding: 8px 10px; cursor: pointer; }
  .usrp .hitem:hover { border-color: ${v.primaryLine}; }
  .usrp .hck { width: 14px; height: 14px; border: 1.5px solid ${v.lineStrong}; border-radius: 3.5px;
    flex: none; display: inline-flex; align-items: center; justify-content: center;
    color: ${WHITE}; font-size: 10px; background: ${WHITE_BG}; }
  .usrp .hck.on { background: ${v.primary}; border-color: ${v.primary}; }
  .usrp .hck.on::after { content: "✓"; }
  .usrp .hmain { flex: 1; min-width: 0; display: flex; flex-direction: column; line-height: 1.5; }
  .usrp .hmain b { font-size: 11.5px; color: ${v.ink}; font-weight: 600; white-space: nowrap;
    overflow: hidden; text-overflow: ellipsis; }
  .usrp .hmain span { font-size: 10.5px; color: ${v.ink3}; }
  .usrp .hno { font-family: ${v.mono}; font-size: 10px; color: ${v.ink3}; flex: none; }
  .usrp .hist-cmp { width: 100%; height: 28px; border: 1px dashed ${v.primaryLine};
    border-radius: 7px; background: ${WHITE_BG}; color: ${v.primary}; font-size: 12px; cursor: pointer; }
  .usrp .hist-cmp:hover { background: ${v.primaryWeak}; }
  .usrp .shint { font-size: 11.5px; color: ${v.ink3}; line-height: 1.8; padding: 2px 0 4px; }
  .usrp .slog { display: flex; gap: 8px; font-size: 11.5px; color: ${v.ink2}; line-height: 1.7; }
  .usrp .slog .lt { font-family: ${v.mono}; color: ${v.ink3}; flex: none; }

  /* ── the measure InputNumber over-range wrapper ── */
  .usrp .m-num-wrap.over .ant-input-number { border-color: ${v.danger} !important; }
  .usrp .m-num-wrap.over .ant-input-number input { color: ${v.danger} !important; }
`
}

const captureTestStream: (() => Promise<MediaStream>) | undefined =
  typeof window !== 'undefined' && '__usCaptureStream' in window
    ? (window as unknown as { __usCaptureStream: () => Promise<MediaStream> }).__usCaptureStream
    : undefined

export default function UsReportPage() {
  const { orderId } = useParams()
  const navigate = useNavigate()
  const { token } = theme.useToken()
  const orderIdNum = Number(orderId)

  const [instance, setInstance] = useState<ReportInstanceView | null>(null)
  const [enterError, setEnterError] = useState<ApiError | null>(null)
  const [content, setContent] = useState<ReportInstanceView['content'] | null>(null)
  const [overRangeFlags, setOverRangeFlags] = useState<ReportOverRangeFlag[]>([])
  const [savedAt, setSavedAt] = useState<Date | null>(null)
  const [captureOpen, setCaptureOpen] = useState(false)
  const [criticalReported, setCriticalReported] = useState(false)
  const dirtyTimer = useRef<ReturnType<typeof setTimeout> | null>(null)
  const contentRef = useRef(content)
  contentRef.current = content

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
  const [activeTokens, setActiveTokens] = useState<UsOrderStatus[]>([])
  const [captureMinimized, setCaptureMinimized] = useState(false)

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

  const scheduleAutosave = (next: ReportInstanceView['content']) => {
    if (dirtyTimer.current) clearTimeout(dirtyTimer.current)
    dirtyTimer.current = setTimeout(() => {
      if (!next || !Number.isFinite(orderIdNum)) return
      usReportApi
        .saveDraft(orderIdNum, next)
        .then((result) => {
          setOverRangeFlags(result.overRangeFlags ?? [])
          setSavedAt(new Date())
        })
        .catch(() => undefined)
    }, 5000)
  }
  useEffect(() => () => {
    if (dirtyTimer.current) clearTimeout(dirtyTimer.current)
  }, [])

  useEffect(() => {
    let alive = true
    if (!Number.isFinite(orderIdNum)) return undefined
    usReportApi
      .enterReport(orderIdNum)
      .then((view) => {
        if (alive) {
          setInstance(view)
          setContent(view.content)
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
  const chipActive = (chip: ReportStatusLabel) => chip.tokens.every((item) => activeTokens.includes(item))
  const statusHue = (status: UsOrderStatus) => chipIndex.get(status)?.hue ?? null
  const reportStatusChip = (row: UsOrderView) => {
    const hue = statusHue(row.status)
    const label = chipIndex.get(row.status)?.label ?? row.status
    return (
      <span
        data-status-hue={hue}
        style={{
          display: 'inline-flex', alignItems: 'center', padding: '6px 12px', lineHeight: 1,
          borderRadius: 999, whiteSpace: 'nowrap', fontWeight: 500,
          border: `1px solid ${hue ?? token.colorBorder}`, background: token.colorBgContainer, color: token.colorText,
        }}
      >
        {label}
      </span>
    )
  }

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
    <div
      className="usrp"
      style={{
        // the EIS report-page recipe, adapted for the nested shell: position
        // FIXED relative to the viewport (unlike EIS's absolute — which worked
        // only because their el-main had no positioning context; our
        // BasicLayout's Content carries padding+overflow that would clip it).
        // fixed ignores every ancestor position/overflow and covers the whole
        // viewport edge-to-edge — the shell header/sider stay mounted underneath.
        position: 'fixed', inset: 0, zIndex: 30,
      }}
    >
      <style>{pageCss(token)}</style>
      <div className="workbench">
        {/* ── left: the diagnosis queue rail ── */}
        <aside className="rail wb-card" aria-label="诊断队列">
          <div className="rail-head" role="group" aria-label="日期导航">
            <span className="datenav">
              <span className="datenav-title">诊断队列</span>
            </span>
            <span className="spacer" />
            <span className="mini-refresh">
              自动刷新
              <Switch id="us-autorefresh" aria-label="自动刷新" size="small" checked onChange={() => undefined} />
            </span>
          </div>
          <div className="rail-chips">
            {statusLabels.map((chip) => (
              <span
                key={chip.label}
                role="button"
                aria-label={`${chip.label} ${chipCount(chip)}`}
                data-status-hue={chip.hue}
                className={chipActive(chip) ? 'schip active' : 'schip'}
                onClick={() => toggleChip(chip)}
              >
                {chip.label} <span className="n">{chipCount(chip)}</span>
              </span>
            ))}
            <div className="rail-search">
              <QuickSearchInput value={railSearch} onChange={(e) => setRailSearch(e.target.value)} />
              <Select
                aria-label="检查室条件"
                allowClear
                placeholder="全部检查室"
                className="room-sel"
                size="small"
                value={roomId ?? undefined}
                onChange={(v) => setRoomId(v ?? null)}
                options={rooms.map((room) => ({ value: room.id, label: room.name }))}
              />
            </div>
          </div>
          <div className="rail-cards">
            {rows.map((row) => (
              <QueueOrderCard
                key={row.orderId}
                row={row}
                genderItems={genderItems}
                statusHue={statusHue}
                statusChip={reportStatusChip}
                actions={
                  <ConsoleAction label="呼叫" icon="call" onClick={() => undefined} />
                }
                bandChip={row.orderId === orderIdNum ? <span className="band-chip">我 · 锁定</span> : undefined}
                expanded={!!expandedItems[row.orderId]}
                onToggleItems={() => setExpandedItems((prev) => ({ ...prev, [row.orderId]: !prev[row.orderId] }))}
              />
            ))}
            {!loading && rows.length === 0 && (
              <div style={{ padding: 16, color: token.colorTextTertiary, textAlign: 'center' }}>暂无诊断单</div>
            )}
          </div>
          <div className="rail-foot" style={{ padding: '7px 10px', borderTop: `1px solid ${token.colorBorderSecondary}`, fontSize: 11.5, color: token.colorTextSecondary }}>
            诊断队列
          </div>
        </aside>

        {/* ── center: the bench ── */}
        <main className="bench wb-card">
          {enterError && (
            <div style={{ padding: '8px 12px', background: token.colorErrorBg, color: token.colorError, fontSize: 13, borderBottom: `1px solid ${token.colorErrorBg}` }}>
              {enterError.msg} — 退出诊断
            </div>
          )}
          <div className="bench-top">
            <div className="tilegrp">
              <button className="tile warn" aria-label="退出诊断" title="退出诊断，回列表" onClick={() => navigate('/us/worklist')}>
                <LeftOutlined />退出
              </button>
            </div>
            <div className="tilegrp">
              <button className="tile" aria-label="保存草稿" title="暂存当前编辑" onClick={() => content && usReportApi.saveDraft(orderIdNum, content).then((result) => {
                setOverRangeFlags(result.overRangeFlags ?? [])
                setSavedAt(new Date())
              }).catch(() => undefined)}>
                <SaveOutlined />保存草稿
              </button>
              <button
                className="tile on-primary"
                aria-label="完成报告"
                title="提交即已诊断并签发——US 一级"
                disabled={instance?.status !== 'IN_DIAGNOSIS'}
                onClick={() => usReportApi.submitReport(orderIdNum).then((view) => {
                  setInstance(view)
                  setContent(view.content)
                }).catch(() => undefined)}
              >
                <CheckOutlined />完成报告
              </button>
              <button className="tile off" aria-label="打印" title="已诊断后可用（打印版式/机制归打印单独提案——本提案只保留入口）" disabled={instance?.status !== 'COMPLETED'}>
                <PrinterOutlined />打印
              </button>
              <button
                className="tile danger"
                aria-label="放弃"
                title="放弃本次编辑，解锁回待诊断"
                disabled={instance?.status !== 'IN_DIAGNOSIS'}
                onClick={() => usReportApi.abandonReport(orderIdNum).then((view) => {
                  setInstance(view)
                  setContent(view.content)
                }).catch(() => undefined)}
              >
                <CloseOutlined />放弃
              </button>
            </div>
            <div className="tilegrp">
              <button
                className={criticalReported ? 'tile crit on' : 'tile crit'}
                aria-label="危急值"
                title="危急值上报开关：上报态亮红——红只给临床警示"
                onClick={() => setCriticalReported((prev) => !prev)}
              >
                <AlertOutlined />危急值
              </button>
              <button className="tile" aria-label="申请单" title="查看 HIS 申请单来源">
                <FileTextOutlined />申请单
              </button>
              <button className="tile" aria-label="存为模板" title="把当前节区存为个人模板">
                <StarOutlined />存为模板
              </button>
            </div>
            {savedAt && (
              <span className="autosave" aria-label="已自动保存">
                <span className="dot" />
                编辑内容已自动保存
                <span className="t">{savedAt.toLocaleTimeString('zh-CN', { hour12: false })}</span>
              </span>
            )}
          </div>

          <div className="bench-body">
            <div className="paper">
              {instance && content ? (
                <>
                  {/* the patient strip (the three-row anatomy; no title row) */}
                  <div className="pstrip">
                    {currentRow && (
                      <>
                        <div className="paper-watermark">US</div>
                        <span
                          className="paper-status"
                          data-status-hue={statusHue(instance.status as UsOrderStatus) ?? undefined}
                          style={{ background: token.colorWarningBg, color: token.colorWarning }}
                        >
                          ● {chipIndex.get(instance.status as UsOrderStatus)?.label ?? instance.status}
                        </span>
                        <div className="pstrip-row">
                          <span className="pf"><span className="k">姓名</span><span className="v strong">{currentRow.patientSnapshot?.name ?? '无名氏'}</span></span>
                          {currentRow.patientSnapshot?.gender != null && (
                            <span className="pf"><span className="k">性别 · 年龄</span><span className="v">{resolveDictLabel(genderItems, currentRow.patientSnapshot.gender)}{currentRow.patientSnapshot.age ? ` · ${currentRow.patientSnapshot.age}` : ''}</span></span>
                          )}
                          <span className="pf"><span className="k">影像号</span><span className="v mono">{currentRow.patientSnapshot?.patId}</span></span>
                          <span className="pf"><span className="k">检查号</span><span className="v mono">{currentRow.accessionNo}</span></span>
                        </div>
                        <div className="pstrip-row">
                          <span className="pf"><span className="k">检查室 · 设备</span><span className="v">{currentRow.roomName ?? '—'}</span></span>
                          <span className="pf"><span className="k">申请医生</span><span className="v">{currentRow.applyDoctor ?? '—'}</span></span>
                          {currentRow.applyDept && <span className="pf"><span className="k">申请科室</span><span className="v">{currentRow.applyDept}</span></span>}
                          {currentRow.note && <span className="pf"><span className="k">临床诊断</span><span className="v">{currentRow.note}</span></span>}
                        </div>
                        <div className="pstrip-row">
                          <span className="pf"><span className="k">检查项目</span><span className="v">{currentRow.examItems.map((item) => item.itemName).join('、')}</span></span>
                        </div>
                      </>
                    )}
                  </div>

                  {/* block: 报告贴图 (the paper strip; drag-reorder) */}
                  <div className="sec-cap">报告贴图<span className="cap-hint">拖拽重排编号 · 双击面板缩略图转贴图</span></div>
                  <div className="pimgs">
                    {(instance.images ?? []).map((image) => (
                      <div key={image.id} className="pimg">
                        <img src={image.url} alt={`贴图 ${image.numberNo}`} />
                        <span className="no">{image.numberNo}</span>
                      </div>
                    ))}
                    {!(instance.images ?? []).length && (
                      <div className="pimgs-empty">暂无贴图 — 右侧面板双击临时池缩略图转贴图</div>
                    )}
                  </div>

                  {/* block: 节 — measure-section paragraphs */}
                  {content.sections.map((section, sectionIndex) => (
                    <div key={`${section.name}-${sectionIndex}`} className="m-para">
                      <span className="m-para-name">{section.name}</span>
                      {section.measures.map((measure, measureIndex) => {
                        const flagged = overRangeFlags.some(
                          (flag) => flag.sectionIndex === sectionIndex && flag.measureIndex === measureIndex && flag.overRange,
                        )
                        return (
                          <div key={measure.code} className="m-row">
                            <span className="m-cell w-label">{measure.label}</span>
                            <span className={flagged ? 'm-num-wrap over' : 'm-num-wrap'}>
                              <InputNumber
                                aria-label={measure.label}
                                size="small"
                                style={{ width: '100%', height: '100%', border: 'none', background: 'transparent', padding: 0 }}
                                controls={false}
                                value={measure.value === '' || measure.value == null ? null : Number(measure.value)}
                                onChange={(next) => setMeasureValue(sectionIndex, measureIndex, next == null ? '' : String(next))}
                              />
                              <span className="m-num-unit">{measure.unit}</span>
                            </span>
                          </div>
                        )
                      })}
                    </div>
                  ))}

                  {/* block: 影像学所见 */}
                  <div className="sec-cap">影像学所见<span className="cap-hint">测量节之外的文字所见 · 节由模板定义，书写面不增删</span></div>
                  <div className="op-box big">
                    <textarea
                      aria-label="影像学所见"
                      style={{ width: '100%', minHeight: 240, border: 'none', background: 'transparent', fontSize: 13, lineHeight: 1.9, outline: 'none', resize: 'vertical', color: token.colorText, fontFamily: 'inherit' }}
                      value={content.findingsText}
                      onChange={(e) => setContent((prev) => {
                        if (!prev) return prev
                        const next = { ...prev, findingsText: e.target.value }
                        scheduleAutosave(next)
                        return next
                      })}
                    />
                  </div>

                  {/* block: 影像学意见 */}
                  <div className="sec-cap">影像学意见</div>
                  <div className="op-box">
                    <textarea
                      aria-label="影像学意见"
                      style={{ width: '100%', minHeight: 140, border: 'none', background: 'transparent', fontSize: 13, lineHeight: 1.9, outline: 'none', resize: 'vertical', color: token.colorText, fontFamily: 'inherit' }}
                      value={content.impression}
                      onChange={(e) => setContent((prev) => {
                        if (!prev) return prev
                        const next = { ...prev, impression: e.target.value }
                        scheduleAutosave(next)
                        return next
                      })}
                    />
                  </div>

                  {/* the signature strip */}
                  <div className="sign-strip">
                    <span className="sig-slot"><span className="k">记录医生</span><span className="mini-sel">—<span className="caret">▾</span></span></span>
                    <span className="sig-slot"><span className="k">诊断医生</span><span className="echo-txt">提交即签</span></span>
                    <span className="sig-slot"><span className="k">诊断时间</span><span className="echo-txt">完成报告后写入</span></span>
                  </div>
                </>
              ) : (
                <div style={{ margin: 'auto', color: token.colorTextTertiary, fontSize: 13 }}>进入报告中…</div>
              )}
            </div>
          </div>
        </main>

        {/* ── right: 模板库 + 影像 ── */}
        <aside className="side wb-card" aria-label="模板与影像">
          <div className="side-block tpl">
            <div className="side-head">
              <span className="st">模板库</span>
            </div>
            <TemplatePanel onApply={(next) => setContent(next)} />
          </div>
          <div className="side-block img">
            <div className="side-head">
              <span className="st">影像</span>
              <span className="hs-btn">
                <Button type="primary" size="small" aria-label="采集影像" onClick={() => setCaptureOpen(true)} icon={<CameraOutlined />}>
                  采集
                </Button>
              </span>
            </div>
            <ImagePanel orderId={orderIdNum} />
          </div>
        </aside>

        {/* ── far right: the icon rail (RCP side-list 同构) ── */}
        <HistorySideRail
          patientUid={currentRow?.patientUid}
          patientName={currentRow?.patientSnapshot?.name ?? undefined}
          className="side-list wb-card"
        />

        {/* the capture float window + the minimized hanging chip */}
        {captureOpen && (
          <CaptureFloatWindow
            orderId={orderIdNum}
            onClose={() => { setCaptureOpen(false); setCaptureMinimized(true) }}
            getMediaStream={captureTestStream}
          />
        )}
        {!captureOpen && captureMinimized && (
          <button
            type="button"
            aria-label="影像采集 · 已最小化"
            style={{ position: 'fixed', right: 60, bottom: 24, zIndex: 1100, borderRadius: 8, border: `1px solid ${token.colorPrimaryBorder}`, background: token.colorBgContainer, padding: '8px 12px', color: token.colorPrimary, cursor: 'pointer' }}
            onClick={() => { setCaptureOpen(true); setCaptureMinimized(false) }}
          >
            影像采集 · 已最小化
          </button>
        )}
      </div>
    </div>
  )
}
