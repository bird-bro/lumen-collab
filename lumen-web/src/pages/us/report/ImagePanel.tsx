import { CloseOutlined, PlusOutlined } from '@ant-design/icons'
import { Button, Empty, Tooltip, theme } from 'antd'
import { useEffect, useState } from 'react'
import * as captureApi from '@/api/us-capture'
import type { CaptureFileItem } from '@/api/us-capture'
import * as reportApi from '@/api/us-report'
import type { ReportImageItem } from '@/api/us-report'

/**
 * The two-stage image panel (us-report-workflow-web task 4.2 — the 临时池
 * ↔ 报告贴图 flow): staging files double-click (or use the ＋ affordance)
 * to paste, pasted images double-click (or the ×) to unpin, and the
 * pasted list supports HTML5 drag-reorder (the paper strip shares this
 * list — numberNo recomputes server-side).
 */
export interface ImagePanelProps {
  orderId: number
}

interface DragState {
  index: number
}

export function ImagePanel({ orderId }: ImagePanelProps) {
  const { token } = theme.useToken()
  const [captures, setCaptures] = useState<CaptureFileItem[]>([])
  const [images, setImages] = useState<ReportImageItem[]>([])
  const [drag, setDrag] = useState<DragState | null>(null)

  const refresh = () => {
    void captureApi.listCaptures(orderId).then(setCaptures).catch(() => undefined)
    void reportApi
      .readReport(orderId)
      .then((view) => setImages(view.images ?? []))
      .catch(() => undefined)
  }

  useEffect(() => {
    refresh()
    // the enter/abandon cycles own the remount — one fetch per mount
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [orderId])

  const handlePaste = (captureFileId: number) => {
    void reportApi
      .pasteImage(orderId, captureFileId)
      .then((image) => {
        // the server moves the file: drop from the pool, append to the list
        setCaptures((prev) => prev.filter((file) => file.id !== captureFileId))
        setImages((prev) => (prev.some((item) => item.id === image.id) ? prev : [...prev, image]))
      })
      .catch(() => undefined)
  }

  const handleUnpin = (image: ReportImageItem) => {
    void reportApi
      .unpinImage(orderId, image.id)
      .then(() => {
        setImages((prev) => prev.filter((item) => item.id !== image.id))
        if (image.captureFileId) {
          // the cascade keeps the staging file alive — re-fetch to surface it
          void captureApi.listCaptures(orderId).then(setCaptures).catch(() => undefined)
        }
      })
      .catch(() => undefined)
  }

  const handleDrop = (targetIndex: number) => {
    if (drag == null || drag.index === targetIndex) {
      setDrag(null)
      return
    }
    const next = [...images]
    const [moved] = next.splice(drag.index, 1)
    next.splice(targetIndex, 0, moved)
    const orderedIds = next.map((item) => item.id)
    setImages(next)
    setDrag(null)
    void reportApi.reorderImages(orderId, orderedIds).catch(() => undefined)
  }

  return (
    <div style={{ display: 'flex', flexDirection: 'column', gap: 10, height: '100%', minHeight: 0 }}>
      {/* group 1: the paste list (numberNo ascending; the drag-reorder surface) */}
      <div style={{ flex: 'none' }}>
        <div style={{ fontSize: 13, fontWeight: 600, color: token.colorText, marginBottom: 6 }}>报告贴图</div>
        <div
          style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fill, minmax(96px, 1fr))', gap: 8 }}
          onDragOver={(event) => event.preventDefault()}
        >
          {images.length === 0 && (
            <Empty image={Empty.PRESENTED_IMAGE_SIMPLE} description="暂无贴图" style={{ gridColumn: '1 / -1', margin: '8px 0' }} />
          )}
          {images.map((image, index) => (
            <div
              key={image.id}
              data-image-id={image.id}
              draggable
              onDragStart={() => setDrag({ index })}
              onDragEnd={() => setDrag(null)}
              onDrop={() => handleDrop(index)}
              style={{
                position: 'relative', borderRadius: 6, border: `1px solid ${drag?.index === index ? token.colorPrimary : token.colorBorderSecondary}`,
                overflow: 'hidden', cursor: 'grab', background: token.colorBgContainer,
              }}
              title={`#${image.numberNo}`}
            >
              <img src={image.url} alt={`贴图 ${image.numberNo}`} style={{ width: '100%', height: 72, objectFit: 'cover', display: 'block' }} />
              <span style={{ position: 'absolute', right: 4, bottom: 4, background: token.colorBgMask, color: token.colorTextLightSolid, borderRadius: 999, padding: '0 6px', fontSize: 11 }}>{image.numberNo}</span>
              <Tooltip title="取消贴图（回临时池）">
                <Button
                  type="text"
                  size="small"
                  aria-label="取消贴图"
                  icon={<CloseOutlined />}
                  onClick={() => handleUnpin(image)}
                  style={{ position: 'absolute', top: 2, right: 2, color: token.colorTextLightSolid, background: token.colorBgMask }}
                />
              </Tooltip>
            </div>
          ))}
        </div>
      </div>

      {/* group 2: the staging pool (the lock-free capture destination) */}
      <div style={{ flex: 1, minHeight: 0, display: 'flex', flexDirection: 'column' }}>
        <div style={{ fontSize: 13, fontWeight: 600, color: token.colorText, marginBottom: 6 }}>采图临时池</div>
        <div style={{ flex: 1, overflowY: 'auto', minHeight: 0, display: 'grid', gridTemplateColumns: 'repeat(auto-fill, minmax(96px, 1fr))', gap: 8, alignContent: 'start' }}>
          {captures.length === 0 && (
            <Empty image={Empty.PRESENTED_IMAGE_SIMPLE} description="暂无采集" style={{ gridColumn: '1 / -1', margin: '8px 0' }} />
          )}
          {captures.map((file) => (
            <div
              key={file.id}
              data-capture-id={file.id}
              onDoubleClick={() => handlePaste(file.id)}
              style={{
                position: 'relative', borderRadius: 6, border: `1px solid ${token.colorBorderSecondary}`,
                overflow: 'hidden', cursor: 'pointer', background: token.colorBgContainer,
              }}
              title="双击转贴图"
            >
              <img src={file.url} alt={file.fileName} style={{ width: '100%', height: 72, objectFit: 'cover', display: 'block' }} />
              <Tooltip title="转贴图">
                <Button
                  type="primary"
                  size="small"
                  aria-label={`转贴图 ${file.fileName}`}
                  icon={<PlusOutlined />}
                  onClick={() => handlePaste(file.id)}
                  style={{ position: 'absolute', top: 2, right: 2 }}
                />
              </Tooltip>
            </div>
          ))}
        </div>
      </div>
    </div>
  )
}
