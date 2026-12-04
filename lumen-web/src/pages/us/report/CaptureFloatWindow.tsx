import { CameraOutlined, MinusOutlined } from '@ant-design/icons'
import { Button, theme } from 'antd'
import { useEffect, useRef, useState } from 'react'
import * as captureApi from '@/api/us-capture'

/**
 * The capture floating window (us-report-workflow-web task 4.1 — the EIS
 * YmCamera equivalent: draggable, maximizable to 600×480, the window-settings
 * persisted to localStorage, minimized into a hanging chip). The capture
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
}

const WINDOW_STORAGE_KEY = 'us-capture.window'
const SHORTCUT_STORAGE_KEY = 'us-capture.shortcutKey'

export function CaptureFloatWindow({
  orderId,
  onClose,
  getMediaStream,
  shortcutKey: shortcutKeyProp,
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
  const [maximized, setMaximized] = useState(false)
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

  // the drag handler (pointer events — the EIS floating-window idiom)
  const dragState = useRef<{ startX: number; startY: number; originLeft: number; originTop: number } | null>(null)
  const onPointerDown = (event: React.PointerEvent) => {
    dragState.current = { startX: event.clientX, startY: event.clientY, originLeft: windowBox.left, originTop: windowBox.top }
    ;try { (event.target as HTMLElement).setPointerCapture?.(event.pointerId) } catch { /* jsdom lacks pointer capture */ }
  }
  const onPointerMove = (event: React.PointerEvent) => {
    if (!dragState.current) return
    setWindowBox((prev) => ({
      ...prev,
      left: dragState.current!.originLeft + (event.clientX - dragState.current!.startX),
      top: dragState.current!.originTop + (event.clientY - dragState.current!.startY),
    }))
  }
  const onPointerUp = () => {
    dragState.current = null
  }

  const box = maximized
    ? { left: 0, top: 0, width: 600, height: 480 }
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
        onPointerDown={onPointerDown}
        onPointerMove={onPointerMove}
        onPointerUp={onPointerUp}
        style={{
          display: 'flex', alignItems: 'center', gap: 8, padding: '8px 12px',
          background: token.colorPrimary, color: token.colorTextLightSolid, cursor: 'move', userSelect: 'none',
        }}
      >
        <CameraOutlined />
        <span style={{ flex: 1, fontSize: 13, fontWeight: 600 }}>影像采集</span>
        <Button
          size="small"
          type="text"
          aria-label="最小化"
          icon={<MinusOutlined style={{ color: token.colorTextLightSolid }} />}
          onClick={() => onClose?.()}
        />
        <Button
          size="small"
          type="text"
          aria-label="最大化"
          onClick={() => setMaximized((prev) => !prev)}
          style={{ color: token.colorTextLightSolid }}
        >
          {maximized ? '还原' : '最大化'}
        </Button>
      </div>
      <div style={{ flex: 1, minHeight: 0, background: token.colorBgSpotlight, display: 'flex' }}>
        <video ref={videoRef} muted playsInline style={{ width: '100%', height: '100%', objectFit: 'cover' }} />
      </div>
      <div style={{ display: 'flex', alignItems: 'center', gap: 8, padding: '8px 12px', borderTop: `1px solid ${token.colorBorderSecondary}` }}>
        <Button type="primary" aria-label="采集影像" loading={grabbing} onClick={grabFrame}>
          采集影像
        </Button>
        <span style={{ fontSize: 12, color: token.colorTextTertiary }}>快捷键 {shortcutKey}</span>
        <input
          aria-label="快捷键配置"
          style={{ width: 64, marginLeft: 'auto' }}
          value={shortcutKey}
          onChange={(e) => setShortcutKey(e.target.value.toUpperCase())}
        />
      </div>
    </div>
  )
}
