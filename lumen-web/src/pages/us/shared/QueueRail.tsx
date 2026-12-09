import { SearchOutlined } from '@ant-design/icons'
import { Input, Switch, theme } from 'antd'
import type { ChangeEventHandler, ReactNode } from 'react'

/**
 * The queue-rail shared primitives (us-report-workflow-web task 1.2 — lifted
 * from the registration compact rail VERBATIM; the byte baseline
 * `src/test/us-rail-card-baseline.test.tsx` pins the shell's aria anchors).
 * The two-state head (compact datenav vs wide query zone) stays page-side —
 * the hosts differ there; these three pieces are identical on every host.
 */

/** The rail width scale (us-rail-chip-bounded-width): FLOOR = 3 chips/row × 2
 *  rows, CEILING on ≥1920px viewports = six chips one line, narrower viewports
 *  keep the legacy 480 cap. The report workbench consumes the same token. */
export const RAIL_MIN_WIDTH = 400
export const RAIL_MAX_WIDTH_WIDE = 780
export const RAIL_MAX_WIDTH_DEFAULT = 480
export const RAIL_WIDE_MEDIA_QUERY = '(min-width: 1920px)'

/** The quick-search box (aria-label 快速查询 — the OR seam for 姓名/检查号/影像号). */
export function QuickSearchInput({ value, onChange, style }: {
  value: string
  onChange: ChangeEventHandler<HTMLInputElement>
  style?: React.CSSProperties
}) {
  const { token } = theme.useToken()
  return (
    <Input
      aria-label="快速查询"
      style={{ flex: '1 1 100%', ...style }}
      placeholder="姓名 / 检查号 / 影像号"
      prefix={<SearchOutlined style={{ color: token.colorTextTertiary, fontSize: 12 }} />}
      allowClear
      value={value}
      onChange={onChange}
    />
  )
}

/** The 自动刷新 cluster (label + the id-bearing switch — the polling seam). */
export function AutoRefreshSwitch({ checked, onChange, style }: {
  checked: boolean
  onChange: (checked: boolean) => void
  style?: React.CSSProperties
}) {
  const { token } = theme.useToken()
  return (
    <span style={{ display: 'inline-flex', alignItems: 'center', gap: 5, color: token.colorTextTertiary, marginLeft: 'auto', fontSize: 16, flex: 'none', whiteSpace: 'nowrap', ...style }}>
      自动刷新
      <Switch id="us-autorefresh" aria-label="自动刷新" size="small" checked={checked} onChange={onChange} />
    </span>
  )
}

/** The card list container (the hover fill + the empty state — the viewport-lock
 *  chain's list side). `emptyText` varies per host (暂无登记单 / 暂无诊断单). */
export function CardListContainer({ children, emptyText, loading, count }: {
  children: ReactNode
  emptyText: string
  loading: boolean
  count: number
}) {
  const { token } = theme.useToken()
  return (
    <div style={{ flex: 1, overflowY: 'auto', minHeight: 0, display: 'flex', flexDirection: 'column', gap: 8, padding: '9px 10px' }}>
      {/* the card hover fill: the wide table's tr:hover grammar mirrored onto the
          cards — the !important beats the card's inline background (the wide
          table's pinned-cell override pattern) */}
      <style>{`.us-ocard:hover { background: ${token.colorPrimaryBg} !important; }`}</style>
      {children}
      {count === 0 && !loading && (
        <div style={{ padding: 16, color: token.colorTextTertiary, textAlign: 'center' }}>{emptyText}</div>
      )}
    </div>
  )
}
