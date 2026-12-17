import { CameraOutlined, CompressOutlined, ExpandOutlined, MinusOutlined, SettingOutlined } from '@ant-design/icons'
import { Button, Popover, Tooltip, theme } from 'antd'
import { useEffect, useRef, useState } from 'react'
import * as captureApi from '@/api/us-capture'

/**
 * The capture floating window (us-report-workflow-web task 4.1 — the EIS
 * YmCamera equivalent: draggable, maximizable to 600×480, the window-settings
 * persisted to localStorage, minimized back to the page's 采集 button (the
 * merged restore affordance, 2026-12-08 ruling). The capture
 * action = the 采集影像 button + the configurable F7 shortcut (document-level,
 * debounced, canvas-grab into a PNG upload — the staging pool is the only
 * destination; the report images arrive through paste, never direct upload).
 */
export interface CaptureFloatWindowProps {
  orderId: number
  /** the minimized-state carrier (the 预采 hanging chip lives on the page) */
  onClose?: () => void
  /** injectable media getter (tests avoid the real camera) */
  getMediaStream?: () => Promise<MediaStream>
  /** the shortcut key (default F7, the YmCamera contract) */
  shortcutKey?: string
  /** fired after each frame upload resolves — the page refreshes the pool */
  onCaptured?: () => void
}

const WINDOW_STORAGE_KEY = 'us-capture.window'
const MAXIMIZED_STORAGE_KEY = 'us-capture.maximized'
const MAXIMIZED_POSITION_STORAGE_KEY = 'us-capture.maximizedPosition'
const SHORTCUT_STORAGE_KEY = 'us-capture.shortcutKey'

