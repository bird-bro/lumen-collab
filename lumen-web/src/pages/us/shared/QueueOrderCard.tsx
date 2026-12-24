import dayjs from 'dayjs'
import { BarcodeOutlined, ClockCircleOutlined, DownOutlined, EnvironmentOutlined, UpOutlined } from '@ant-design/icons'
import { RiBodyScanLine } from '@remixicon/react'
import { Button, Tooltip, theme } from 'antd'
import type { ReactNode } from 'react'
import type { UsOrderStatus, UsOrderView } from '@/api/us-orders'
import type { DictItem } from '@/api/types'
import { sourceTagHues } from '@/theme'
import { resolveDictLabel } from '@/utils/dict-items'

/**
 * The shared queue-order card (us-report-workflow-web task 1.2 — the us-ocard
 * anatomy lifted from the registration compact rail VERBATIM; the byte baseline
 * `src/test/us-rail-card-baseline.test.tsx` is the equivalence gate). The
 * dict-driven surface slots swap per host page:
 * - `statusHue` / `statusChip` — the host's status catalog (registration rides
 *   dict 1031, the diagnosis page rides 1032)
 * - `actions` — the host's row actions node (修改/取消 vs 呼叫)
 * The stripe/hairline/ids-row/time-band anatomy and the emergency placements
 * ride INSIDE — the hosts never re-derive them.
 */
export interface QueueOrderCardProps {
  row: UsOrderView
  /** the host page's gender catalog items (the 1004 seam) */
  genderItems: DictItem[]
  statusHue: (status: UsOrderStatus) => string | null
  statusChip: (row: UsOrderView) => ReactNode
  /** the host's row-actions node (already rendered with the host's callbacks) */
  actions: ReactNode
  /** the band's right-cluster badge BEFORE the status chip (我·锁定 — the
   * entered order's card carries it; the registration pass passes none) */
  bandChip?: ReactNode
  /** the name span's px size (default 20; the registration list rides 18) */
  nameFontSize?: number
  /** the multi-item chevron state for THIS row (the page owns the keyed map) */
  expanded: boolean
  /** Overrides the time row's semantic label (the history drawer uses 诊断时间). */
  timeLabel?: string
  /** Overrides the time row's display precision (the compare drawers retain seconds). */
  timeFormat?: string
  /** Compare cards hide patient identity: the doctor already knows the compare context. */
  showIdentity?: boolean
  /** A leading control pinned to the card's top-left (compare rows carry the checkbox). */
  leadingChip?: ReactNode
  /** An optional second time band; the compare drawers show 诊断时间 + 检查时间. */
  secondaryTimeLabel?: string
  secondaryTime?: string | null
  onToggleItems: () => void
  /** the host's card-switch verb (the report workbench opens that order's
   * report; registration passes none) */
  onDoubleClick?: () => void
}

const ellipsis: React.CSSProperties = { overflow: 'hidden', textOverflow: 'ellipsis', whiteSpace: 'nowrap' }

const rowItemsText = (row: UsOrderView) => (row.examItems ?? []).map((item) => item.itemName).join('、')

const rowPregnancy = (row: UsOrderView) =>
  row.pregnancyStatus
    ? `${row.pregnancyStatus}${row.gestationalWeeks ? `${row.gestationalWeeks}周` : ''}`
    : null

const formatStamp = (value?: string | number | null, fmt = 'HH:mm') => {
  if (value == null || value === '') return ''
  const d = dayjs(value)
  return d.isValid() ? d.format(fmt) : ''
}

const sourceTag = (source: string | null | undefined, size: number | undefined, errorToken: string, tertiary: string): ReactNode => {
  if (!source) return null
  const hue = { ...sourceTagHues, 急诊: errorToken }[source]
  if (!hue) return <span style={{ color: tertiary }}>{source}</span>
  return (
    <span
      style={{
        display: 'inline-flex', alignItems: 'center', justifyContent: 'center',
        flex: 'none', minWidth: 48, height: 24, padding: '0 8px',
        lineHeight: '24px', ...(size ? { fontSize: size } : {}),
        color: hue, border: `1px solid ${hue}`, borderRadius: 4,
      }}
    >
      {source}
    </span>
  )
}

