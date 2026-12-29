import { CheckOutlined, DeleteOutlined } from '@ant-design/icons'
import { Button, Empty, Image, Modal, Popover, Tabs, Tooltip, theme } from 'antd'
import { useEffect, useRef, useState } from 'react'
import type { ReactNode } from 'react'
import type { CaptureFileItem, LesionTagItem, LesionTagSnapshot } from './report-contracts'
import { LesionTagPickerContent } from './lesion-tag-picker'
import type { PendingVideoUpload } from '@/utils/capture-retry-db'

/**
 * The staging pool (2026-12-08 user ruling: pasted captures STAY in the pool
 * and gain the green checked badge; unpasted tiles stay bare; the server's
 * paste is idempotent per staging file). The EIS ImageCollect mouse grammar:
 * single click opens the big-image browser (250ms disambiguation), double
 * click pastes. Presentational: the pool state and the paste flow live on the
 * page.
 */
export interface PendingVideoPoolItem extends PendingVideoUpload, Omit<CaptureFileItem, 'uploadId'> {}
type VideoPoolTile = (CaptureFileItem & { pending: false }) | (PendingVideoPoolItem & { pending: true })

export interface ImagePanelProps {
  captures: CaptureFileItem[]
  /** the staging ids already riding a pasted report image */
  pastedIds: Set<number>
  /** the signed-report view (2026-12-08): the paste affordances hide — the pool
   * stays a browser (the explicit 修改报告 re-open unlocks the writes). */
  readOnly?: boolean
  onPaste: (captureFileId: number) => void
  /** deletes a pool-only asset (video today; existing capture DELETE contract) */
  onDelete?: (captureFileId: number) => void
  /** invoked just before a video modal opens (capture can step aside) */
  onVideoOpen?: () => void
  /** invoked after the video modal closes (capture may step back in) */
  onVideoClose?: () => void
  /** failed recordings cached in IndexedDB; retry uses the same server uploadId */
  pendingVideos?: PendingVideoPoolItem[]
  onRetryPending?: (item: PendingVideoPoolItem) => void
  retryingPendingIds?: Set<string>
  /** extra action in the image tab bar (the report page's capture toggle) */
  tabBarExtra?: ReactNode
  /** Stage-D extension: configured tags and the selected picker verb. */
  tagPicker?: {
    tags: LesionTagItem[]
    onPick: (captureFileId: number, tag: LesionTagItem | null) => void
  }
  /** Capture-id keyed chips for pinned tiles (absent = US path). */
  tagsByCaptureId?: Record<number, LesionTagSnapshot | null>
}

