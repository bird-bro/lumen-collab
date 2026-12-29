import { theme } from 'antd'
import type { ReportImageItem } from './report-contracts'
import type { BodyMapConfig } from './report-contracts'
import { tagColor } from './lesion-tag-picker'

export interface SketchDot {
  tagName: string
  tagColor: BodyMapConfig['tags'][number]['tagColor']
  coordX: number
  coordY: number
  numbers: number[]
}

/** Distinct configured tags; numbering follows the paste strip's numberNo. */
export function buildSketchDots(images: ReportImageItem[], tags: BodyMapConfig['tags']): SketchDot[] {
  return tags.flatMap((tag) => {
    const numbers = images
      .filter((image) => image.lesionTag?.tagName === tag.tagName)
      .map((image) => image.numberNo)
    return numbers.length > 0
      ? [{ tagName: tag.tagName, tagColor: tag.tagColor, coordX: tag.coordX, coordY: tag.coordY, numbers }]
      : []
  })
}

export function SketchPanel({ baseUrl, images, tags }: {
  baseUrl: string
  images: ReportImageItem[]
  tags: BodyMapConfig['tags']
}) {
  const { token } = theme.useToken()
  const dots = buildSketchDots(images, tags)
  return (
    <div className="dx-sketch" aria-label="部位示意图">
      <div className="sec-cap">部位示意图<span className="cap-hint">底图按部位配置 · 提交合成快照</span></div>
      <div className="sk-fig">
        <img src={baseUrl} alt={`${baseUrl} 底图`} style={{ width: '100%', display: 'block' }} />
        {dots.map((dot) => (
          <div
            key={`${dot.tagName}:${dot.coordX}:${dot.coordY}`}
            data-sketch-tag={dot.tagName}
            aria-label={`${dot.tagName} ${dot.numbers.join('·')}`}
            style={{
              position: 'absolute',
              left: `${dot.coordX}%`,
              top: `${dot.coordY}%`,
              transform: 'translate(-50%, -50%)',
              width: 18,
              height: 18,
              borderRadius: '50%',
              background: tagColor(token, dot.tagColor),
              color: token.colorTextLightSolid,
              fontSize: 8,
              fontWeight: 700,
              display: 'inline-flex',
              alignItems: 'center',
              justifyContent: 'center',
              fontFamily: 'monospace',
            }}
          >
            {dot.numbers.join('·')}
          </div>
        ))}
      </div>
      <div className="sk-legend">
        {dots.map((dot) => (
          <span key={dot.tagName} className="lg-item" data-sketch-legend={dot.tagName}>
            <span className="lg-dot" style={{ background: tagColor(token, dot.tagColor) }}>{dot.numbers.join('·')}</span>
            {dot.tagName}
          </span>
        ))}
      </div>
    </div>
  )
}
