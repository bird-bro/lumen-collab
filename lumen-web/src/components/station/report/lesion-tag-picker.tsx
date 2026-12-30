import { theme } from 'antd'
import type { LesionTagItem } from './report-contracts'

type TagColorToken =
  | 'colorPrimary'
  | 'colorSuccess'
  | 'colorWarning'
  | 'cyan6'
  | 'purple6'
  | 'gold6'
  | 'colorTextTertiary'

const COLOR_TOKENS: Record<string, TagColorToken> = {
  BLUE: 'colorPrimary',
  GREEN: 'colorSuccess',
  AMBER: 'colorWarning',
  CYAN: 'cyan6',
  PURPLE: 'purple6',
  GOLD: 'gold6',
}

/** Unmapped dict values stay visible without inventing a color. */
export function tagColor(token: ReturnType<typeof theme.useToken>['token'], color: string): string {
  return token[COLOR_TOKENS[color] ?? 'colorTextTertiary']
}

export function TagDot({ token, color }: { token: ReturnType<typeof theme.useToken>['token']; color: string }) {
  return (
    <span
      aria-hidden
      style={{
        width: 8,
        height: 8,
        borderRadius: '50%',
        flex: 'none',
        background: tagColor(token, color),
      }}
    />
  )
}

/** The confirmed tagpick options: configured tags plus the gray 不标记 choice. */
export function LesionTagPickerContent({
  token,
  tags,
  onPick,
}: {
  token: ReturnType<typeof theme.useToken>['token']
  tags: LesionTagItem[]
  onPick: (tag: LesionTagItem | null) => void
}) {
  return (
    <div role="listbox" aria-label="病灶标签" style={{ display: 'flex', flexDirection: 'column', gap: 2, minWidth: 122 }}>
      <div style={{ fontSize: 10, color: token.colorTextTertiary, padding: '1px 4px 3px' }}>病灶标签</div>
      {tags.map((tag) => (
        <button
          key={tag.id}
          type="button"
          role="option"
          aria-selected={false}
          onClick={() => onPick(tag)}
          style={{
            display: 'inline-flex', alignItems: 'center', gap: 5, height: 22, padding: '0 6px',
            border: 'none', borderRadius: 5, background: 'transparent', color: token.colorTextSecondary,
            cursor: 'pointer', textAlign: 'left', fontSize: 12,
          }}
        >
          <TagDot token={token} color={tag.tagColor} />
          {tag.tagName}
        </button>
      ))}
      <button
        type="button"
        role="option"
        aria-selected={false}
        onClick={() => onPick(null)}
        style={{
          display: 'inline-flex', alignItems: 'center', gap: 5, height: 22, padding: '0 6px',
          border: 'none', borderRadius: 5, background: 'transparent', color: token.colorTextSecondary,
          cursor: 'pointer', textAlign: 'left', fontSize: 12,
        }}
      >
        <span aria-hidden style={{ width: 8, height: 8, borderRadius: '50%', flex: 'none', background: token.colorTextTertiary }} />
        不标记
      </button>
    </div>
  )
}
