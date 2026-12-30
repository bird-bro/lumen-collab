import type { SketchDot } from './sketch-panel'

interface ComposeOptions {
  width?: number
  height?: number
  image?: HTMLImageElement
  canvas?: HTMLCanvasElement
}

function loadImage(url: string): Promise<HTMLImageElement> {
  return new Promise((resolve, reject) => {
    const image = new Image()
    image.crossOrigin = 'anonymous'
    image.onload = () => resolve(image)
    image.onerror = () => reject(new Error('底图加载失败'))
    image.src = url
  })
}

/** Composes base map + joined-number dots; any canvas failure rejects. */
export async function composeSketchSnapshot(
  baseUrl: string,
  dots: SketchDot[],
  options: ComposeOptions = {},
): Promise<Blob> {
  const image = options.image ?? await loadImage(baseUrl)
  const canvas = options.canvas ?? document.createElement('canvas')
  const width = options.width ?? 600
  const height = options.height ?? Math.round((image.naturalHeight / image.naturalWidth) * width)
  canvas.width = width
  canvas.height = Number.isFinite(height) && height > 0 ? height : width
  const context = canvas.getContext('2d')
  if (!context) throw new Error('示意图快照生成失败')
  context.drawImage(image, 0, 0, canvas.width, canvas.height)
  for (const dot of dots) {
    const left = (dot.coordX / 100) * canvas.width
    const top = (dot.coordY / 100) * canvas.height
    const radius = Math.max(10, canvas.width / 42)
    context.beginPath()
    context.arc(left, top, radius, 0, Math.PI * 2)
    context.fill()
    context.fillStyle = 'white'
    context.font = `${radius}px monospace`
    context.textAlign = 'center'
    context.textBaseline = 'middle'
    context.fillText(dot.numbers.join('·'), left, top)
  }
  return new Promise<Blob>((resolve, reject) => {
    canvas.toBlob((blob) => (blob ? resolve(blob) : reject(new Error('示意图快照生成失败'))), 'image/png')
  })
}

/** The report page's submit gate: compose first, then save the URL. */
export async function uploadSketchSnapshot(
  orderId: number,
  baseUrl: string,
  dots: SketchDot[],
  saveSketchSnapshot: (orderId: number, file: File) => Promise<{ url: string }>,
): Promise<{ url: string }> {
  const blob = await composeSketchSnapshot(baseUrl, dots)
  const file = new File([blob], 'body-map-snapshot.png', { type: 'image/png' })
  return saveSketchSnapshot(orderId, file)
}
