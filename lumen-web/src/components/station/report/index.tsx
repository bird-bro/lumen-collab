import { AlertOutlined, CameraOutlined, CheckOutlined, CloseOutlined, EditOutlined, ExperimentOutlined, EyeOutlined, FileTextOutlined, FormOutlined, LeftOutlined, LockOutlined, MenuUnfoldOutlined, MoreOutlined, PrinterOutlined, RightOutlined, SaveOutlined, StarOutlined } from '@ant-design/icons'
import { Button, DatePicker, Drawer, Dropdown, Form, Image, Input, InputNumber, message, Modal, Popover, Select, theme, Tooltip, TreeSelect } from 'antd'
import dayjs, { type Dayjs } from 'dayjs'
import { rangePresets } from '@/utils/date-presets'
import { useCallback, useEffect, useLayoutEffect, useRef, useState } from 'react'
import { useLocation, useNavigate, useParams } from 'react-router-dom'
import { ApiError } from '@/api/client'
import { getUserPref, putUserPref } from '@/api/user-pref'
import { useReportWorkbench } from './report-runtime'
import type {
  BodyMapConfig,
  CaptureFileItem,
  CompareWritePair,
  CompareWriteSource,
  LesionTagItem,
  LesionTagSnapshot,
  RecordDoctorOption,
  ReportImageItem,
  ReportInstanceView,
  ReportOrderStatus,
  ReportOrderView,
  ReportOverRangeFlag,
  ReportStatus,
  ReportTemplateNode,
  ReportStatusLabel,
  SavePersonalReportTemplateBody,
  ScopeDeviceOption,
} from './report-contracts'
import type { PathologyView } from '@/api/endo-reports'
import { LesionTagPickerContent } from './lesion-tag-picker'
import { PathologyDialog } from './pathology-dialog'
import { ScopeDevicePicker } from './scope-device-picker'
import { SketchPanel, buildSketchDots } from './sketch-panel'
import { uploadSketchSnapshot } from './sketch-snapshot'
import { ApplyOrderModal } from '@/pages/us/shared/ApplyOrderModal'
import { QueueOrderCard } from '@/pages/us/shared/QueueOrderCard'
import { AutoRefreshSwitch, QuickSearchInput, RAIL_MAX_WIDTH_DEFAULT, RAIL_MIN_WIDTH } from '@/pages/us/shared/QueueRail'
import { hueChipColors } from '@/pages/us/shared/chip-colors'
import { useAuthStore } from '@/stores/auth'
import { GENDER_DICT_ID, PATHOLOGY_HP_BRIDGE, PATHOLOGY_HP_DICT_ID, PATHOLOGY_SCREEN_BRIDGE, PATHOLOGY_SCREEN_DICT_ID, dictEnumOptions, resolveDictLabel } from '@/utils/dict-items'
import { useDictItems } from '@/hooks/use-dict-items'
import * as captureRetryDb from '@/utils/capture-retry-db'
import type { PendingVideoUpload } from '@/utils/capture-retry-db'
import { CaptureFloatWindow } from './CaptureFloatWindow'
import { ImagePanel, type PendingVideoPoolItem } from './ImagePanel'
import { TemplatePanel, type TemplateScope } from './TemplatePanel'
import CriticalValueDialog from './CriticalValueDialog'
import { HistorySideRail } from './HistorySideRail'
import PrintPreviewDialog from './print-preview-dialog'
import { runDirectPrint } from './direct-print'