export function QueueOrderCard({ row, genderItems, statusHue, statusChip, actions, bandChip, nameFontSize, expanded, timeLabel, timeFormat, showIdentity = true, leadingChip, secondaryTimeLabel, secondaryTime, onToggleItems, onDoubleClick }: QueueOrderCardProps) {
  const { token } = theme.useToken()
  const line = token.colorBorderSecondary
  const snap = row.patientSnapshot
  const genderAge = [
    snap?.gender != null ? resolveDictLabel(genderItems, snap.gender) : '',
    snap?.age ?? '',
  ].filter(Boolean).join(' · ')
  const cancelled = row.status === 'CANCELLED'
  const prereg = row.registrationType === 'PRE_REGISTERED' && dayjs(row.bookingTime).isAfter(dayjs(), 'day')
  const stripeHue = ({ blue: token.colorPrimary, green: token.colorSuccess, amber: token.colorWarning, red: token.colorError } as Record<string, string>)[statusHue(row.status) ?? ''] ?? 'transparent'
  const stripe = cancelled
    ? `repeating-linear-gradient(45deg, ${token.colorTextQuaternary} 0 3px, transparent 3px 6px)`
    : prereg
      ? `repeating-linear-gradient(180deg, ${token.colorTextQuaternary} 0 6px, transparent 6px 10px)`
      : stripeHue
  const timeIsBooking = row.bookingTime != null && row.bookingTime !== ''
  return (
    <div
      className="us-ocard"
      data-stripe={cancelled ? 'hatch' : statusHue(row.status) ?? 'none'}
      style={{
        position: 'relative', overflow: 'hidden',
        flexShrink: 0,
        border: `1px solid ${!cancelled && row.emgFlag === 1 ? token.colorError : line}`,
        // the stripe rides flush at the card edge — the left border segment drops
        // under a visible stripe (no hairline between stripe and outside)
        borderLeft: stripe === 'transparent' ? undefined : 'none',
        borderRadius: 8, background: token.colorBgContainer,
        padding: '9px 12px 11px 14px',
        opacity: cancelled ? 0.55 : undefined,
      }}
      onDoubleClick={onDoubleClick}
    >
      <span aria-hidden data-stripe style={{ position: 'absolute', left: 0, top: 0, bottom: 0, width: 4, background: stripe }} />
      <div style={{ display: 'flex', alignItems: 'center', gap: 6 }}>
        {leadingChip && (
          <span style={{ display: 'inline-flex', flex: 'none' }}>{leadingChip}</span>
        )}
        <span style={{ display: 'flex', alignItems: 'center', gap: 5, minWidth: 0 }}>
          {showIdentity && (
            <span style={{ fontSize: nameFontSize ?? 20, fontWeight: 500, ...ellipsis }} title={row.patientSnapshot?.name ?? '无名氏'}>
              {row.patientSnapshot?.name ?? '无名氏'}
            </span>
          )}
          {showIdentity && genderAge && <span style={{ flex: 'none', marginLeft: 8, fontSize: 16, fontWeight: 500, color: token.colorText, whiteSpace: 'nowrap' }}>{genderAge}</span>}
          {!showIdentity && (
            <span style={{ fontSize: 16, fontWeight: 600, color: token.colorText, ...ellipsis }} title={rowItemsText(row) || undefined}>
              {rowItemsText(row) || '未命名检查'}
            </span>
          )}
          {bandChip}
          {rowPregnancy(row) && <span style={{ flex: 'none', fontSize: 16, color: token.colorInfo }}> · {rowPregnancy(row)}</span>}
        </span>
        <span style={{ display: 'flex', alignItems: 'center', gap: 4, marginLeft: 'auto', flex: 'none' }}>
          {actions}
        </span>
      </div>
      <div style={{ height: 1, background: line, marginTop: 7 }} />
      {showIdentity && (
        <div style={{ marginTop: 7, display: 'flex', alignItems: 'flex-start', gap: 2 }}>
          <div
            style={{
              flex: 1, minWidth: 0, fontSize: 14, color: token.colorTextSecondary, lineHeight: 1.5,
              ...(expanded ? {} : {
                display: '-webkit-box', WebkitBoxOrient: 'vertical', WebkitLineClamp: 1,
                overflow: 'hidden',
              }),
            }}
          >
            {rowItemsText(row) || ''}
          </div>
          {row.examItems.length > 1 && (
            <Tooltip title={expanded ? '收起项目' : '展开项目'}>
              <Button
                type="text"
                size="small"
                aria-label={expanded ? '收起项目' : '展开项目'}
                aria-expanded={!!expanded}
                icon={expanded
                  ? <UpOutlined style={{ fontSize: 11, color: token.colorTextTertiary }} />
                  : <DownOutlined style={{ fontSize: 11, color: token.colorTextTertiary }} />}
                onClick={onToggleItems}
                onDoubleClick={(event) => event.stopPropagation()}
                style={{ flex: 'none', width: 22, height: 22, minWidth: 22, padding: 0 }}
              />
            </Tooltip>
          )}
        </div>
      )}
      <div style={{ fontSize: 16, color: token.colorTextTertiary, marginTop: 6, display: 'flex', alignItems: 'center', gap: 10, fontFamily: 'monospace' }}>
        {sourceTag(snap?.patientSource, 16, token.colorError, token.colorTextTertiary)}
        {snap?.patId ? (
          <span style={{ display: 'inline-flex', alignItems: 'center', gap: 4 }}>
            <RiBodyScanLine size={14} />
            {snap.patId}
          </span>
        ) : null}
        <span style={{ display: 'inline-flex', alignItems: 'center', gap: 4 }}>
          <BarcodeOutlined style={{ fontSize: 14 }} />
          {row.accessionNo}
        </span>
        {row.emgFlag === 1 && (
          <span style={{ marginLeft: 'auto', flex: 'none', fontSize: 16, fontWeight: 500, color: token.colorError, whiteSpace: 'nowrap' }}>急</span>
        )}
      </div>
      {secondaryTimeLabel != null && (
        <div style={{ fontSize: 16, color: token.colorText, marginTop: 6, display: 'flex', alignItems: 'center', gap: 6 }}>
          <span
            role="img"
            aria-label={secondaryTimeLabel}
            style={{ display: 'inline-flex', alignItems: 'center', flex: 'none', gap: 4, color: token.colorTextTertiary }}
          >
            <ClockCircleOutlined style={{ fontSize: 16 }} />
            <span>{secondaryTimeLabel}</span>
          </span>
          <span style={{ fontFamily: 'monospace', flex: 'none' }}>
            {formatStamp(secondaryTime, timeFormat ?? 'YYYY-MM-DD HH:mm')}
          </span>
        </div>
      )}
      <div style={{ fontSize: 16, color: token.colorText, marginTop: 7, display: 'flex', alignItems: 'center', gap: 6 }}>
        <span
          role="img"
          aria-label={timeLabel ?? '检查时间'}
          style={{ display: 'inline-flex', alignItems: 'center', flex: 'none', gap: 4, color: token.colorTextTertiary }}
        >
          <ClockCircleOutlined style={{ fontSize: 16 }} />
          {timeLabel != null && <span>{timeLabel}</span>}
        </span>
        <span style={{ fontFamily: 'monospace', flex: 'none' }}>
          {formatStamp(timeIsBooking ? row.bookingTime : row.createTime, timeFormat ?? 'YYYY-MM-DD HH:mm')}
        </span>
        {row.roomName && (
          <span style={{ display: 'inline-flex', alignItems: 'center', gap: 4, minWidth: 0 }}>
            <EnvironmentOutlined style={{ fontSize: 14, color: token.colorTextTertiary, flex: 'none' }} />
            <span style={{ ...ellipsis }} title={row.roomName}>{row.roomName}</span>
          </span>
        )}
        <span style={{ marginLeft: 'auto', display: 'flex', alignItems: 'center', gap: 4, flex: 'none' }}>
          {statusChip(row)}
        </span>
      </div>
    </div>
  )
}
