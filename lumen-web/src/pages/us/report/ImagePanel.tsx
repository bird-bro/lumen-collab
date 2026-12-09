import { CheckOutlined } from '@ant-design/icons'
import { Empty, Image, Tooltip, theme } from 'antd'
import { useEffect, useRef, useState } from 'react'
import type { CaptureFileItem } from '@/api/us-capture'

/**
 * The staging pool (2026-12-08 user ruling: pasted captures STAY in the pool
 * and gain the green checked badge; unpasted tiles stay bare; the server's
 * paste is idempotent per staging file). The EIS ImageCollect mouse grammar:
 * single click opens the big-image browser (250ms disambiguation), double
 * click pastes. Presentational: the pool state and the paste flow live on the
 * page.
 */
export interface ImagePanelProps {
  captures: CaptureFileItem[]
  /** the staging ids already riding a pasted report image */
  pastedIds: Set<number>
  /** the signed-report view (2026-12-08): the paste affordances hide — the pool
   * stays a browser (the explicit 修改报告 re-open unlocks the writes). */
  readOnly?: boolean
  onPaste: (captureFileId: number) => void
}

export function ImagePanel({ captures, pastedIds, readOnly, onPaste }: ImagePanelProps) {
  const { token } = theme.useToken()
  const [preview, setPreview] = useState<{ open: boolean; index: number }>({ open: false, index: 0 })
  const previewTimer = useRef<ReturnType<typeof setTimeout> | null>(null)
  useEffect(() => () => {
    if (previewTimer.current) clearTimeout(previewTimer.current)
  }, [])
  return (
    <div style={{ display: 'flex', flexDirection: 'column', height: '100%', minHeight: 0 }}>
      <div style={{ flex: 1, overflowY: 'auto', minHeight: 0, display: 'grid', gridTemplateColumns: 'repeat(auto-fill, minmax(96px, 1fr))', gap: 8, alignContent: 'start' }}>
        {captures.length === 0 && (
          <Empty image={Empty.PRESENTED_IMAGE_SIMPLE} description="暂无采集" style={{ gridColumn: '1 / -1', margin: '8px 0' }} />
        )}
        {captures.map((file, index) => {
          const pasted = pastedIds.has(file.id)
          return (
            <div
              key={file.id}
              data-capture-id={file.id}
              onClick={() => {
                // the EIS grammar: a single click browses (pasted tiles too —
                // the pool rides the same browser), a double click pastes —
                // the timer defers the browser until the dblclick never came
                if (previewTimer.current) clearTimeout(previewTimer.current)
                previewTimer.current = setTimeout(() => setPreview({ open: true, index }), 250)
              }}
              onDoubleClick={() => {
                if (previewTimer.current) clearTimeout(previewTimer.current)
                if (!pasted && !readOnly) onPaste(file.id)
              }}
              style={{
                position: 'relative', borderRadius: 6, border: pasted ? `2px solid ${token.colorSuccess}` : `1px solid ${token.colorBorderSecondary}`,
                overflow: 'hidden', cursor: 'pointer', background: token.colorBgContainer,
              }}
              title={pasted ? '已贴入报告 · 单击放大' : '单击放大 · 双击贴图'}
            >
              <img src={file.url} alt={file.fileName} style={{ width: '100%', height: 72, objectFit: 'cover', display: 'block' }} />
              {/* the checked badge renders ONLY on pasted tiles (2026-12-08
                  ruling: unpasted tiles stay bare — double-click pastes) */}
              {pasted && (
                <Tooltip title="已贴入报告">
                  <span
                    role="checkbox"
                    aria-checked="true"
                    aria-label={`已贴入报告 ${file.fileName}`}
                    style={{
                      position: 'absolute', left: 6, bottom: 6, width: 16, height: 16, borderRadius: 4,
                      border: `1px solid ${token.colorSuccess}`,
                      background: token.colorSuccess,
                      color: token.colorTextLightSolid, fontSize: 11,
                      display: 'inline-flex', alignItems: 'center', justifyContent: 'center',
                    }}
                  >
                    <CheckOutlined />
                  </span>
                </Tooltip>
              )}
            </div>
          )
        })}
      </div>
      {/* the big-image browser over the whole pool (prev/next via PreviewGroup) */}
      <Image.PreviewGroup
        items={captures.map((file) => file.url)}
        preview={{
          visible: preview.open,
          current: preview.index,
          onVisibleChange: (open) => setPreview((prev) => ({ ...prev, open })),
          onChange: (current) => setPreview((prev) => ({ ...prev, index: current })),
        }}
      />
    </div>
  )
}