export function ImagePanel({
  captures,
  pastedIds,
  readOnly,
  onPaste,
  onDelete,
  onVideoOpen,
  onVideoClose,
  pendingVideos = [],
  onRetryPending,
  retryingPendingIds,
  tabBarExtra,
  tagPicker,
  tagsByCaptureId,
}: ImagePanelProps) {
  const { token } = theme.useToken()
  const [preview, setPreview] = useState<{ open: boolean; index: number }>({ open: false, index: 0 })
  const [videoPreview, setVideoPreview] = useState<CaptureFileItem | null>(null)
  const previewTimer = useRef<ReturnType<typeof setTimeout> | null>(null)
  const [tagPickerId, setTagPickerId] = useState<number | null>(null)
  useEffect(() => () => {
    if (previewTimer.current) clearTimeout(previewTimer.current)
  }, [])
  const images = captures.filter((file) => file.mime.startsWith('image/'))
  const serverVideos = captures.filter((file) => file.mime.startsWith('video/'))
  const videos: VideoPoolTile[] = [
    ...serverVideos.map((file) => ({ ...file, pending: false as const })),
    ...pendingVideos.map((file) => ({ ...file, pending: true as const })),
  ]

  const imageGrid = (
    <div style={{ flex: 1, overflowY: 'auto', minHeight: 0, display: 'grid', gridTemplateColumns: 'repeat(auto-fill, minmax(96px, 1fr))', gap: 8, alignContent: 'start' }}>
      {images.length === 0 && (
        <Empty image={Empty.PRESENTED_IMAGE_SIMPLE} description="暂无采集" style={{ gridColumn: '1 / -1', margin: '8px 0' }} />
      )}
      {images.map((file, index) => {
        const pasted = pastedIds.has(file.id)
        return (
          <Popover
            key={file.id}
            open={tagPickerId === file.id}
            placement="rightTop"
            trigger={[]}
            content={tagPicker ? (
              <LesionTagPickerContent
                token={token}
                tags={tagPicker.tags}
                onPick={(tag) => {
                  tagPicker.onPick(file.id, tag)
                  setTagPickerId(null)
                }}
              />
            ) : null}
          >
          <div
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
              if (!readOnly && tagPicker) {
                setTagPickerId(file.id)
                return
              }
              if (!pasted && !readOnly) onPaste(file.id)
            }}
            style={{
              position: 'relative', borderRadius: 6, border: pasted ? `2px solid ${token.colorSuccess}` : `1px solid ${token.colorBorderSecondary}`,
              overflow: 'hidden', cursor: 'pointer', background: token.colorBgContainer,
            }}
            title={pasted ? '已贴入报告 · 单击放大' : '单击放大 · 双击贴图'}
          >
            <img src={file.url} alt={file.fileName} style={{ width: '100%', height: 72, objectFit: 'cover', display: 'block' }} />
            {pasted && tagsByCaptureId?.[file.id] && (
              <span
                aria-label={`病灶标签 ${tagsByCaptureId[file.id]!.tagName}`}
                style={{
                  position: 'absolute', left: 4, top: 4, height: 16, padding: '0 6px',
                  borderRadius: 4, fontSize: 10, lineHeight: '16px', color: token.colorTextLightSolid,
                  fontWeight: 600, userSelect: 'none',
                  background: tagsByCaptureId[file.id]!.tagColor === 'BLUE' ? token.colorPrimary : tagsByCaptureId[file.id]!.tagColor === 'GREEN' ? token.colorSuccess : token.colorWarning,
                }}
              >
                {tagsByCaptureId[file.id]!.tagName}
              </span>
            )}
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
          </Popover>
        )
      })}
    </div>
  )

  const videoGrid = (
    <div style={{ flex: 1, overflowY: 'auto', minHeight: 0, display: 'grid', gridTemplateColumns: 'repeat(auto-fill, minmax(96px, 1fr))', gap: 8, alignContent: 'start' }}>
      {videos.length === 0 && (
        <Empty image={Empty.PRESENTED_IMAGE_SIMPLE} description="暂无视频" style={{ gridColumn: '1 / -1', margin: '8px 0' }} />
      )}
      {videos.map((file) => {
        const key = file.pending ? `pending-${file.uploadId}` : `${file.id}`
        return (
          <div
            key={key}
            data-capture-id={file.pending ? undefined : file.id}
            aria-label={`播放视频 ${file.fileName}`}
            onClick={() => {
              setVideoPreview(file)
              onVideoOpen?.()
            }}
            style={{
              position: 'relative', borderRadius: 6,
              border: file.pending ? `2px solid ${token.colorWarning}` : `1px solid ${token.colorBorderSecondary}`,
              overflow: 'hidden', cursor: 'pointer', background: token.colorBgContainer,
            }}
            title={file.pending ? '待重传 · 单击播放' : '单击播放'}
          >
            <video src={file.url} muted preload="metadata" style={{ width: '100%', height: 72, objectFit: 'cover', display: 'block' }} />
            {file.pending && (
              <span
                aria-label={`待重传 ${file.fileName}`}
                style={{
                  position: 'absolute', left: 4, top: 4, padding: '0 4px', borderRadius: 4,
                  background: token.colorWarningBg, color: token.colorWarningText ?? token.colorWarning,
                  fontSize: 10, lineHeight: '16px',
                }}
              >
                待重传
              </span>
            )}
            {file.pending && !readOnly && onRetryPending && (
              <Button
                size="small"
                type="primary"
                aria-label={`重传视频 ${file.fileName}`}
                loading={retryingPendingIds?.has(file.uploadId)}
                onClick={(event) => {
                  event.stopPropagation()
                  onRetryPending(file)
                }}
                style={{ position: 'absolute', left: 4, bottom: 4, height: 18, padding: '0 4px', fontSize: 10 }}
              >
                重传
              </Button>
            )}
            {!file.pending && !readOnly && (
              <button
                type="button"
                aria-label={`删除视频 ${file.fileName}`}
                onClick={(event) => {
                  event.stopPropagation()
                  onDelete?.(file.id)
                }}
                style={{
                  position: 'absolute', top: 4, right: 4, width: 20, height: 20,
                  display: 'inline-flex', alignItems: 'center', justifyContent: 'center',
                  border: 'none', borderRadius: 4, background: token.colorErrorBg, color: token.colorError,
                  cursor: 'pointer',
                }}
              >
                <DeleteOutlined />
              </button>
            )}
          </div>
        )
      })}
    </div>
  )

  return (
    <div style={{ display: 'flex', flexDirection: 'column', height: '100%', minHeight: 0 }}>
      <Tabs
        size="small"
        tabBarExtraContent={tabBarExtra ? { right: tabBarExtra } : undefined}
        items={[
          { key: 'image', label: `图片${images.length ? `（${images.length}）` : ''}`, children: imageGrid },
          { key: 'video', label: `视频${videos.length ? `（${videos.length}）` : ''}`, children: videoGrid },
        ]}
        style={{ flex: 1, minHeight: 0, display: 'flex', flexDirection: 'column' }}
        tabBarStyle={{ padding: 0 }}
      />
      {/* the big-image browser over the image pool (prev/next via PreviewGroup) */}
      <Image.PreviewGroup
        items={images.map((file) => file.url)}
        preview={{
          visible: preview.open,
          current: preview.index,
          onVisibleChange: (open) => setPreview((prev) => ({ ...prev, open })),
          onChange: (current) => setPreview((prev) => ({ ...prev, index: current })),
        }}
      />
      <Modal
        open={videoPreview !== null}
        title="视频播放"
        footer={null}
        destroyOnHidden
        onCancel={() => {
          setVideoPreview(null)
          onVideoClose?.()
        }}
        width={720}
      >
        {videoPreview && (
          <video
            key={videoPreview.uploadId ?? videoPreview.id}
            src={videoPreview.url}
            controls
            autoPlay
            style={{ width: '100%', maxHeight: 420, background: token.colorBgSpotlight }}
          />
        )}
      </Modal>
</div>
  )
}