type PendingVideoUploadWithUrl = PendingVideoUpload & { url: string }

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
  .usrp { padding: 0px; height: 100vh; min-height: 0; box-sizing: border-box; position: relative;
    background: ${v.pageBg}; }
  .usrp * { box-sizing: border-box; }
  .usrp .workbench { display: flex; gap: 2px; align-items: stretch; height: 100%; min-height: 0; }
  .usrp .wb-card { background: ${v.card}; border: 1px solid ${v.line}; border-radius: ${v.radius};
    box-shadow: ${v.shadow}; overflow: hidden; display: flex; flex-direction: column; }

  /* ── left rail ── */
  .usrp .rail-head { display: flex; align-items: center; gap: 6px; flex-wrap: nowrap;
    padding: 8px 10px; border-bottom: 1px solid ${v.line}; background: ${v.grayWeak}; }
  .usrp .rail-chips { display: flex; align-items: center; gap: 6px; flex-wrap: wrap;
    padding: 7px 10px; border-bottom: 1px solid ${v.line}; background: ${v.card}; }
  .usrp .rail-search { flex-basis: 100%; display: flex; align-items: center; gap: 6px; }
  .usrp .room-sel { flex: none; min-width: 128px; }
  .usrp .rail-cards { flex: 1; overflow-y: auto; min-height: 0;
    display: flex; flex-direction: column; gap: 8px; padding: 9px 10px; }
  /* the entered card's position anchor (the scroll target + the cur fill; the
     card's inline chrome wins the cascade — the page-scoped !important, the
     .m-num idiom) */
  .usrp [data-ocard-cur] .us-ocard { border-color: ${v.primary} !important; background: ${v.primaryWeak} !important; }
  /* the rail card hover fill — the registration CardListContainer tr:hover grammar mirrored */
  .usrp .rail-cards .us-ocard:hover { background: ${v.primaryWeak} !important; }

  /* ── center bench ── */
  .usrp .bench { flex: 1; min-width: 600px; }
  .usrp .bench-top { display: flex; align-items: center; gap: 4px; flex-wrap: wrap;
    padding: 4px; border-bottom: 1px solid ${v.line}; background: ${v.grayWeak}; }
  .usrp .tilegrp { display: flex; gap: 3px; padding: 3px; background: ${v.card}; flex-wrap: wrap;
    border: 1px solid ${v.line}; border-radius: 8px; }
  .usrp .tilegrp .tilegrp-inner { display: flex; gap: 3px; }
  .usrp .tile { width: 76px; height: 56px; border: none; background: transparent; border-radius: 6px;
    display: flex; flex-direction: column; align-items: center; justify-content: center; gap: 4px;
    font-size: 16px; color: ${v.primary}; cursor: pointer; user-select: none; }
  .usrp .tile:hover { background: ${v.primaryWeak}; }
  .usrp .tile svg { width: 20px; height: 20px; }
  .usrp .tile.warn { color: ${v.orange}; }
  .usrp .tile.warn:hover { background: ${v.orangeWeak}; }
  .usrp .tile.danger { color: ${v.danger}; }
  .usrp .tile.danger:hover { background: ${v.dangerWeak}; }
  .usrp .tile.off { color: ${v.ink3}; background: transparent; opacity: .55; cursor: default; }
  .usrp .tile.off:hover { background: transparent; }
  .usrp .tile.crit { color: ${v.ink2}; }
  .usrp .tile.crit:hover { background: ${v.dangerWeak}; color: ${v.danger}; }
  .usrp .tile.crit.on, .usrp .tile.crit.on:hover { color: ${WHITE}; background: ${v.danger}; }
  /* the pathology tile (user ruling 2026-12-30): gray ink while the record is
     empty (still clickable — off's dead cursor would lie), the family action
     blue once any pathology field is filled */
  .usrp .tile.path { color: ${v.ink2}; }
  .usrp .autosave { margin-left: auto; display: inline-flex; flex-direction: column; align-items: center; gap: 2px;
    font-size: 13px; color: ${v.green}; background: ${v.greenWeak};
    border: 1px solid ${v.greenWeak}; border-radius: 999px; padding: 4px; }
  .usrp .autosave .row1 { display: inline-flex; align-items: center; gap: 6px; }
  .usrp .autosave .dot { width: 6px; height: 6px; border-radius: 50%; background: ${v.green};
    animation: usrp-apulse 2.4s ease-in-out infinite; }
  @keyframes usrp-apulse { 0%,100% { opacity: .35 } 50% { opacity: 1 } }
  .usrp .autosave .t { font-family: ${v.mono}; font-size: 11px; color: ${v.ink2}; line-height: 1; }
  .usrp .bench-body { flex: 1; min-height: 0; overflow-y: auto; background: ${v.pageBg}; padding: 0;
    display: flex; flex-direction: column; }

  /* ── paper ── */
  .usrp .paper { max-width: none; margin: 0; background: ${v.card};
    padding: 0; position: relative; flex: 1 1 auto; display: flex; flex-direction: column; }
  .usrp .paper-actions { display: flex; align-items: center; gap: 6px; padding: 8px 10px;
    border-bottom: 1px solid ${v.line}; background: ${v.grayWeak}; }
  .usrp .paper-actions .ant-btn + .ant-btn { margin-left: 6px; }
  .usrp .paper-scroll { padding: 12px; display: flex; flex-direction: column; gap: 8px;
    overflow-y: auto; min-height: 0; }
  .usrp .pstrip { background: ${v.paperEcho}; border-radius: ${v.radius}; padding: 10px 14px;
    display: flex; flex-direction: column; gap: 7px; position: relative; }
  .usrp .pstrip-row { position: relative; display: flex; align-items: center; gap: 18px;
    flex-wrap: wrap; font-size: 16px; }
  .usrp .pstrip-row .pf { display: inline-flex; align-items: baseline; gap: 6px; min-width: 0; }
  .usrp .pstrip-row .pf .k { color: ${v.ink3}; font-size: 15px; flex: none; }
  .usrp .pstrip-row .pf .v { color: ${v.ink}; font-weight: 500; }
  .usrp .pstrip-row .pf .v.mono { font-family: ${v.mono}; }
  .usrp .pstrip-row .pf .v.strong { font-size: 18px; font-weight: 700; }
  /* the lead row's values match the name's size (the name keeps its 700 weight) */
  .usrp .pstrip-row.lead .pf .v { font-size: 18px; }
  /* the status chip pins the strip's top-right (zero document-flow height —
     the prototype's .paper-status anatomy); the hue rides the configured status chip map */
  .usrp .paper-status { position: absolute; right: 10px; top: 8px; z-index: 2;
    display: inline-flex; align-items: center; gap: 5px; padding: 6px 12px; line-height: 1;
    border-radius: 999px; white-space: nowrap; font-size: 16px; font-weight: 500; }
  .usrp .paper-watermark { position: absolute; right: 10px; bottom: 4px; pointer-events: none;
    font-size: 40px; font-weight: 800; letter-spacing: .05em; color: rgba(43, 95, 217, .10); user-select: none; line-height: 1; }

  .usrp .sec-cap { display: flex; align-items: center; gap: 4px; margin: 4px 0 4px; padding-left: 6px;
    font-size: 16px; font-weight: 600; color: ${v.ink}; }
  .usrp .sec-cap::before { content: "▎"; color: ${v.primary}; font-size: 12px; }
  /* the editors' shared A−/A+ stepper (one preference, both editors; the
     buttons ride the tile grammar's ghost-hover sense) */
  .usrp .sec-cap .fstep { margin-left: auto; display: inline-flex; align-items: center; gap: 2px; }
  .usrp .fstep-btn { border: none; background: transparent; cursor: pointer; font-size: 12px;
    font-weight: 600; color: ${v.ink3}; padding: 2px 7px; border-radius: 6px; line-height: 1.2;
    user-select: none; }
  .usrp .fstep-btn:hover { color: ${v.primary}; background: ${v.primaryWeak}; }
  .usrp .fstep-size { font-family: ${v.mono}; font-size: 11px; color: ${v.ink3};
    min-width: 34px; text-align: center; }
  .usrp .pimgs { display: flex; flex-wrap: wrap; gap: 10px; }
  .usrp .pimg { position: relative; width: 96px; height: 72px; border-radius: 6px; overflow: hidden;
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
  .usrp .m-para { display: grid; grid-template-columns: repeat(auto-fill, minmax(240px, 1fr));
    gap: 8px 12px; margin: 4px 0; border: 1px solid ${v.line}; border-radius: 8px;
    background: ${v.grayWeak}; padding: 10px 12px; }
  .usrp .m-para-name { grid-column: 1 / -1; font-size: 15px; font-weight: 600; color: ${v.ink}; }
  .usrp .m-para-name::before { content: "▎"; color: ${v.primary}; font-size: 12px; margin-right: 6px; }
  .usrp .m-row { display: flex; align-items: center; gap: 6px; font-size: 14.5px; min-width: 0; max-width: 240px; }
  .usrp .m-cell { flex: 1; min-width: 110px; overflow: hidden; text-overflow: ellipsis;
    white-space: nowrap; color: ${v.ink2}; }
  .usrp .m-num.over { border-color: ${v.danger} !important; }
  .usrp .m-num.over input { color: ${v.danger} !important; }
  .usrp .op-box { border: 1px solid ${v.lineStrong}; border-radius: 8px; padding: 5px 6px;
    min-height: 240px; font-size: 16px; line-height: 1.9; background: ${PAPER}; flex: 1 1 auto; }
  .usrp .op-box.big { min-height: 260px; flex: 2 1 auto; }
  .usrp .op-box textarea { width: 100%; height: 100%; min-height: inherit; border: none;
    background: transparent; font-size: inherit; line-height: inherit; outline: none;
    resize: vertical; color: ${v.ink}; font-family: inherit; padding: 0; }
  /* the VIEW face (2026-12-19 ruling): a locked report reads as read-only — the
     prose boxes mute; antd inputs dim themselves */
  .usrp .paper[data-locked] .op-box { background: ${v.grayWeak}; border-color: ${v.line}; }
  .usrp .paper[data-locked] .op-box textarea { color: ${v.ink2}; }
  .usrp .sign-strip { display: flex; justify-content: space-between; align-items: center;
    gap: 14px; flex-wrap: wrap; margin-top: 2px; padding: 12px 10px;
    border-top: 1px solid ${v.lineStrong}; font-size: 15px; color: ${v.ink2}; }
  .usrp .sign-strip .sig-slot { display: inline-flex; align-items: center; gap: 8px; }
  .usrp .sign-strip .sig-slot .k { color: ${v.ink3}; margin-right: 2px; }
  .usrp .echo-txt { color: ${v.ink3}; font-size: 14px; }
  .usrp .mini-select { width: 132px; }
  .usrp .mini-sel { height: 32px; padding: 0 10px; display: inline-flex; align-items: center;
    justify-content: space-between; gap: 6px; min-width: 128px; font-size: 13.5px; color: ${v.ink};
    background: ${WHITE_BG}; border: 1px solid ${v.lineStrong}; border-radius: 6px; cursor: pointer; }
  .usrp .mini-sel .caret { color: ${v.ink3}; font-size: 10px; }

  /* ── right side ── */
  .usrp .side { flex: 0 0 400px; width: 400px; }
  .usrp .side-block { display: flex; flex-direction: column; min-height: 0; padding: 10px; }
  .usrp .side-block.tpl { flex: 3; padding: 0; border-bottom: 1px solid ${v.line}; }
  .usrp .side-block.img { flex: 2; padding: 0; }
  .usrp [role="tablist"] { margin: 0 0 4px 0; }
  .usrp .ant-tabs-nav-operations.ant-tabs-nav-operations-hidden { padding: 0; }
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
  .usrp .side-list { flex: 0 0 52px; width: 52px; padding: 10px 0; gap: 10px;
    align-items: center; overflow: visible; }
  .usrp .side-item { position: relative; width: 40px; height: 40px; border-radius: 8px; flex: none;
    display: inline-flex; align-items: center; justify-content: center;
    color: ${v.ink3}; cursor: pointer; user-select: none; font-size: 20px; }
  .usrp .side-item:hover { background: ${v.grayWeak}; }
  .usrp .side-item.on { background: ${v.primaryWeak}; }
  .usrp .side-item svg { width: 21px; height: 21px; color: ${v.ink3}; }
  .usrp .side-item:hover svg { color: ${v.primary}; }
  .usrp .side-item.on svg { color: ${v.primary}; }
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
  .usrp .m-num.over { border-color: ${v.danger} !important; }
  .usrp .m-num.over input { color: ${v.danger} !important; }

  /* stage-D dx-row, tags, sketch, pathology and clinical marks */
  .usrp .dx-row { display: flex; gap: 12px; align-items: stretch; }
  .usrp .dx-main { flex: 1; min-width: 0; display: flex; flex-direction: column; }
  .usrp .dx-main .op-box { flex: 1; }
  .usrp .dx-sketch { flex: none; width: 300px; display: flex; flex-direction: column; }
  .usrp .sk-fig { position: relative; background: ${v.card}; border: 1px solid ${v.line}; border-radius: 8px; padding: 8px 8px 6px; }
  .usrp .sk-legend { margin-top: 6px; line-height: 1.9; font-size: 12px; }
  .usrp .sk-legend .lg-item { display: inline-flex; align-items: center; gap: 5px; margin-right: 12px; }
  .usrp .sk-legend .lg-dot { width: 13px; height: 13px; border-radius: 50%; color: ${WHITE}; font-size: 8px; font-weight: 700; display: inline-flex; align-items: center; justify-content: center; font-family: monospace; }
  .usrp .pimg .tagchip, .usrp .ithumb .tagchip { position: absolute; left: 4px; top: 4px; height: 16px; padding: 0 6px; border: none; border-radius: 4px; font-size: 10px; line-height: 16px; color: ${WHITE}; font-weight: 600; cursor: pointer; }
  .usrp .patho-line { display: flex; flex-wrap: wrap; align-items: center; gap: 6px 16px; font-size: 12.5px; }
  .usrp .patho-line .k { color: ${v.ink3}; font-size: 12px; margin-right: 3px; }
  .usrp .patho-chip { padding: 1px 8px; border-radius: 999px; background: ${v.orangeWeak}; color: ${v.orange}; font-size: 11px; }
  .usrp .patho-prose { margin-top: 8px; }
  .usrp .infection-positive { display: inline-flex; margin-right: 8px; padding: 1px 8px; border-radius: 999px; background: ${v.dangerWeak}; color: ${v.danger}; font-size: 12px; }

  /* ── narrow-viewport tile shrink (the EIS ≤1740 header idiom: the button
     box narrows first, the 16px label holds; the 4-char tiles floor at 68) ── */
  @media screen and (max-width: 1740px) {
    .usrp .tile { width: 68px; }
    .usrp .tile svg { width: 18px; height: 18px; }
  }
`
}

/**
 * The editors' font-size preference (batch 6 task 6.3; spec delta
 * `web-us-station` § Editor Font Size Preference): the ladder walks
 * 13/15/16/18 and the UNSTORED default 14 sits between 13 and 15 - stepping
 * leaves it on the direction's adjacent rung. One server preference roams both
 * editors with the account; applies ONLY to the two editors, never the print
 * surfaces (those take their sizes from the print template).
 */
const EDITOR_FONT_LADDER = [13, 15, 16, 18]
const EDITOR_FONT_DEFAULT = 14

/**
 * The narrow-viewport dock (2026-12-16 ruling, the EIS report-page idiom):
 * below this width the diagnosis queue docks OUT of the inline row — the
 * bench-top 队列 tile opens it as a floating drawer riding the SAME card-flow
 * rail body (never a simplified surface). The bound derives from the workbench
 * arithmetic: rail 400 + side 400 + icon rail 52 + gaps 12 + the bench's 600px
 * floor ≈ 1464 — below it the docked rail would squash the bench (the
 * 2026-12-17 deform report).
 */
const RAIL_DOCK_BELOW = 1500

/**
 * The worklist→workbench carry (the 诊断 action's history state, user ruling
 * 2026-12-07): the entered row (the patient strip renders from it DIRECTLY —
 * the rail query may not hold the order yet) + the rail seed conditions. The
 * query carries only what the rail controls express — the chip tokens and the
 * 检查时间 pair at full fidelity, ONE room (a multi-room set degrades to
 * 不过滤: the rail shows the honest superset), the first text condition rides
 * the quick-search. Absent on a deep link — the page keeps its defaults.
 */
export interface ReportEnterState {
  row: ReportOrderView
  query: {
    status: ReportOrderStatus[]
    roomId: number[]
    examStart: string
    examEnd: string
    keyword: string
  }
}

export default function UsReportPage() {
  const workbench = useReportWorkbench()
  const specialContent = workbench.extension.specialContent
  const usOrdersApi = workbench.api.order
  const usReportApi = workbench.api.report
  const captureApi = workbench.api.capture
  const usReportTemplateApi = workbench.api.template
  const bodyHeadings = workbench.bodyHeadings
  const editorFontKey = `${workbench.storagePrefix}.report.editorFontSize`
  const captureTestStream: (() => Promise<MediaStream>) | undefined =
    typeof window !== 'undefined' && workbench.captureStreamKey in window
      ? (window as unknown as Record<string, () => Promise<MediaStream>>)[workbench.captureStreamKey]
      : undefined
  const { orderId } = useParams()
  const navigate = useNavigate()
  const location = useLocation()
  const { token } = theme.useToken()
  const orderIdNum = Number(orderId)
  const carry = (location.state ?? null) as ReportEnterState | null
  const carryRow = carry?.row?.orderId === orderIdNum ? carry.row : null

  // The template tree's anchor chain (us-template-body-expand 2026-12-21): the
  // backend's expand keys for THIS order; a degrade → [] keeps the one-level fallback.
  const [templateAnchorKeys, setTemplateAnchorKeys] = useState<number[]>([])
  useEffect(() => {
    let alive = true
    if (!Number.isFinite(orderIdNum)) return
    usReportTemplateApi
      .listTemplateExpandKeys(orderIdNum, workbench.modality)
      .then((keys) => { if (alive) setTemplateAnchorKeys(keys) })
      .catch(() => { if (alive) setTemplateAnchorKeys([]) })
    return () => { alive = false }
  }, [orderIdNum])


  const [instance, setInstance] = useState<ReportInstanceView | null>(null)
  const [enterError, setEnterError] = useState<ApiError | null>(null)
  const [content, setContent] = useState<ReportInstanceView['content'] | null>(null)
  const [overRangeFlags, setOverRangeFlags] = useState<ReportOverRangeFlag[]>([])
  const [recordDoctorOptions, setRecordDoctorOptions] = useState<RecordDoctorOption[]>([])
  const [recordDoctorBusy, setRecordDoctorBusy] = useState(false)
  const [savedAt, setSavedAt] = useState<Date | null>(null)
  const [captureOpen, setCaptureOpen] = useState(false)
  const captureAutoOpenedRef = useRef<number | null>(null)
  const captureRestoreAfterVideoRef = useRef(false)
  const [bodyMap, setBodyMap] = useState<BodyMapConfig | null>(null)
  const [scopeDevices, setScopeDevices] = useState<ScopeDeviceOption[]>([])
  const [scopeDeviceValue, setScopeDeviceValue] = useState<number | null>(null)
  const [scopeDeviceBusy, setScopeDeviceBusy] = useState(false)
  const [pathology, setPathology] = useState<PathologyView | null>(null)
  const [pathologyOpen, setPathologyOpen] = useState(false)
  const [pathologySaving, setPathologySaving] = useState(false)
  const [tagPickerImageId, setTagPickerImageId] = useState<number | null>(null)
  const [criticalOpen, setCriticalOpen] = useState(false)
  const [applyOpen, setApplyOpen] = useState(false)
  const [templateScope, setTemplateScope] = useState<TemplateScope>('public')
  const [templateRefreshKey, setTemplateRefreshKey] = useState(0)
  const [saveTemplateOpen, setSaveTemplateOpen] = useState(false)
  const [personalFolders, setPersonalFolders] = useState<ReportTemplateNode[]>([])
  const [saveTemplateForm] = Form.useForm<{
    name: string
    upId?: number | null
    finding?: string | null
    impression?: string | null
  }>()
  const dirtyTimer = useRef<ReturnType<typeof setTimeout> | null>(null)
  const pendingSave = useRef<Promise<unknown> | null>(null)
  const contentRef = useRef(content)
  contentRef.current = content
  const scopeDeviceValueRef = useRef<number | null>(null)
  scopeDeviceValueRef.current = scopeDeviceValue
  const scopeDeviceBusyRef = useRef(false)

  const [statusLabels, setStatusLabels] = useState<ReportStatusLabel[]>(
    workbench.statusResolver.fallbackLabels(),
  )
  const [counts, setCounts] = useState<Partial<Record<ReportOrderStatus, number>> | null>(null)
  const [rows, setRows] = useState<ReportOrderView[]>([])
  const [loading, setLoading] = useState(true)
  // the rail seeds from the worklist carry (the entered queue re-opens under
  // the diagnostic list's conditions); the deep-link defaults stay untouched
  const [railSearch, setRailSearch] = useState(carry?.query.keyword ?? '')
  const [roomId, setRoomId] = useState<number | null>(carry?.query.roomId?.length === 1 ? carry.query.roomId[0] : null)
  const [rooms, setRooms] = useState<{ id: number; name: string }[]>([])
  const [expandedItems, setExpandedItems] = useState<Record<number, boolean>>({})
  const [activeTokens, setActiveTokens] = useState<ReportOrderStatus[]>(carry?.query.status ?? [])
  const [captureMinimized, setCaptureMinimized] = useState(false)
  // the 检查时间 anchor (2026-12-04 user ask: the date control queries exam time)
  // — the deep-link default = today's full-day bounds (the worklist ruling); the
  // carry rides the worklist pair verbatim (an empty pair = the honest 不过滤)
  const [examRange, setExamRange] = useState<[Dayjs, Dayjs] | null>(() => {
    const start = carry?.query.examStart
    const end = carry?.query.examEnd
    return start && end ? [dayjs(start), dayjs(end)] : [dayjs().startOf('day'), dayjs().endOf('day')]
  })
  // the rail auto-refresh defaults ON — the 30s tick re-runs the queue (the
  // registration/worklist idiom; the interval never gets a clock test)
  const [autoRefresh, setAutoRefresh] = useState(true)
  const [tick, setTick] = useState(0)
  useEffect(() => {
    if (!autoRefresh) return undefined
    const id = setInterval(() => setTick((t) => t + 1), 30000)
    return () => clearInterval(id)
  }, [autoRefresh])

  // the dock state: the queue rides the inline row only at/above the
  // breakpoint; re-docking closes the drawer (the EIS judgeExpand behavior)
  const [railDocked, setRailDocked] = useState(() => window.innerWidth >= RAIL_DOCK_BELOW)
  const [queueDrawerOpen, setQueueDrawerOpen] = useState(false)
  useEffect(() => {
    const onResize = () => {
      const docked = window.innerWidth >= RAIL_DOCK_BELOW
      setRailDocked(docked)
      if (docked) setQueueDrawerOpen(false)
    }
    window.addEventListener('resize', onResize)
    return () => window.removeEventListener('resize', onResize)
  }, [])

  // the bench-top tail folds into 更多操作 whenever the toolbar would wrap —
  // measured (natural single-row width vs available), never a fixed band
  // (2026-12-17 ruling); the dock state ORs in the <1500 band where the rail
  // leaves, and the no-layout guard keeps jsdom deterministic
  const benchTopRef = useRef<HTMLDivElement | null>(null)
  const tailNaturalRef = useRef(0)
  const [benchTailCollapsed, setBenchTailCollapsed] = useState(false)
  const tailCollapsed = !railDocked || benchTailCollapsed
  useLayoutEffect(() => {
    const el = benchTopRef.current
    if (!el) return undefined
    const check = () => {
      if (!el.clientWidth) return
      const kids = Array.from(el.children) as HTMLElement[]
      // the 4px bench-top column gap; the horizontal padding rides clientWidth
      const natural = kids.reduce((sum, k) => sum + k.offsetWidth, 0) + Math.max(kids.length - 1, 0) * 4
      const tail = el.querySelector<HTMLElement>('[data-tail-grp]')
      const tailW = tail?.offsetWidth ?? 0
      if (!tailCollapsed) {
        // record the tail's expanded width while it is on screen — the
        // re-expand decision needs it once the collapsed tile replaces it
        tailNaturalRef.current = tailW
        if (natural > el.clientWidth) setBenchTailCollapsed(true)
      } else if (natural - tailW + tailNaturalRef.current <= el.clientWidth) {
        setBenchTailCollapsed(false)
      }
    }
    check()
    if (typeof ResizeObserver === 'undefined') return undefined
    const ro = new ResizeObserver(check)
    ro.observe(el)
    return () => ro.disconnect()
  }, [tailCollapsed])

  const dicts = useDictItems([GENDER_DICT_ID, PATHOLOGY_SCREEN_DICT_ID, PATHOLOGY_HP_DICT_ID])
  const genderItems = dicts[GENDER_DICT_ID]

  const chipIndex = workbench.statusResolver.chipIndex(statusLabels)

  useEffect(() => {
    let alive = true
    workbench.statusResolver.labels()
      .then((labels) => {
        if (alive) setStatusLabels(labels)
      })
      .catch(() => {
        if (alive) setStatusLabels(workbench.statusResolver.fallbackLabels())
      })
    return () => {
      alive = false
    }
  }, [])

  /** Materializes the picker's registered-device carry before content writes
   * (backend stores one nullable choice and cannot distinguish never-set). */
  const persistScopeDeviceChoice = async () => {
    if (!specialContent || !editable || scopeDeviceBusyRef.current || !usReportApi.setScopeDevice) return
    if (instance?.scopeDeviceId === scopeDeviceValueRef.current) return
    scopeDeviceBusyRef.current = true
    setScopeDeviceBusy(true)
    try {
      const result = await usReportApi.setScopeDevice(orderIdNum, scopeDeviceValueRef.current)
      setInstance((prev) => prev
        ? { ...prev, scopeDeviceId: result.scopeDeviceId, scopeDeviceText: result.scopeDeviceText }
        : prev)
    } finally {
      scopeDeviceBusyRef.current = false
      setScopeDeviceBusy(false)
    }
  }

  const scheduleAutosave = (next: ReportInstanceView['content']) => {
    if (dirtyTimer.current) clearTimeout(dirtyTimer.current)
    // the read-only gate (2026-12-08): a signed report takes no draft writes
    if (!editable) return
    dirtyTimer.current = setTimeout(() => {
      if (!next || !Number.isFinite(orderIdNum)) return
      const draftRequest = () => usReportApi.saveDraft(orderIdNum, next)
      const save = (specialContent
        ? persistScopeDeviceChoice().then(draftRequest)
        : draftRequest())
        .then((result) => {
          setOverRangeFlags(result.overRangeFlags ?? [])
          setSavedAt(new Date())
        })
        .catch(() => undefined)
        .finally(() => {
          if (pendingSave.current === save) pendingSave.current = null
        })
      pendingSave.current = save
    }, 5000)
  }

  /** The content-verb gate (report-verbs-flush-autosave, 2026-12-11 bug): 预览 /
   *  完成 / 打印 act on the STORED draft, so a pending autosave fires NOW (the
   *  latest editor content) and an in-flight save resolves first — the
   *  version-carrying PUTs serialize instead of racing. A failed flush degrades
   *  to the verb on the last saved state. */
  const flushAutosave = () => {
    if (dirtyTimer.current) {
      clearTimeout(dirtyTimer.current)
      dirtyTimer.current = null
      if (!editable || !content || !Number.isFinite(orderIdNum)) {
        return pendingSave.current ?? Promise.resolve()
      }
      // no in-flight save -> the PUT fires NOW (the verb gate reads it
      // synchronously); one in flight -> the flush chains after it so the
      // version-carrying PUTs never race
      const run = () => {
        const draftRequest = () => usReportApi.saveDraft(orderIdNum, content)
        return (specialContent
          ? persistScopeDeviceChoice().then(draftRequest)
          : draftRequest())
          .then((result) => {
            setOverRangeFlags(result.overRangeFlags ?? [])
            setSavedAt(new Date())
          })
          .catch(() => undefined)
        }
      const prior = pendingSave.current
      const save = prior
        ? prior.catch(() => undefined).then(run)
        : run()
      void save.finally(() => {
        if (pendingSave.current === save) pendingSave.current = null
      })
      pendingSave.current = save
      return save
    }
    if (!specialContent) return pendingSave.current ?? Promise.resolve()
    if (pendingSave.current) {
      return pendingSave.current
        .catch(() => undefined)
        .then(() => persistScopeDeviceChoice())
    }
    return persistScopeDeviceChoice()
  }
  useEffect(() => () => {
    if (dirtyTimer.current) clearTimeout(dirtyTimer.current)
  }, [])

  // the image state lifts here (2026-12-04 user ruling: the side panel owns ONLY
  // the staging pool — the paper strip is the paste list): one source for the
  // strip's drag-reorder/unpin and the pool's paste
  const [captures, setCaptures] = useState<CaptureFileItem[]>([])
  const [reportImages, setReportImages] = useState<ReportImageItem[]>([])
  const [dragIndex, setDragIndex] = useState<number | null>(null)
  const [pendingUploads, setPendingUploads] = useState<PendingVideoUploadWithUrl[]>([])
  const pendingUrlRef = useRef<string[]>([])
  const [retryingPendingIds, setRetryingPendingIds] = useState<Set<string>>(new Set())

  useEffect(() => {
    let alive = true
    if (!Number.isFinite(orderIdNum)) return undefined
    usReportApi
      .enterReport(orderIdNum)
      .then((view) => {
        if (alive) {
          setInstance(view)
          setContent(view.content)
          setReportImages(view.images ?? [])
          setOverRangeFlags((view as { overRangeFlags?: ReportOverRangeFlag[] }).overRangeFlags ?? [])
        }
      })
      .catch((error: unknown) => {
        // EVERY enter refusal surfaces (2026-12-08: a signed COMPLETED report
        // refuses through the state machine and the silent swallow pinned the
        // page at the placeholder forever); the frosted mask keeps its A0440 styling
        if (error instanceof ApiError) setEnterError(error)
      })
    return () => {
      alive = false
    }
  }, [orderIdNum])

  useEffect(() => {
    let alive = true
    if (!specialContent) {
      setBodyMap(null)
      setScopeDevices([])
      setPathology(null)
      return undefined
    }
    specialContent.loadScopeDevices(orderIdNum)
      .then((devices) => { if (alive) setScopeDevices(devices) })
      .catch(() => { if (alive) setScopeDevices([]) })
    Promise.resolve(usReportApi.readPathology?.(orderIdNum))
      .then((record) => { if (alive) setPathology(record ?? null) })
      .catch(() => { if (alive) setPathology(null) })
    return () => { alive = false }
  }, [orderIdNum, specialContent])

  // the entry default (EIS idiom): an in-diagnosis report opens capture ONCE;
  // signed reports stay read-only without a camera window in the way.
  useEffect(() => {
    if (instance?.status !== 'IN_DIAGNOSIS' || captureAutoOpenedRef.current === orderIdNum) return
    captureAutoOpenedRef.current = orderIdNum
    setCaptureOpen(true)
    setCaptureMinimized(false)
  }, [instance?.status, orderIdNum])

  useEffect(() => {
    let alive = true
    usReportApi
      .listRecordDoctorOptions()
      .then((options) => {
        if (alive) setRecordDoctorOptions(options)
      })
      .catch(() => undefined)
    return () => {
      alive = false
    }
  }, [])

  useEffect(() => {
    let alive = true
    captureApi
      .listCaptures(orderIdNum)
      .then((list) => {
        if (alive) setCaptures(list)
      })
      .catch(() => undefined)
    return () => {
      alive = false
    }
  }, [orderIdNum])

  const refreshCaptures = useCallback(() => {
    captureApi.listCaptures(orderIdNum).then(setCaptures).catch(() => undefined)
  }, [orderIdNum])

  const createBlobUrl = (blob: Blob) => (
    typeof URL !== 'undefined' && typeof URL.createObjectURL === 'function'
      ? URL.createObjectURL(blob)
      : ''
  )

  const refreshPendingUploads = useCallback(() => {
    if (!Number.isFinite(orderIdNum)) return
    captureRetryDb
      .listPendingVideos(orderIdNum, ...(workbench.captureRetryDatabaseName ? [workbench.captureRetryDatabaseName] : []))
      .then((rows) => {
        pendingUrlRef.current.forEach((url) => {
          if (typeof URL !== 'undefined' && typeof URL.revokeObjectURL === 'function') {
            URL.revokeObjectURL(url)
          }
        })
        const hydrated = rows.map((row) => ({ ...row, url: createBlobUrl(row.blob) }))
        pendingUrlRef.current = hydrated.map((row) => row.url)
        setPendingUploads(hydrated)
      })
      .catch(() => setPendingUploads([]))
  }, [orderIdNum])

  useEffect(() => {
    refreshPendingUploads()
  }, [refreshPendingUploads])

  const uploadVideoWithRetry = useCallback(async (file: File, uploadId: string) => {
    const record: PendingVideoUpload = {
      uploadId,
      orderId: orderIdNum,
      mime: 'video/webm',
      fileName: file.name,
      createdAt: Date.now(),
      blob: file,
    }
    await captureRetryDb.putPendingVideo(record, ...(workbench.captureRetryDatabaseName ? [workbench.captureRetryDatabaseName] : [])).catch(() => undefined)
    try {
      await captureApi.uploadCapture(orderIdNum, file, uploadId)
      await captureRetryDb.deletePendingVideo(uploadId, ...(workbench.captureRetryDatabaseName ? [workbench.captureRetryDatabaseName] : []))
      refreshCaptures()
      refreshPendingUploads()
    } catch (error) {
      refreshPendingUploads()
      throw error
    }
  }, [orderIdNum, refreshCaptures, refreshPendingUploads])

  const retryPendingVideo = useCallback((item: PendingVideoPoolItem) => {
    if (retryingPendingIds.has(item.uploadId)) return
    setRetryingPendingIds((prev) => new Set(prev).add(item.uploadId))
    const file = new File([item.blob], item.fileName, { type: item.mime })
    void uploadVideoWithRetry(file, item.uploadId)
      .catch(() => undefined)
      .finally(() => {
        setRetryingPendingIds((prev) => {
          const next = new Set(prev)
          next.delete(item.uploadId)
          return next
        })
      })
  }, [retryingPendingIds, uploadVideoWithRetry])

  useEffect(() => () => {
    pendingUrlRef.current.forEach((url) => {
      if (typeof URL !== 'undefined' && typeof URL.revokeObjectURL === 'function') {
        URL.revokeObjectURL(url)
      }
    })
    pendingUrlRef.current = []
  }, [])

  const pasteImage = (captureFileId: number, lesionTag?: LesionTagItem | LesionTagSnapshot | null) => {
    // The two-arg US call stays argument-exact for the unchanged no-extension branch.
    const request = lesionTag === undefined
      ? usReportApi.pasteImage(orderIdNum, captureFileId)
      : usReportApi.pasteImage(orderIdNum, captureFileId, lesionTag)
    void request
      .then((view) => {
        // the pool keeps EVERY staging file visible (2026-12-08 ruling: pasted
        // tiles flip to the checked state; re-paste is blocked client-side and
        // idempotent server-side). The paste response IS the instance view —
        // the strip re-syncs from its images (appending the view object as an
        // item was the url-less PreviewGroup crash)
        setReportImages(view.images ?? [])
      })
      .catch(() => undefined)
  }

  const updateImageTag = (imageId: number, tag: LesionTagItem | null) => {
    if (!usReportApi.updateImageTag) return
    void usReportApi
      .updateImageTag(orderIdNum, imageId, tag)
      .then((view) => setReportImages(view.images ?? []))
      .catch((error) => messageApi.error(error instanceof ApiError ? error.msg : '标签修改失败'))
  }

  const unpinImage = (image: ReportImageItem) => {
    void usReportApi
      .unpinImage(orderIdNum, image.id)
      .then((view) => {
        // the response carries the renumbered strip — re-sync from it
        setReportImages(view.images ?? [])
        if (image.captureFileId) {
          // the cascade keeps the staging file alive — re-fetch to surface it
          refreshCaptures()
        }
      })
      .catch(() => undefined)
  }

  // the pool's checked-tile set (a staging file rides at most one pasted image)
  const minimizeCaptureForVideo = () => {
    captureRestoreAfterVideoRef.current = captureOpen
    if (captureOpen) {
      setCaptureOpen(false)
      setCaptureMinimized(true)
    }
  }

  const restoreCaptureAfterVideo = () => {
    if (captureRestoreAfterVideoRef.current) {
      setCaptureOpen(true)
      setCaptureMinimized(false)
    }
    captureRestoreAfterVideoRef.current = false
  }

  const deletePoolFile = (captureFileId: number) => {
    void captureApi.deleteCapture(captureFileId).then(() => {
      setReportImages((prev) => prev.filter((item) => item.captureFileId !== captureFileId))
      refreshCaptures()
    }).catch(() => undefined)
  }

  const pastedCaptureIds = new Set(reportImages.map((item) => item.captureFileId))
  // the strip's big-image browser state (single click on a pinned image opens it)
  const [stripPreview, setStripPreview] = useState<{ open: boolean; index: number }>({ open: false, index: 0 })
  // the 修改信息 dialog (the bench-top tile affordance — the EIS ModifyInfoDialog
  // shape; the write-back rides the amend contract's field-level snapshot patch)
  const [editOpen, setEditOpen] = useState(false)
  // the RCP-form preview dialog replaces the fullscreen print route (user
  // ruling 2026-12-09); the 打印 tile drives the printer DIRECTLY (2026-12-10
  // ruling - it never opens the dialog, the transient frame rides direct-print)
  const [previewOpen, setPreviewOpen] = useState(false)
  // the direct print's re-entry guard (window.print() blocks; the tile must not
  // stack a second sequence while the browser dialog is up)
  const directPrintBusy = useRef(false)
  const [editForm] = Form.useForm()
  const [messageApi, contextHolder] = message.useMessage()
  // the amended row rides this override (the strip re-renders from it even when the
  // rail query hasn't caught up)
  const [stripOverride, setStripOverride] = useState<ReportOrderView | null>(null)

  const reorderImages = (targetIndex: number) => {
    if (dragIndex == null || dragIndex === targetIndex) {
      setDragIndex(null)
      return
    }
    const next = [...reportImages]
    const [moved] = next.splice(dragIndex, 1)
    next.splice(targetIndex, 0, moved)
    setDragIndex(null)
    setReportImages(next)
    // the server recomputes numberNo — the reorder response carries the
    // persisted order (no extra read needed)
    void usReportApi
      .reorderImages(orderIdNum, next.map((item) => item.id))
      .then((view) => setReportImages(view.images ?? []))
      .catch(() => undefined)
  }

  const applyTimeStart = examRange ? examRange[0].format('YYYY-MM-DD 00:00:00') : null
  const applyTimeEnd = examRange ? examRange[1].format('YYYY-MM-DD 23:59:59') : null

  useEffect(() => {
    let alive = true
    const status = activeTokens.length ? activeTokens : undefined
    setLoading(true)
    usOrdersApi
      .pageOrders({ pageNum: 1, pageSize: 20, status, roomId: roomId ? [roomId] : null, keyword: railSearch.trim() || null, applyTimeStart, applyTimeEnd })
      .then((page) => {
        if (!alive) return
        // the carried row rides the queue even when the fetched page misses it
        // (a deep cohort can push the order past page 1 — the position anchor
        // never drops; the fetched row wins once it appears)
        const records = carryRow && !page.records.some((row) => row.orderId === carryRow.orderId)
          ? [carryRow, ...page.records]
          : page.records
        setRows(records)
        setLoading(false)
      })
      .catch(() => {
        if (alive) setLoading(false)
      })
    // the meter stays per-status (the worklist idiom — no status filter, the
    // chips narrow identically with the list)
    usOrdersApi.statusCounts({ roomId: roomId ? [roomId] : null, keyword: railSearch.trim() || null, applyTimeStart, applyTimeEnd }).then((c) => {
      if (alive) setCounts(c)
    })
    return () => {
      alive = false
    }
  }, [activeTokens, roomId, railSearch, applyTimeStart, applyTimeEnd, tick, carryRow])

  // the position anchor: once the queue renders, scroll the entered card into
  // view — once per entered order (the 30s tick never re-yanks the scroll)
  const scrolledRef = useRef<number | null>(null)
  useEffect(() => {
    if (!rows.length || scrolledRef.current === orderIdNum) return
    const el = document.querySelector('.usrp [data-ocard-cur] .us-ocard')
    if (el) {
      ;(el as HTMLElement & { scrollIntoView?: (options?: { block?: ScrollLogicalPosition }) => void })
        .scrollIntoView?.({ block: 'center' })
      scrolledRef.current = orderIdNum
    }
  }, [rows, orderIdNum])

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
  const statusHue = (status: ReportOrderStatus) => chipIndex.get(status)?.hue ?? null
  // the card status pill (the registration twin, 2026-12-02 final grammar):
  // black ink + the `*BgHover` pastel fill + the solid-hue hairline
  const reportStatusChip = (row: ReportOrderView) => {
    const pair = hueChipColors(statusHue(row.status), token)
    return (
      <span
        data-status-hue={statusHue(row.status)}
        style={{
          display: 'inline-flex', alignItems: 'center', padding: '6px 12px', lineHeight: 1,
          borderRadius: 999, whiteSpace: 'nowrap', fontWeight: 500, fontSize: 16,
          border: `1px solid ${pair.color}`, background: pair.background, color: token.colorText,
        }}
      >
        {chipIndex.get(row.status)?.label ?? row.status}
      </span>
    )
  }
  // the filter chips ride the registration compact-rail grammar: the check
  // glyph makes the checkbox semantics explicit; the hue tints the selected
  // state through the token map
  const schipStyle = (active: boolean, hue: string | null) => {
    const pair = hueChipColors(hue, token)
    return {
      display: 'inline-flex', alignItems: 'center', gap: 6, height: 28, padding: '0 10px',
      borderRadius: 999, cursor: 'pointer', userSelect: 'none' as const,
      fontSize: 16, lineHeight: 1.2, whiteSpace: 'nowrap' as const,
      border: `1px solid ${active ? pair.color : token.colorBorder}`,
      background: active ? pair.background : token.colorBgContainer,
      color: active ? token.colorText : token.colorTextSecondary,
    }
  }
  const chipCheckStyle = (active: boolean, hue: string | null) => {
    const pair = hueChipColors(hue, token)
    return {
      width: 14, height: 14, flex: '0 0 auto', borderRadius: 3,
      display: 'inline-flex', alignItems: 'center', justifyContent: 'center',
      border: `1px solid ${active ? pair.color : token.colorBorder}`,
      background: active ? pair.color : token.colorBgContainer,
      color: token.colorBgContainer, fontSize: 10, lineHeight: 1,
    }
  }
  // the datenav preset group (the registration twin, re-derived per render so a
  // midnight rollover never serves stale anchors)
  const shiftDate = (days: number) => {
    setExamRange((prev) => {
      const start = (prev?.[0] ?? dayjs()).add(days, 'day')
      const end = (prev?.[1] ?? dayjs()).add(days, 'day')
      return [start, end]
    })
  }

  // the rail's switch verb: double-click opens that order's report — the current
  // card is a no-op; the leave flushes the pending autosave (the verb-gate idiom)
  // and the carry mirrors the worklist 诊断 action
  const openOrder = (row: ReportOrderView) => {
    if (row.orderId === orderIdNum) return
    flushAutosave().finally(() => {
      navigate(workbench.reportRoute(row.orderId), {
        state: {
          row,
          query: {
            status: activeTokens,
            roomId: roomId ? [roomId] : [],
            examStart: applyTimeStart ?? '',
            examEnd: applyTimeEnd ?? '',
            keyword: railSearch,
          },
        } satisfies ReportEnterState,
      })
      // picked from the drawer: hand the viewport back to the bench
      setQueueDrawerOpen(false)
    })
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
  // the strip's fact source: the fetched queue row when present, else the
  // carried row (the strip never waits for the rail query — user ruling 2026-12-07)
  const currentRow = stripOverride ?? rows.find((row) => row.orderId === orderIdNum) ?? carryRow

  useEffect(() => {
    let alive = true
    if (!specialContent) return undefined
    specialContent.loadBodyMap(orderIdNum, currentRow?.examBody ?? null)
      .then((config) => { if (alive) setBodyMap(config) })
      .catch(() => { if (alive) setBodyMap(null) })
    return () => { alive = false }
  }, [orderIdNum, currentRow?.examBody, specialContent])

  useEffect(() => {
    if (!instance) return
    setScopeDeviceValue(instance.scopeDeviceId ?? currentRow?.deviceId ?? null)
  }, [instance, currentRow?.deviceId])

  // the read-only gate (2026-12-08: a signed report is a VIEW — the editing surface
  // unlocks only in IN_DIAGNOSIS; the 修改报告 tile owns the explicit recall)
  const editable = instance?.status === 'IN_DIAGNOSIS'
  // the signed gate (the print tiles' v1 entry: COMPLETED/PRINTED only — the
  // PRINTED reprint reuses the same tiles with the chip unchanged)
  const signed = instance?.status === 'COMPLETED' || instance?.status === 'PRINTED'
  const criticalValue = instance?.criticalValue ?? null
  const criticalOn = criticalValue?.status === 'REPORTED' || criticalValue?.status === 'CONFIRMED'
  const criticalTitle = criticalValue?.status === 'CONFIRMED'
    ? `危急值已确认：${criticalValue?.criticalText ?? ''}`
    : criticalValue?.status === 'REPORTED'
      ? `危急值待确认：${criticalValue?.criticalText ?? ''}`
      : criticalValue?.status === 'CANCELLED'
        ? `危急值已撤销：${criticalValue?.criticalText ?? ''}`
        : '危急值'

  const positiveInfections = [
    ['hbsag', '乙肝表面抗原'] as const,
    ['hcvAb', '丙肝抗体'] as const,
    ['hivAb', '艾滋抗体'] as const,
    ['tpAb', '梅毒抗体'] as const,
  ].filter(([field]) => pathology?.[field] === 'POSITIVE')
  const pathologyHasData = !!pathology && Object.values(pathology).some((value) => value !== null && value !== undefined && value !== '')
  const pathologyHasResult = !!(pathology?.pathologyNo || pathology?.pathoFinding || pathology?.pathoImpression)
  const pathologyChip = pathologyHasResult
    ? '已回填'
    : pathology?.biopsySite
      ? '结果待回填'
      : null
  const pathologyMode: 'edit' | 'backfill' = editable ? 'edit' : 'backfill'
  const pathologyButtonEnabled = editable
    ? !!specialContent?.pathology?.canEdit()
    : signed && !!specialContent?.pathology?.canBackfill()
  const pathologyScreenOptions = dictEnumOptions(dicts[PATHOLOGY_SCREEN_DICT_ID] ?? [], PATHOLOGY_SCREEN_BRIDGE)
  const pathologyHpOptions = dictEnumOptions(dicts[PATHOLOGY_HP_DICT_ID] ?? [], PATHOLOGY_HP_BRIDGE)

  const applyScopeDevice = async (deviceId: number | null) => {
    if (!editable || scopeDeviceBusyRef.current || !usReportApi.setScopeDevice) return
    const prior = scopeDeviceValueRef.current
    setScopeDeviceValue(deviceId)
    scopeDeviceValueRef.current = deviceId
    scopeDeviceBusyRef.current = true
    setScopeDeviceBusy(true)
    try {
      const result = await usReportApi.setScopeDevice(orderIdNum, deviceId)
      setInstance((prev) => prev
        ? { ...prev, scopeDeviceId: result.scopeDeviceId, scopeDeviceText: result.scopeDeviceText }
        : prev)
    } catch (error) {
      setScopeDeviceValue(prior)
      scopeDeviceValueRef.current = prior
      messageApi.error(error instanceof ApiError ? error.msg : '镜号保存失败')
    } finally {
      scopeDeviceBusyRef.current = false
      setScopeDeviceBusy(false)
    }
  }

  const savePathologyRecord = async (values: Record<string, unknown>) => {
    if (editable) {
      if (!usReportApi.savePathology) return
      setPathologySaving(true)
      try {
        setPathology(await usReportApi.savePathology(orderIdNum, values as unknown as PathologyView))
        setPathologyOpen(false)
      } catch (error) {
        messageApi.error(error instanceof ApiError ? error.msg : '病理信息保存失败')
      } finally {
        setPathologySaving(false)
      }
      return
    }
    if (!usReportApi.backfillPathology) return
    setPathologySaving(true)
    try {
      setPathology(await usReportApi.backfillPathology(orderIdNum, {
        pathologyNo: (values.pathologyNo as string | null) ?? null,
        pathoFinding: (values.pathoFinding as string | null) ?? null,
        pathoImpression: (values.pathoImpression as string | null) ?? null,
      }))
      setPathologyOpen(false)
    } catch (error) {
      messageApi.error(error instanceof ApiError ? error.msg : '病理回填失败')
    } finally {
      setPathologySaving(false)
    }
  }

  // the compare drawer's current-column snapshot source; signed identity is backend
  // truth, while the picker only uses the session profile as the unsigned default
  const profile = useAuthStore((s) => s.profile)
  // the picker value is instance truth when selected; an unsigned NULL defaults to the
  // session operator VISUALLY only (submit's backend fallback owns the persistence)
  const recordDoctorValue = signed
    ? instance?.recordBy ?? undefined
    : instance?.recordBy ?? profile?.uid ?? undefined
  const doctorOptions: RecordDoctorOption[] = (() => {
    const options = [...recordDoctorOptions]
    if (recordDoctorValue != null && !options.some((option) => option.uid === recordDoctorValue)) {
      options.unshift({
        uid: recordDoctorValue,
        name: signed
          ? instance?.recordByName ?? `UID ${recordDoctorValue}`
          : profile?.name ?? `UID ${recordDoctorValue}`,
      })
    }
    return options
  })()

  const prepareSketchSnapshot = async () => {
    if (!specialContent || !bodyMap || !usReportApi.saveSketchSnapshot) return
    try {
      const result = await uploadSketchSnapshot(
        orderIdNum,
        bodyMap.imageUrl,
        buildSketchDots(reportImages, bodyMap.tags),
        (id, file) => usReportApi.saveSketchSnapshot!(id, file),
      )
      setInstance((prev) => (prev ? { ...prev, sketchUrl: result.url } : prev))
    } catch (error) {
      messageApi.error(error instanceof ApiError ? error.msg : '示意图快照生成失败')
      throw error
    }
  }

  const saveDraftNow = async () => {
    if (!content || !Number.isFinite(orderIdNum)) return
    if (dirtyTimer.current) {
      clearTimeout(dirtyTimer.current)
      dirtyTimer.current = null
    }
    try {
      const result = await persistScopeDeviceChoice()
        .then(() => usReportApi.saveDraft(orderIdNum, content))
      setOverRangeFlags(result.overRangeFlags ?? [])
      setSavedAt(new Date())
    } catch (error) {
      if (error instanceof ApiError) messageApi.error(error.msg)
      else messageApi.error('保存失败')
    }
  }

  const submitWithSketch = async () => {
    try {
      await flushAutosave()
      await prepareSketchSnapshot()
      const view = await usReportApi.submitReport(orderIdNum)
      setInstance(view)
      setContent(view.content)
      messageApi.success('报告完成')
      setRows((prev) => prev.map((row) => row.orderId === orderIdNum
        ? { ...row, status: view.status } : row))
    } catch (error) {
      if (error instanceof ApiError) messageApi.error(error.msg)
      // composition errors already have their visible gate; API refusals surface above
    }
  }

  const printWithSketch = async () => {
    if (directPrintBusy.current) return
    directPrintBusy.current = true
    try {
      await flushAutosave()
      if (!content?.findingsText?.trim()) {
        messageApi.warning(`${bodyHeadings.finding}为空，请先书写所见`)
        return
      }
      await prepareSketchSnapshot()
      await runDirectPrint(orderIdNum, (status) => {
        setInstance((prev) => (prev ? { ...prev, status: status as ReportStatus } : prev))
        setRows((prev) => prev.map((row) => row.orderId === orderIdNum
          ? { ...row, status: status as ReportOrderStatus } : row))
      }, workbench.api.report)
    } catch (error) {
      messageApi.error(error instanceof ApiError ? error.msg : '打印失败')
    } finally {
      directPrintBusy.current = false
    }
  }

  const applyRecordDoctor = async (uid: number) => {
    if (!editable || recordDoctorBusy || !Number.isFinite(orderIdNum)) return
    setRecordDoctorBusy(true)
    try {
      const view = await usReportApi.updateRecordDoctor(orderIdNum, uid)
      setInstance(view)
      setContent(view.content)
      setReportImages(view.images ?? [])
    }
    catch (error) {
      if (error instanceof ApiError) messageApi.error(error.msg)
      else messageApi.error('记录医生保存失败')
    }
    finally {
      setRecordDoctorBusy(false)
    }
  }
  // the compare write-back seam (us-report-compare-redesign): the page is the
  // single content writer — 插入 appends (the onAppend newline-concat merge),
  // 替换 overwrites both prose fields behind a confirm naming the source report;
  // both schedule the autosave so the merged document persists (spec scenario)
  const handleCompareWriteBack = (mode: 'replace' | 'insert', pair: CompareWritePair, source: CompareWriteSource) => {
    if (!editable || !content || !pair) return
    if (mode === 'insert') {
      const merged = {
        ...content,
        findingsText: [content.findingsText, pair.findingsText].filter(Boolean).join('\n'),
        impression: [content.impression, pair.impression].filter(Boolean).join('\n'),
      }
      scheduleAutosave(merged)
      setContent(merged)
      return
    }
    const src = [source.accessionNo, source.examItemName].filter(Boolean).join(' · ')
    Modal.confirm({
      title: '替换自历史报告',
      content: `将用报告${src ? `（${src}）` : ''}的${bodyHeadings.finding}/${bodyHeadings.impression}覆盖当前内容。`,
      okText: '替换',
      cancelText: '取消',
      onOk: () => {
        const next = { ...content, findingsText: pair.findingsText ?? '', impression: pair.impression ?? '' }
        scheduleAutosave(next)
        setContent(next)
      },
    })
  }

  const [editorFontSize, setEditorFontSize] = useState(EDITOR_FONT_DEFAULT)
  // the mount read lands before the first editor paint in practice; a brief
  // flash at the 14 default is accepted (the spec's noted trade)
  useEffect(() => {
    let alive = true
    getUserPref(editorFontKey)
      .then((pref) => {
        if (!alive || pref.value == null) return
        const size = Number(pref.value)
        if (EDITOR_FONT_LADDER.includes(size)) setEditorFontSize(size)
      })
      .catch(() => undefined)
    return () => {
      alive = false
    }
  }, [])

  const stepEditorFont = (dir: 1 | -1) => {
    const index = EDITOR_FONT_LADDER.indexOf(editorFontSize)
    // at a bound (or below/above the ladder ends) the size holds with NO write;
    // the unstored default leaves onto the direction's adjacent rung
    const next = dir === 1
      ? (index < 0 ? EDITOR_FONT_LADDER[1] : EDITOR_FONT_LADDER[Math.min(index + 1, EDITOR_FONT_LADDER.length - 1)])
      : (index < 0 ? EDITOR_FONT_LADDER[0] : EDITOR_FONT_LADDER[Math.max(index - 1, 0)])
    if (next === editorFontSize) return
    setEditorFontSize(next)
    putUserPref(editorFontKey, String(next)).catch(() => undefined)
  }

  // both captions carry the SAME shared-size stepper pair (one preference, two editors)
  const fontStepper = (
    <span className="fstep" role="group" aria-label="编辑字号">
      <button type="button" className="fstep-btn" aria-label="编辑字号减小" title="编辑字号减小（随账号保存）" onClick={() => stepEditorFont(-1)}>A−</button>
      <span className="fstep-size">{editorFontSize}px</span>
      <button type="button" className="fstep-btn" aria-label="编辑字号增大" title="编辑字号增大（随账号保存）" onClick={() => stepEditorFont(1)}>A+</button>
    </span>
  )

  // the 修改信息 dialog opener — shared by the docked tile and the collapsed
  // bench's 更多操作 menu item
  const openSaveTemplate = () => {
    if (!content) return
    setSaveTemplateOpen(true)
    setPersonalFolders([])
    saveTemplateForm.setFieldsValue({
      name: '',
      upId: null,
      finding: content.findingsText ?? '',
      impression: content.impression ?? '',
    })
    usReportTemplateApi.listPersonalReportTemplates(workbench.modality)
      .then((nodes) => setPersonalFolders(nodes))
      .catch(() => setPersonalFolders([]))
  }

  const handleSaveTemplate = async () => {
    const values = await saveTemplateForm.validateFields()
    const sections: SavePersonalReportTemplateBody['sections'] =
      content?.sections?.length
        ? content.sections.map((section) => ({
            name: section.name,
            measures: section.measures?.map((measure) => ({
              code: measure.code ?? null,
              label: measure.label,
              unit: measure.unit ?? null,
              normal: measure.normal,
            })),
          }))
        : null
    try {
      await usReportTemplateApi.savePersonalReportTemplate({
        modality: workbench.modality,
        name: values.name.trim(),
        upId: values.upId ?? null,
        finding: values.finding ?? '',
        impression: values.impression ?? '',
        sections,
      })
      setSaveTemplateOpen(false)
      setTemplateScope('personal')
      setTemplateRefreshKey((key) => key + 1)
      messageApi.success('模板已保存')
    } catch (error) {
      if (error instanceof ApiError) messageApi.error(error.msg)
      else messageApi.error('模板保存失败')
    }
  }

  type PersonalFolderOption = {
    title: string
    value: number
    children?: PersonalFolderOption[]
  }
  const personalFolderOptions = (nodes: ReportTemplateNode[]): PersonalFolderOption[] =>
    nodes
      .filter((node) => node.flag === 0)
      .map((node) => ({
        title: node.name,
        value: node.id,
        children: node.children ? personalFolderOptions(node.children) : undefined,
      }))

  const openInfoEdit = () => {
    const snap = currentRow?.patientSnapshot
    editForm.setFieldsValue({
      name: snap?.name ?? '',
      gender: snap?.gender ?? undefined,
      age: snap?.age ?? '',
      patId: snap?.patId ?? '',
      cardNo: snap?.cardNo ?? '',
      admissionNumber: snap?.admissionNumber ?? '',
      bedNumber: snap?.bedNumber ?? '',
      applyDept: currentRow?.applyDept ?? '',
      applyDoctor: currentRow?.applyDoctor ?? '',
    })
    setEditOpen(true)
  }

  // the diagnosis queue body — ONE card-flow rail shared by the docked aside
  // and the narrow-viewport drawer (the EIS ContentLeft idiom: never a second,
  // simplified surface; 2026-12-16 user ruling)
  const railBody = (
    <>
      <div className="rail-head">
        {/* the 检查时间 condition (2026-12-04 user ask, registration compact
            order: the date cluster LEFT, the auto-refresh RIGHT — the
            anchor = exam time, today's full-day bounds by default) */}
        <span role="group" aria-label="日期导航" style={{ display: 'inline-flex', alignItems: 'center', gap: 5, minWidth: 0 }}>
          <Button size="small" aria-label="上一日" style={{ width: 24, height: 28, minWidth: 24, padding: 0, fontSize: 16 }} icon={<LeftOutlined />} onClick={() => shiftDate(-1)} />
          <DatePicker.RangePicker
            aria-label="检查时间条件"
            size="small"
            allowClear
            presets={rangePresets()}
            style={{ width: 280, minWidth: 0 }}
            value={examRange}
            onChange={(values) => setExamRange(values as [Dayjs, Dayjs] | null)}
          />
          <Button size="small" aria-label="下一日" style={{ width: 24, height: 28, minWidth: 24, padding: 0, fontSize: 16 }} icon={<RightOutlined />} onClick={() => shiftDate(1)} />
        </span>
        <AutoRefreshSwitch checked={autoRefresh} onChange={setAutoRefresh} />
      </div>
      <div className="rail-chips">
        {statusLabels.map((chip) => {
          const active = chipActive(chip)
          return (
            <span
              key={chip.label}
              role="button"
              aria-pressed={active}
              aria-label={`${chip.label} ${chipCount(chip)}`}
              data-status-hue={chip.hue}
              style={schipStyle(active, chip.hue)}
              onClick={() => toggleChip(chip)}
            >
              <span aria-hidden style={chipCheckStyle(active, chip.hue)}>
                {active && <CheckOutlined />}
              </span>
              {chip.label}
              <span aria-hidden style={{ fontFamily: 'monospace', fontSize: 13, paddingLeft: 1 }}>
                {chipCount(chip)}
              </span>
            </span>
          )
        })}
        <div className="rail-search">
          <QuickSearchInput value={railSearch} onChange={(e) => setRailSearch(e.target.value)} />
          <Select
            aria-label="检查室条件"
            allowClear
            placeholder="全部检查室"
            className="room-sel"
            value={roomId ?? undefined}
            onChange={(v) => setRoomId(v ?? null)}
            options={rooms.map((room) => ({ value: room.id, label: room.name }))}
          />
        </div>
      </div>
      <div className="rail-cards">
        {rows.map((row) => (
          <div key={row.orderId} data-ocard-cur={row.orderId === orderIdNum || undefined}>
            <QueueOrderCard
              row={row as unknown as Parameters<typeof QueueOrderCard>[0]['row']}
              genderItems={genderItems}
              nameFontSize={18}
              statusHue={statusHue}
              statusChip={reportStatusChip as unknown as Parameters<typeof QueueOrderCard>[0]['statusChip']}
              actions={
                row.orderId === orderIdNum && instance?.status === 'IN_DIAGNOSIS' ? (
                  // the lock mark (icon in the right action slot, no text —
                  // the tooltip carries the old band-chip wording)
                  <Tooltip title="我 · 锁定">
                    <span role="img" aria-label="我 · 锁定" style={{ display: 'inline-flex', flex: 'none', fontSize: 18, color: token.colorWarning }}>
                      <LockOutlined />
                    </span>
                  </Tooltip>
                ) : undefined
              }
              expanded={!!expandedItems[row.orderId]}
              onToggleItems={() => setExpandedItems((prev) => ({ ...prev, [row.orderId]: !prev[row.orderId] }))}
              onDoubleClick={() => openOrder(row)}
            />
          </div>
        ))}
        {!loading && rows.length === 0 && (
          <div style={{ padding: 16, color: token.colorTextTertiary, textAlign: 'center' }}>暂无诊断单</div>
        )}
      </div>
    </>
  )

  return (
    <div className="usrp">
      <style>{pageCss(token)}</style>
      <div className="workbench">
        {/* ── left: the diagnosis queue rail (2026-12-04 ruling: the report page
            DIFFERS from registration — the rail keeps the registration NARROW
            panel scale 400/480 always; no ≥1920 relaxation, so the status
            chips stay the 3+2 two-row wrap; the narrow viewport swaps this
            docked aside for the bench-top 队列 tile + drawer) ── */}
        {railDocked && (
          <aside
            className="wb-card"
            aria-label="诊断队列"
            style={{ flex: '1 0 30%', minWidth: RAIL_MIN_WIDTH, maxWidth: RAIL_MAX_WIDTH_DEFAULT, display: 'flex', flexDirection: 'column' }}
          >
            {railBody}
          </aside>
        )}

        {/* ── center: the bench ── */}
        <main className="bench wb-card">
          {enterError && (
            <div style={{ padding: '8px 12px', background: token.colorErrorBg, color: token.colorError, fontSize: 13, borderBottom: `1px solid ${token.colorErrorBg}` }}>
              {enterError.msg} — 退出诊断
            </div>
          )}
          <div className="bench-top" ref={benchTopRef}>
            {/* the queue opener docks beside the exit as its OWN shell-verb group
                (the 退出自成一组 ruling mirrored) */}
            {!railDocked && (
              <div className="tilegrp">
                <button className="tile" aria-label="打开诊断队列" onClick={() => setQueueDrawerOpen(true)}>
                  <MenuUnfoldOutlined />队列
                </button>
              </div>
            )}
            <div className="tilegrp">
              <button className="tile warn" aria-label="退出诊断" onClick={() => navigate(workbench.worklistRoute)}>
                <LeftOutlined />退出
              </button>
            </div>
            <div className="tilegrp">
              <button
                className={editable ? 'tile' : 'tile off'}
                aria-label="保存草稿"
                disabled={!editable}
                onClick={() => void saveDraftNow()}
              >
                <SaveOutlined />保存
              </button>
              {instance && (
                // the EXPLICIT signed recall (2026-12-08): the 修改 verb — the flip is
                // a deliberate action, never an enter side effect; it pairs with 完成
                // (the sign verb it reverses) inside the document-action group.
                // 2026-12-10 ruling: the tile stays PUT, dimmed (.off) while unsigned -
                // buttons must not appear and vanish around the operator; the tile
                // sits LEFT of 完成 (user ask 2026-12-10)
                <button
                  className={signed ? 'tile' : 'tile off'}
                  aria-label="修改报告"
                  disabled={!signed}
                  onClick={() => {
                    usReportApi.reopenReport(orderIdNum).then((view) => {
                      setInstance(view)
                      setContent(view.content)
                      setReportImages(view.images ?? [])
                      setRows((prev) => prev.map((row) => row.orderId === orderIdNum
                        ? { ...row, status: 'IN_DIAGNOSIS' } : row))
                      setStripOverride(null)
                      messageApi.success('报告已重开，进入诊断中')
                    }).catch((error) => {
                      if (error instanceof ApiError) messageApi.error(error.msg)
                      else messageApi.error('重开失败')
                    })
                  }}
                >
                  <FormOutlined />修改
                </button>
              )}
              <button
                className={instance?.status === 'IN_DIAGNOSIS' ? 'tile' : 'tile off'}
                aria-label="完成报告"
                disabled={instance?.status !== 'IN_DIAGNOSIS'}
                onClick={() => { void submitWithSketch() }}
              >
                <CheckOutlined />完成
              </button>
              <button
                className="tile"
                aria-label="预览"
                onClick={() => flushAutosave().finally(() => setPreviewOpen(true))}
              >
                <EyeOutlined />预览
              </button>
              <button
                className={signed || editable ? 'tile' : 'tile off'}
                aria-label="打印"
                disabled={!signed && !editable}
                onClick={() => { void printWithSketch() }}
              >
                <PrinterOutlined />打印
              </button>
              <button
                className={instance?.status === 'IN_DIAGNOSIS' ? 'tile danger' : 'tile danger off'}
                aria-label="放弃"
                disabled={instance?.status !== 'IN_DIAGNOSIS'}
                onClick={() => usReportApi.abandonReport(orderIdNum).then((view) => {
                  setInstance(view)
                  setContent(view.content)
                  setRows((prev) => prev.map((row) => row.orderId === orderIdNum
                    ? { ...row, status: view.status } : row))
                }).catch(() => undefined)}
              >
                <CloseOutlined />放弃
              </button>
            </div>
            {!tailCollapsed ? (
              <div className="tilegrp" data-tail-grp>
                <button className="tile" aria-label="申请信息" onClick={() => setApplyOpen(true)}>
                  <FileTextOutlined />申请信息
                </button>
                <button
                  className={criticalOn ? 'tile crit on' : 'tile crit'}
                  data-critical-status={criticalValue?.status ?? 'NONE'}
                  aria-label="危急上报"
                  title={criticalTitle}
                  onClick={() => setCriticalOpen(true)}
                >
                  <AlertOutlined />危急上报
                </button>
                {specialContent?.pathology && (
                  <button
                    className={pathologyButtonEnabled
                      ? (pathologyHasData ? 'tile' : 'tile path')
                      : 'tile off'}
                    aria-label={pathologyMode === 'edit' ? '病理信息' : '病理回填'}
                    disabled={!pathologyButtonEnabled}
                    onClick={() => setPathologyOpen(true)}
                  >
                    <ExperimentOutlined />{pathologyMode === 'edit' ? '病理信息' : '病理回填'}
                  </button>
                )}
                <button
                  className={editable ? 'tile' : 'tile off'}
                  aria-label="患者信息"
                  disabled={!editable}
                  title="患者信息（改后写回登记单）"
                  onClick={openInfoEdit}
                >
                  <EditOutlined />患者信息
                </button>
                <button
                  className={editable ? 'tile' : 'tile off'}
                  aria-label="另存模板"
                  disabled={!editable}
                  onClick={openSaveTemplate}
                >
                  <StarOutlined />另存模板
                </button>
              </div>
            ) : (
              // the wrapped/narrow bench (the EIS ≤1440 idiom, wrap-driven):
              // the low-freq tail rides a 更多操作 dropdown — the shell and
              // document verbs stay inline
              <div className="tilegrp" data-tail-grp>
                <Dropdown
                  menu={{
                    items: [
                      { key: 'apply', icon: <FileTextOutlined />, label: '申请信息' },
                      { key: 'crit', icon: <AlertOutlined />, label: <span style={criticalOn ? { color: token.colorError, fontWeight: 500 } : undefined}>危急上报</span> },
                      ...(specialContent?.pathology ? [{
                        key: 'pathology',
                        icon: <ExperimentOutlined />,
                        label: pathologyMode === 'edit' ? '病理信息' : '病理回填',
                        disabled: !pathologyButtonEnabled,
                      }] : []),
                      { key: 'edit', icon: <EditOutlined />, label: '患者信息', disabled: !editable },
                      { key: 'tpl', icon: <StarOutlined />, label: '另存模板', disabled: !editable },
                    ],
                    onClick: ({ key }) => {
                      if (key === 'crit') setCriticalOpen(true)
                      if (key === 'pathology') setPathologyOpen(true)
                      if (key === 'apply') setApplyOpen(true)
                      if (key === 'tpl') openSaveTemplate()
                      if (key === 'edit') openInfoEdit()
                    },
                  }}
                  trigger={['click']}
                >
                  <button className="tile" aria-label="更多操作">
                    <MoreOutlined />更多
                  </button>
                </Dropdown>
              </div>
            )}
            {savedAt && (
              <span className="autosave" aria-label="已自动保存">
                <span className="row1"><span className="dot" />自动保存</span>
                <span className="t">{savedAt.toLocaleTimeString('zh-CN', { hour12: false })}</span>
              </span>
            )}
          </div>

          <div className="bench-body">
            <div className="paper" data-locked={!editable || undefined}>
              {instance && content ? (
                <>
                  {/* the patient strip (the prototype's anatomy: the status chip
                      + watermark pin the strip's corners, four fixed field rows;
                      an absent value renders BLANK — never an em-dash filler) */}
                  <div className="pstrip">
                    <div className="paper-watermark">{workbench.modality}</div>
                    <span
                      className="paper-status"
                      data-status-hue={statusHue(instance.status as ReportOrderStatus) ?? undefined}
                      style={{ background: hueChipColors(statusHue(instance.status as ReportOrderStatus), token).background, color: hueChipColors(statusHue(instance.status as ReportOrderStatus), token).color }}
                    >
                      ● {chipIndex.get(instance.status as ReportOrderStatus)?.label ?? instance.status}
                    </span>
                    {currentRow && (
                      <>
                        <div className="pstrip-row lead">
                          <span className="pf"><span className="k">姓名</span><span className="v strong">{currentRow.patientSnapshot?.name ?? '无名氏'}</span></span>
                          <span className="pf"><span className="k">性别 · 年龄</span><span className="v">{[currentRow.patientSnapshot?.gender != null ? resolveDictLabel(genderItems, currentRow.patientSnapshot.gender) : '', currentRow.patientSnapshot?.age ?? ''].filter(Boolean).join(' · ')}</span></span>
                          <span className="pf"><span className="k">影像号</span><span className="v mono">{currentRow.patientSnapshot?.patId}</span></span>
                          <span className="pf"><span className="k">检查号</span><span className="v mono">{currentRow.accessionNo}</span></span>
                        </div>
                        <div className="pstrip-row">
                          <span className="pf"><span className="k">就诊卡号</span><span className="v mono">{currentRow.patientSnapshot?.cardNo}</span></span>
                          <span className="pf"><span className="k">住院号</span><span className="v mono">{currentRow.patientSnapshot?.admissionNumber}</span></span>
                          <span className="pf"><span className="k">床号</span><span className="v">{currentRow.patientSnapshot?.bedNumber}</span></span>
                          <span className="pf"><span className="k">{currentRow.deviceName ? '检查室 · 设备' : '检查室'}</span><span className="v">{[currentRow.roomName, currentRow.deviceName].filter(Boolean).join(' · ')}</span></span>
                          <span className="pf"><span className="k">申请科室</span><span className="v">{currentRow.applyDept}</span></span>
                          <span className="pf"><span className="k">申请医生</span><span className="v">{currentRow.applyDoctor}</span></span>
                        </div>
                        <div className="pstrip-row">
                          <span className="pf"><span className="k">临床诊断</span><span className="v">{currentRow.note}</span></span>
                        </div>
                        <div className="pstrip-row">
                          <span className="pf"><span className="k">检查项目</span><span className="v">{currentRow.examItems.map((item) => item.itemName).join('、')}</span></span>
                        </div>
                        {positiveInfections.length > 0 && (
                          <div className="pstrip-row" aria-label="感染筛查阳性">
                            <span className="pf">
                              <span className="k">感染筛查</span>
                              <span className="v">
                                {positiveInfections.map(([field, label]) => (
                                  <span key={field} className="infection-positive">{label} 阳性</span>
                                ))}
                              </span>
                            </span>
                          </div>
                        )}
                      </>
                    )}
                  </div>

                  {/* block: 报告贴图 (the paper strip IS the paste list — the side
                      panel owns only the staging pool; drag-reorder + hover unpin) */}
                  <div className="sec-cap">报告贴图</div>
                  <div className="pimgs" onDragOver={(event) => event.preventDefault()}>
                    {reportImages.map((image, index) => (
                      <div
                        key={image.id}
                        className="pimg"
                        data-image-id={image.id}
                        draggable={editable}
                        title={editable ? '拖动排序 · 单击放大' : '单击放大'}
                        onDragStart={() => setDragIndex(index)}
                        onDragEnd={() => setDragIndex(null)}
                        onDrop={() => reorderImages(index)}
                        onClick={() => setStripPreview({ open: true, index })}
                      >
                        <img src={image.url} alt={`贴图 ${image.numberNo}`} />
                        {image.lesionTag && (
                          <Popover
                            open={tagPickerImageId === image.id}
                            placement="rightTop"
                            trigger={[]}
                            content={bodyMap ? (
                              <LesionTagPickerContent
                                token={token}
                                tags={bodyMap.tags}
                                onPick={(tag) => {
                                  updateImageTag(image.id, tag)
                                  setTagPickerImageId(null)
                                }}
                              />
                            ) : null}
                          >
                            <button
                              type="button"
                              className="tagchip"
                              aria-label={`改选 ${image.lesionTag.tagName}`}
                              style={{
                                background: image.lesionTag.tagColor === 'BLUE' ? token.colorPrimary : image.lesionTag.tagColor === 'GREEN' ? token.colorSuccess : token.colorWarning,
                              }}
                              onClick={(event) => {
                                event.stopPropagation()
                                setTagPickerImageId(image.id)
                              }}
                            >
                              {image.lesionTag.tagName}
                            </button>
                          </Popover>
                        )}
                        <span className="no">{image.numberNo}</span>
                        {editable && (
                          <button
                            type="button"
                            className="unpin"
                            aria-label="取消贴图"
                            onClick={(event) => {
                              event.stopPropagation()
                              unpinImage(image)
                            }}
                          >
                            ×
                          </button>
                        )}
                      </div>
                    ))}
                    {!reportImages.length && (
                      <div className="pimgs-empty">暂无贴图</div>
                    )}
                  </div>
                  {/* the strip's big-image browser (the pasted list, numberNo order) */}
                  <Image.PreviewGroup
                    items={reportImages.map((image) => image.url)}
                    preview={{
                      visible: stripPreview.open,
                      current: stripPreview.index,
                      onVisibleChange: (open) => setStripPreview((prev) => ({ ...prev, open })),
                      onChange: (current) => setStripPreview((prev) => ({ ...prev, index: current })),
                    }}
                  />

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
                            <InputNumber
                              aria-label={measure.label}
                              disabled={!editable}
                              className={flagged ? 'm-num over' : 'm-num'}
                              style={{ flex: '1 1 0%', minWidth: 0 }}
                              suffix={<span style={{ color: token.colorTextTertiary, fontSize: 12 }}>{measure.unit}</span>}
                              value={measure.value === '' || measure.value == null ? null : Number(measure.value)}
                              onChange={(next) => setMeasureValue(sectionIndex, measureIndex, next == null ? '' : String(next))}
                            />
                          </div>
                        )
                      })}
                    </div>
                  ))}

                  {/* block: 影像学所见 */}
                  <div className="sec-cap">{bodyHeadings.finding}{fontStepper}</div>
                  <div className="op-box big">
                    <Input.TextArea
                      aria-label={bodyHeadings.finding}
                      readOnly={!editable}
                      autoSize={{ minRows: 8 }}
                      style={{ width: '100%', minHeight: 240, border: 'none', background: 'transparent', fontSize: editorFontSize, lineHeight: 1.9, outline: 'none', color: token.colorText, fontFamily: 'inherit' }}
                      value={content.findingsText}
                      onChange={(e) => setContent((prev) => {
                        if (!prev) return prev
                        const next = { ...prev, findingsText: e.target.value }
                        scheduleAutosave(next)
                        return next
                      })}
                    />
                  </div>

                  {/* stage D puts the sketch beside the diagnosis; no configured
                      base map keeps the shared full-width impression row. */}
                  {bodyMap ? (
                    <div className="dx-row">
                      <div className="dx-main">
                        <div className="sec-cap">{bodyHeadings.impression}{fontStepper}</div>
                        <div className="op-box">
                          <Input.TextArea
                            aria-label={bodyHeadings.impression}
                            readOnly={!editable}
                            autoSize={{ minRows: 7 }}
                            style={{ width: '100%', minHeight: 220, border: 'none', background: 'transparent', fontSize: editorFontSize, lineHeight: 1.9, outline: 'none', color: token.colorText, fontFamily: 'inherit' }}
                            value={content.impression}
                            onChange={(e) => setContent((prev) => {
                              if (!prev) return prev
                              const next = { ...prev, impression: e.target.value }
                              scheduleAutosave(next)
                              return next
                            })}
                          />
                        </div>
                      </div>
                      <SketchPanel baseUrl={bodyMap.imageUrl} images={reportImages} tags={bodyMap.tags} />
                    </div>
                  ) : (
                    <>
                      <div className="sec-cap">{bodyHeadings.impression}{fontStepper}</div>
                      <div className="op-box">
                        <Input.TextArea
                          aria-label={bodyHeadings.impression}
                          readOnly={!editable}
                          autoSize={{ minRows: 7 }}
                          style={{ width: '100%', minHeight: 220, border: 'none', background: 'transparent', fontSize: editorFontSize, lineHeight: 1.9, outline: 'none', color: token.colorText, fontFamily: 'inherit' }}
                          value={content.impression}
                          onChange={(e) => setContent((prev) => {
                            if (!prev) return prev
                            const next = { ...prev, impression: e.target.value }
                            scheduleAutosave(next)
                            return next
                          })}
                        />
                      </div>
                    </>
                  )}

                  {pathologyHasData && pathology && (
                    <div className="sec-cap">病理</div>
                  )}
                  {pathologyHasData && pathology && (
                    <div className="patho-line">
                      {pathology.biopsySite && <span><span className="k">活检部位</span>{pathology.biopsySite}</span>}
                      {pathology.pathologyNo && <span><span className="k">病理号</span>{pathology.pathologyNo}</span>}
                      {pathology.hp && <span><span className="k">HP</span>{pathology.hp === 'NEGATIVE' ? '阴性' : pathology.hp === 'POSITIVE' ? '阳性' : '未做'}</span>}
                      {pathologyChip && <span className="patho-chip">{pathologyChip}</span>}
                    </div>
                  )}
                  {pathologyHasResult && pathology && (
                    <div className="patho-prose">
                      {pathology.pathoFinding && <div className="op-box" style={{ minHeight: 52 }}><span className="k" style={{ display: 'block' }}>病理所见</span>{pathology.pathoFinding}</div>}
                      {pathology.pathoImpression && <div className="op-box" style={{ minHeight: 52, marginTop: 8 }}><span className="k" style={{ display: 'block' }}>病理诊断</span>{pathology.pathoImpression}</div>}
                    </div>
                  )}
                  {/* the signature strip */}
                  <div className="sign-strip">
                    <span className="sig-slot">
                      <span className="k">记录医生</span>
                      <Select<number>
                        aria-label="记录医生"
                        className="mini-select"
                        size="small"
                        showSearch
                        optionFilterProp="label"
                        value={recordDoctorValue}
                        loading={recordDoctorBusy}
                        disabled={!editable || recordDoctorBusy}
                        placeholder="未选择"
                        options={doctorOptions.map((option) => ({
                          value: option.uid,
                          label: option.name,
                        }))}
                        onChange={(uid: number) => { void applyRecordDoctor(uid) }}
                      />
                    </span>
                    {specialContent && (
                      <span className="sig-slot">
                        <span className="k">镜号</span>
                        <ScopeDevicePicker
                          devices={scopeDeviceValue != null && !scopeDevices.some((device) => device.id === scopeDeviceValue)
                            ? [
                                ...scopeDevices,
                                {
                                  id: scopeDeviceValue,
                                  label: instance?.scopeDeviceText || currentRow?.deviceName || '',
                                },
                              ]
                            : scopeDevices}
                          value={scopeDeviceValue}
                          disabled={!editable || scopeDeviceBusy}
                          onChange={(deviceId) => void applyScopeDevice(deviceId)}
                        />
                      </span>
                    )}
                    <span className="sig-slot">
                      <span className="k">诊断医生</span>
                      <span className="echo-txt">{signed ? (instance?.signedByName || '—') : (profile?.name || '当前医生')}</span>
                    </span>
                    <span className="sig-slot">
                      <span className="k">诊断时间</span>
                      <span className="echo-txt">{signed ? (instance?.signedAt || '—') : '未签署'}</span>
                    </span>
                    {pathology?.backfillBy && pathology?.backfillAt && (
                      <span className="sig-slot">
                        <span className="k">病理回填</span>
                        <span className="echo-txt">{pathology.backfillBy} · {pathology.backfillAt}</span>
                      </span>
                    )}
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
            <TemplatePanel
              scope={templateScope}
              onScopeChange={setTemplateScope}
              refreshKey={templateRefreshKey}
              anchorKeys={templateAnchorKeys}
              readOnly={!editable}
              onApply={(next) => setContent(next)}
              onAppend={(next) => setContent((prev) => prev
                ? {
                    // the append merge (user ruling 2026-12-07): the template's
                    // skeleton/prose CONCAT onto the current document
                    version: prev.version,
                    sections: [...prev.sections, ...next.sections],
                    findingsText: [prev.findingsText, next.findingsText].filter(Boolean).join('\n'),
                    impression: [prev.impression, next.impression].filter(Boolean).join('\n'),
                  }
                : next)}
            />
          </div>
          <div className="side-block img">
            <ImagePanel
              captures={captures}
              pastedIds={pastedCaptureIds}
              readOnly={!editable}
              onPaste={pasteImage}
              onUnpaste={(captureFileId) => {
                // the browser's 取消贴图 (user ruling 2026-12-30): the staging
                // file rides at most one pasted image — unpin by that image
                const image = reportImages.find((item) => item.captureFileId === captureFileId)
                if (image) unpinImage(image)
              }}
              onDelete={deletePoolFile}
              onVideoOpen={minimizeCaptureForVideo}
              onVideoClose={restoreCaptureAfterVideo}
              pendingVideos={pendingUploads.map((item, index) => ({
                ...item,
                id: -1 - index,
                url: item.url ?? createBlobUrl(item.blob),
              }))}
              onRetryPending={retryPendingVideo}
              retryingPendingIds={retryingPendingIds}
              tagPicker={bodyMap && specialContent ? { tags: bodyMap.tags, onPick: (captureFileId, tag) => pasteImage(captureFileId, tag ? { tagName: tag.tagName, tagColor: tag.tagColor, coordX: tag.coordX, coordY: tag.coordY } : null) } : undefined}
              tagsByCaptureId={bodyMap ? Object.fromEntries(reportImages.map((image) => [String(image.captureFileId), image.lesionTag ?? null])) as Record<number, LesionTagSnapshot | null> : undefined}
              tabBarExtra={(
                <Button
                  type={captureMinimized ? 'default' : 'primary'}
                  size="small"
                  aria-label={captureMinimized ? '影像采集 · 已最小化' : '采集影像'}
                  icon={<CameraOutlined />}
                  onClick={() => {
                    if (captureOpen) {
                      setCaptureOpen(false)
                      setCaptureMinimized(true)
                    } else {
                      setCaptureOpen(true)
                      setCaptureMinimized(false)
                    }
                  }}
                >
                  {captureMinimized ? '已最小化' : '采集'}
                </Button>
              )}
            />
          </div>
        </aside>

        {/* ── far right: the icon rail (RCP side-list 同构) ── */}
        <HistorySideRail
          patientUid={currentRow?.patientUid}
          patientName={currentRow?.patientSnapshot?.name ?? undefined}
          orderId={orderIdNum}
          refreshTrigger={`${instance?.status ?? ''}:${savedAt?.getTime() ?? 0}:${reportImages.length}`}
          compareCurrent={currentRow && content
            ? {
                accessionNo: currentRow.accessionNo,
                examItemName: currentRow.examItems.map((item) => item.itemName).join('、'),
                patientName: currentRow.patientSnapshot?.name ?? null,
                gender: currentRow.patientSnapshot?.gender ?? null,
                signedAt: instance?.signedAt ?? null,
                signedByName: instance?.signedByName ?? null,
                content,
                images: reportImages,
              }
            : null}
          editable={editable}
          onWriteBack={handleCompareWriteBack}
          className="side-list wb-card"
        />

        {/* the narrow-viewport queue drawer: getContainer=false renders inline
            under .usrp so the page-scoped rail CSS keeps applying */}
        {!railDocked && (
          <Drawer
            title="诊断队列"
            placement="left"
            width={540}
            open={queueDrawerOpen}
            onClose={() => setQueueDrawerOpen(false)}
            getContainer={false}
            styles={{ body: { padding: 0, display: 'flex', flexDirection: 'column' } }}
          >
            {railBody}
          </Drawer>
        )}

        {specialContent?.pathology && (
          <PathologyDialog
            open={pathologyOpen}
            mode={pathologyMode}
            pathology={pathology}
            biopsyOptions={bodyMap?.tags.map((tag) => tag.tagName) ?? []}
            screenOptions={pathologyScreenOptions}
            hpOptions={pathologyHpOptions}
            saving={pathologySaving}
            onClose={() => setPathologyOpen(false)}
            onSave={(values) => void savePathologyRecord(values)}
          />
        )}

        {/* One header face for the workbench fact-sheet/edit/save dialogs:
            title + X share the row, with the same margins and type scale. */}
        <style>{`
          .us-apply-modal .ant-modal-header,
          .us-save-template-modal .ant-modal-header,
          .us-edit-info-modal .ant-modal-header,
          .us-pathology-modal .ant-modal-header {
            min-width: 0;
            display: flex;
            align-items: center;
            margin-bottom: 0;
            padding: 4px 0 4px 8px;
            background: transparent;
            border-bottom: none;
          }
          .us-apply-modal .ant-modal-title,
          .us-save-template-modal .ant-modal-title,
          .us-edit-info-modal .ant-modal-title,
          .us-pathology-modal .ant-modal-title {
            flex: 1 1 auto;
            min-width: 0;
            display: flex;
            align-items: center;
            gap: 12px;
            overflow: hidden;
            white-space: nowrap;
            text-overflow: ellipsis;
            font-size: 16px;
            line-height: 1.25;
            font-weight: 650;
          }
          .us-apply-modal .ant-modal-close,
          .us-save-template-modal .ant-modal-close,
          .us-edit-info-modal .ant-modal-close,
          .us-pathology-modal .ant-modal-close {
            position: static;
            width: 28px;
            height: 28px;
            margin: 4px 6px 4px 8px;
          }
          /* the header/body divider (user ruling 2026-12-30): the family bodies
             carry the hairline the 申请单 body already has */
          .us-save-template-modal .ant-modal-body,
          .us-edit-info-modal .ant-modal-body,
          .us-critical-value-modal .ant-modal-body,
          .us-pathology-modal .ant-modal-body {
            border-top: 1px solid ${token.colorBorderSecondary};
          }
        `}</style>
        <style>{`
          .us-save-template-modal .ant-modal-content,
          .us-pathology-modal .ant-modal-content {
            display: grid;
            grid-template-columns: minmax(0, 1fr) auto;
            grid-template-areas:
              "header close"
              "body body"
              "footer footer";
            align-items: center;
            padding: 6px;
          }
          .us-save-template-modal .ant-modal-header,
          .us-pathology-modal .ant-modal-header {
            grid-area: header;
            min-width: 0;
            display: flex;
            align-items: center;
            margin-bottom: 0;
            padding: 4px 0 4px 8px;
            background: transparent;
            border-bottom: none;
          }
          .us-save-template-modal .ant-modal-title,
          .us-pathology-modal .ant-modal-title {
            flex: 1 1 auto;
            min-width: 0;
            overflow: hidden;
            white-space: nowrap;
            text-overflow: ellipsis;
            font-size: 16px;
            line-height: 1.25;
          }
          .us-save-template-modal .ant-modal-close,
          .us-pathology-modal .ant-modal-close {
            grid-area: close;
            position: static;
            width: 28px;
            height: 28px;
            margin: 4px 6px 4px 8px;
          }
          .us-save-template-modal .ant-modal-body,
          .us-pathology-modal .ant-modal-body {
            grid-area: body;
            min-width: 0;
            padding: 8px 6px 6px;
          }
          .us-save-template-modal .ant-modal-footer,
          .us-pathology-modal .ant-modal-footer {
            grid-area: footer;
            margin-top: 0;
            padding: 0 6px 6px;
          }
          /* The writing prose can be long; the wrappers scroll so the save
             dialog never grows into another report page. */
          .us-save-template-modal .save-template-finding .ant-form-item-control-input-content,
          .us-save-template-modal .save-template-impression .ant-form-item-control-input-content {
            overflow-y: auto;
            overscroll-behavior: contain;
          }
          .us-save-template-modal .save-template-finding .ant-form-item-control-input-content {
            max-height: 180px;
          }
          .us-save-template-modal .save-template-impression .ant-form-item-control-input-content {
            max-height: 120px;
          }
        `}</style>
        <Modal
          className="us-save-template-modal"
          title="存为模板"
          width={720}
          open={saveTemplateOpen}
          onCancel={() => setSaveTemplateOpen(false)}
          onOk={handleSaveTemplate}
          okText="保存"
          cancelText="取消"
          destroyOnHidden
        >
          <Form form={saveTemplateForm} layout="vertical">
            <Form.Item label="名称" name="name" rules={[{ required: true, message: '请输入模板名称' }]}>
              <Input aria-label="模板名称" placeholder="请输入模板名称" />
            </Form.Item>
            <Form.Item label="上级目录" name="upId">
              <TreeSelect
                allowClear
                placeholder="个人根目录"
                treeData={personalFolderOptions(personalFolders)}
                treeDefaultExpandAll
              />
            </Form.Item>
            <Form.Item className="save-template-finding" label={bodyHeadings.finding} name="finding">
              <Input.TextArea aria-label={`保存${bodyHeadings.finding}`} autoSize={{ minRows: 4 }} />
            </Form.Item>
            <Form.Item className="save-template-impression" label={bodyHeadings.impression} name="impression">
              <Input.TextArea aria-label={`保存${bodyHeadings.impression}`} autoSize={{ minRows: 3 }} />
            </Form.Item>
          </Form>
        </Modal>
        <CriticalValueDialog
          open={criticalOpen}
          orderId={orderIdNum}
          value={criticalValue}
          onClose={() => setCriticalOpen(false)}
          onSaved={(view) => {
            setInstance(view)
            setContent(view.content)
            setReportImages(view.images ?? [])
          }}
        />
        {contextHolder}
        {/* the RCP-form preview dialog (2026-12-09): onPrinted patches the
            status chip in place - the POST response carries the post-action
            status, no enterReport re-lock roundtrip */}
        <ApplyOrderModal
          row={(applyOpen ? currentRow : null) as Parameters<typeof ApplyOrderModal>[0]['row']}
          genderItems={genderItems}
          onClose={() => setApplyOpen(false)}
        />
        <PrintPreviewDialog
          orderId={orderIdNum}
          open={previewOpen}
          onClose={() => setPreviewOpen(false)}
          onPrinted={(status) => {
            setInstance((prev) => (prev ? { ...prev, status: status as ReportStatus } : prev))
            setRows((prev) => prev.map((row) => row.orderId === orderIdNum
              ? { ...row, status: status as ReportOrderStatus } : row))
          }}
        />
        {/* the 修改信息 dialog (the EIS ModifyInfoDialog shape): the snapshot patch +
            the ext fields ride ONE amend call (the machine accepts the diagnosis
            stage since 2026-12-08); 临床诊断 is source data, not an editable field */}
        <style>{`
          .us-edit-info-modal .ant-modal-content {
            display: grid;
            grid-template-columns: minmax(0, 1fr) auto;
            grid-template-areas:
              "header close"
              "body body"
              "footer footer";
            align-items: center;
            padding: 6px;
          }
          .us-edit-info-modal .ant-modal-header {
            grid-area: header;
            min-width: 0;
            display: flex;
            align-items: center;
            margin-bottom: 0;
            padding: 4px 0 4px 8px;
            background: transparent;
            border-bottom: none;
          }
          .us-edit-info-modal .ant-modal-title {
            flex: 1 1 auto;
            min-width: 0;
            overflow: hidden;
            white-space: nowrap;
            text-overflow: ellipsis;
            font-size: 16px;
            line-height: 1.25;
          }
          .us-edit-info-modal .ant-modal-close {
            grid-area: close;
            position: static;
            width: 28px;
            height: 28px;
            margin: 4px 6px 4px 8px;
          }
          .us-edit-info-modal .ant-modal-body {
            grid-area: body;
            min-width: 0;
            padding: 8px 6px 6px;
          }
          .us-edit-info-modal .ant-modal-footer {
            grid-area: footer;
            margin-top: 0;
            padding: 0 6px 6px;
          }
        `}</style>
        <Modal
          className="us-edit-info-modal"
          title="修改信息"
          open={editOpen}
          onCancel={() => setEditOpen(false)}
          onOk={async () => {
            if (!currentRow) return
            const values = await editForm.validateFields()
            try {
              const updated = await usOrdersApi.amendOrder(orderIdNum, {
                examItems: currentRow.examItems,
                roomId: currentRow.roomId as number,
                bookingTime: currentRow.bookingTime,
                emgFlag: currentRow.emgFlag ?? 0,
                ext: workbench.extension.amendExtension(currentRow, values),
                patientSnapshot: {
                  name: (values.name ?? '').trim() || null,
                  gender: values.gender ?? null,
                  age: (values.age ?? '').trim() || null,
                  patId: (values.patId ?? '').trim() || null,
                  cardNo: (values.cardNo ?? '').trim() || null,
                  admissionNumber: (values.admissionNumber ?? '').trim() || null,
                  bedNumber: (values.bedNumber ?? '').trim() || null,
                },
              })
              setRows((prev) => prev.map((row) => row.orderId === orderIdNum ? updated : row))
              setStripOverride(updated)
              setEditOpen(false)
              messageApi.success('信息已修改，写回登记单')
            } catch (error) {
              if (error instanceof ApiError) messageApi.error(error.msg)
              else messageApi.error('保存失败')
            }
          }}
          okText="保存"
          cancelText="取消"
          width={560}
        >
          <Form form={editForm} layout="vertical" style={{ display: 'grid', gridTemplateColumns: '1fr 1fr', columnGap: 12, rowGap: 0 }}>
            <Form.Item name="name" label="姓名"><Input /></Form.Item>
            <Form.Item name="gender" label="性别">
              <Select allowClear options={genderItems.map((item) => ({ value: item.code, label: item.value }))} />
            </Form.Item>
            <Form.Item name="age" label="年龄"><Input /></Form.Item>
            <Form.Item name="patId" label="影像号"><Input /></Form.Item>
            <Form.Item name="cardNo" label="门诊号"><Input /></Form.Item>
            <Form.Item name="admissionNumber" label="住院号"><Input /></Form.Item>
            <Form.Item name="bedNumber" label="床位号"><Input /></Form.Item>
            <Form.Item name="applyDept" label="申请科室"><Input /></Form.Item>
            <Form.Item name="applyDoctor" label="申请医生"><Input /></Form.Item>
          </Form>
        </Modal>

        {/* the capture float window (the minimized state lives on the side
            采集 button — the hanging chip retired, 2026-12-08 ruling) */}
        {captureOpen && (
          <CaptureFloatWindow
            orderId={orderIdNum}
            onClose={() => { setCaptureOpen(false); setCaptureMinimized(true) }}
            getMediaStream={captureTestStream}
            onCaptured={refreshCaptures}
            onVideoUpload={uploadVideoWithRetry}
          />
        )}
      </div>
    </div>
  )
}