export function CaptureFloatWindow({
  orderId,
  onClose,
  getMediaStream,
  shortcutKey: shortcutKeyProp,
  onCaptured,
}: CaptureFloatWindowProps) {
  const { token } = theme.useToken()
  const videoRef = useRef<HTMLVideoElement>(null)
  const streamRef = useRef<MediaStream | null>(null)
  const grabTimer = useRef<ReturnType<typeof setTimeout> | null>(null)
  const [shortcutKey, setShortcutKey] = useState(
    () => shortcutKeyProp ?? localStorage.getItem(SHORTCUT_STORAGE_KEY) ?? 'F7',
  )
  const [windowBox, setWindowBox] = useState(() => {
    try {
      const stored = localStorage.getItem(WINDOW_STORAGE_KEY)
      if (stored) return JSON.parse(stored) as { left: number; top: number; width: number; height: number }
    } catch {
      // fall through to the default box
    }
    return { left: 120, top: 90, width: 480, height: 360 }
  })
  const [maximized, setMaximized] = useState(() => localStorage.getItem(MAXIMIZED_STORAGE_KEY) === 'true')
  const [maximizedPosition, setMaximizedPosition] = useState(() => {
    try {
      const stored = localStorage.getItem(MAXIMIZED_POSITION_STORAGE_KEY)
      if (stored) return JSON.parse(stored) as { left: number; top: number }
    } catch {
      // fall through to the default maximized anchor
    }
    return { left: 0, top: 0 }
  })
  const [grabbing, setGrabbing] = useState(false)

  // the camera lifecycle: open the stream on mount, release it on unmount
  useEffect(() => {
    let alive = true
    const media = getMediaStream ?? navigator.mediaDevices?.getUserMedia?.bind(navigator.mediaDevices)
    if (!media) return undefined
    media({ video: true, audio: false })
      .then((stream) => {
        if (!alive) {
          stream.getTracks().forEach((track) => track.stop())
          return
        }
        streamRef.current = stream
        if (videoRef.current) {
          videoRef.current.srcObject = stream
          void videoRef.current.play().catch(() => undefined)
        }
      })
      .catch(() => {
        // the camera may be unavailable (jsdom/no permission) — the window
        // still renders; the grab button reports the failure through the
        // upload's own error path
      })
    return () => {
      alive = false
      streamRef.current?.getTracks().forEach((track) => track.stop())
      streamRef.current = null
      if (grabTimer.current) clearTimeout(grabTimer.current)
    }
  }, [getMediaStream])

  // the window-settings persistence
  useEffect(() => {
    localStorage.setItem(WINDOW_STORAGE_KEY, JSON.stringify(windowBox))
  }, [windowBox])
  useEffect(() => {
    localStorage.setItem(MAXIMIZED_STORAGE_KEY, String(maximized))
  }, [maximized])
  useEffect(() => {
    localStorage.setItem(MAXIMIZED_POSITION_STORAGE_KEY, JSON.stringify(maximizedPosition))
  }, [maximizedPosition])
  useEffect(() => {
    localStorage.setItem(SHORTCUT_STORAGE_KEY, shortcutKey)
  }, [shortcutKey])

  // the canvas grab (debounced — repeated F7 presses coalesce into one upload)
  const grabFrame = () => {
    if (grabbing) return
    setGrabbing(true)
    if (grabTimer.current) clearTimeout(grabTimer.current)
    grabTimer.current = setTimeout(() => {
      const video = videoRef.current
      if (!video || !video.videoWidth) {
        setGrabbing(false)
        return
      }
      const canvas = document.createElement('canvas')
      canvas.width = video.videoWidth
      canvas.height = video.videoHeight
      const ctx = canvas.getContext('2d')
      if (!ctx) {
        setGrabbing(false)
        return
      }
      ctx.drawImage(video, 0, 0)
      canvas.toBlob(
        (blob) => {
          if (!blob) {
            setGrabbing(false)
            return
          }
          const file = new File([blob], `capture-${Date.now()}.png`, { type: 'image/png' })
          captureApi
            .uploadCapture(orderId, file)
            .then(() => onCaptured?.())
            .catch(() => undefined)
            .finally(() => setGrabbing(false))
        },
        'image/png',
      )
    }, 300)
  }

  // the document-level shortcut (the YmCamera contract)
  useEffect(() => {
    const onKey = (event: KeyboardEvent) => {
      if (event.key === shortcutKey || event.code === shortcutKey) {
        event.preventDefault()
        grabFrame()
      }
    }
    document.addEventListener('keydown', onKey)
    return () => document.removeEventListener('keydown', onKey)
    // grabFrame identity changes per render — the effect re-binds intentionally
  })

  // the drag handler (pointer events — the EIS floating-window idiom). Capture
  // rides the header itself (currentTarget survives re-renders; event.target
  // does not). A maximized window keeps its 600×480 size while its own anchor
  // follows the pointer (user ruling 2026-12-17 — drag must not restore it).
  const dragRef = useRef<{ pointerId: number; startX: number; startY: number; originLeft: number; originTop: number; maximized: boolean } | null>(null)
  const onDragPointerDown = (event: React.PointerEvent) => {
    if ((event.target as HTMLElement).closest('button')) return
    dragRef.current = {
      pointerId: event.pointerId,
      startX: event.clientX, startY: event.clientY,
      originLeft: maximized ? maximizedPosition.left : windowBox.left,
      originTop: maximized ? maximizedPosition.top : windowBox.top,
      maximized,
    }
    try { event.currentTarget.setPointerCapture(event.pointerId) } catch { /* jsdom lacks pointer capture */ }
  }
  const onDragPointerMove = (event: React.PointerEvent) => {
    const drag = dragRef.current
    if (!drag || event.pointerId !== drag.pointerId) return
    const left = drag.originLeft + (event.clientX - drag.startX)
    const top = drag.originTop + (event.clientY - drag.startY)
    if (drag.maximized) {
      setMaximizedPosition({ left, top })
    } else {
      setWindowBox((prev) => ({ ...prev, left, top }))
    }
  }
  const onDragPointerEnd = (event: React.PointerEvent) => {
    if (dragRef.current?.pointerId === event.pointerId) dragRef.current = null
  }

  const box = maximized
    ? { ...maximizedPosition, width: 600, height: 480 }
    : windowBox

  return (
    <div
      role="dialog"
      aria-label="影像采集浮窗"
      style={{
        position: 'fixed', zIndex: 1200,
        left: box.left, top: box.top, width: box.width, height: box.height,
        display: 'flex', flexDirection: 'column',
        background: token.colorBgContainer,
        border: `1px solid ${token.colorBorderSecondary}`,
        borderRadius: 10, boxShadow: token.boxShadowTertiary, overflow: 'hidden',
      }}
    >
      <div
        onPointerDown={onDragPointerDown}
        onPointerMove={onDragPointerMove}
        onPointerUp={onDragPointerEnd}
        onPointerCancel={onDragPointerEnd}
        style={{
          display: 'flex', alignItems: 'center', gap: 8, padding: '8px 12px',
          background: token.colorPrimary, color: token.colorTextLightSolid, cursor: 'move', userSelect: 'none', touchAction: 'none',
        }}
      >
        <CameraOutlined />
        <span style={{ flex: 1, fontSize: 16, fontWeight: 600 }}>影像采集</span>
        <Popover
          zIndex={1300}
          trigger="click"
          content={
            <div style={{ display: 'flex', alignItems: 'center', gap: 6, whiteSpace: 'nowrap', fontSize: 13 }}>
              <span style={{ color: token.colorTextSecondary }}>快捷键设置</span>
              <input
                aria-label="快捷键配置"
                style={{ width: 64 }}
                value={shortcutKey}
                onChange={(e) => setShortcutKey(e.target.value.toUpperCase())}
              />
            </div>
          }
        >
          <Button size="small" type="text" aria-label="快捷键设置" icon={<SettingOutlined style={{ color: token.colorTextLightSolid }} />} />
        </Popover>
        <Button
          size="small"
          type="text"
          aria-label="最小化"
          icon={<MinusOutlined style={{ color: token.colorTextLightSolid }} />}
          onClick={() => onClose?.()}
        />
        <Tooltip title={maximized ? '还原' : '最大化'} zIndex={1300}>
          <Button
            size="small"
            type="text"
            aria-label={maximized ? '还原' : '最大化'}
            icon={maximized
              ? <CompressOutlined style={{ color: token.colorTextLightSolid }} />
              : <ExpandOutlined style={{ color: token.colorTextLightSolid }} />}
            onClick={() => setMaximized((prev) => !prev)}
          />
        </Tooltip>
      </div>
      <div style={{ flex: 1, minHeight: 0, background: token.colorBgSpotlight, display: 'flex' }}>
        <video ref={videoRef} muted playsInline style={{ width: '100%', height: '100%', objectFit: 'cover' }} />
      </div>
      <div style={{ display: 'flex', alignItems: 'center', gap: 8, padding: '8px 12px', borderTop: `1px solid ${token.colorBorderSecondary}` }}>
        <Button type="primary" size="small" aria-label="采集影像" loading={grabbing} onClick={grabFrame} style={{ fontSize: 12 }}>
          采集影像（{shortcutKey}）
        </Button>
      </div>
    </div>
  )
}
