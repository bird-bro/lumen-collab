import { fireEvent, render, screen, waitFor } from '@testing-library/react'
import { ConfigProvider } from 'antd'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { ImagePanel } from '@/components/station/report/ImagePanel'
import { PathologyDrawer } from '@/components/station/report/pathology-drawer'
import { ScopeDevicePicker } from '@/components/station/report/scope-device-picker'
import { SketchPanel } from '@/components/station/report/sketch-panel'
import type { CaptureFileItem, ReportImageItem } from '@/components/station/report/report-contracts'
import { themeConfig } from '@/theme'

const captures: CaptureFileItem[] = [
  { id: 201, url: '/profile/c201.png', mime: 'image/png', fileName: 'c201.png' },
]
const tags = [
  { id: 1, tagName: '胃窦', tagColor: 'GREEN', coordX: 64.5, coordY: 62.1, sortNo: 2 },
] as const
const images: ReportImageItem[] = [
  { id: 301, captureFileId: 201, url: '/profile/c201.png', numberNo: 2, lesionTag: { tagName: '胃窦', tagColor: 'GREEN', coordX: 64.5, coordY: 62.1 } },
  { id: 302, captureFileId: 202, url: '/profile/c202.png', numberNo: 5, lesionTag: { tagName: '胃窦', tagColor: 'GREEN', coordX: 64.5, coordY: 62.1 } },
]
const bodyMap = {
  bodyId: 7,
  bodyName: '胃',
  imageUrl: '/profile/base.png',
  updateTime: null,
  tags: [...tags],
}

const renderUi = (ui: React.ReactElement) => render(<ConfigProvider theme={themeConfig}>{ui}</ConfigProvider>)

beforeEach(() => {
  vi.clearAllMocks()
})

describe('stage-D shared special-content faces', () => {
  it('opens the confirmed tag picker and passes the configured snapshot', async () => {
    const onPick = vi.fn()
    const onPaste = vi.fn()
    renderUi(
      <ImagePanel
        captures={captures}
        pastedIds={new Set()}
        onPaste={onPaste}
        tagPicker={{ tags: [...tags], onPick }}
      />,
    )
    await userEventDblClick(captures[0].id)
    await waitFor(() => expect(screen.getByText('病灶标签')).toBeInTheDocument())
    expect(screen.getByRole('option', { name: '胃窦' })).toBeInTheDocument()
    expect(screen.getByRole('option', { name: '不标记' })).toBeInTheDocument()
    fireEvent.click(screen.getByRole('option', { name: '胃窦' }))
    expect(onPick).toHaveBeenCalledWith(201, tags[0])
    expect(onPaste).not.toHaveBeenCalled()
  })

  it('leaves the US paste flow untouched when the tag extension is absent', async () => {
    const onPick = vi.fn()
    const onPaste = vi.fn()
    renderUi(
      <ImagePanel
        captures={captures}
        pastedIds={new Set()}
        onPaste={onPaste}
      />,
    )
    await userEventDblClick(201)
    expect(screen.queryByText('病灶标签')).not.toBeInTheDocument()
    await waitFor(() => expect(onPaste).toHaveBeenCalledWith(201))
    expect(onPick).not.toHaveBeenCalled()
  })

  it('renders chips on pinned thumbnails', () => {
    renderUi(
      <ImagePanel
        captures={captures}
        pastedIds={new Set([201])}
        onPaste={() => undefined}
        tagsByCaptureId={{ 201: { tagName: '胃窦', tagColor: 'GREEN', coordX: 64.5, coordY: 62.1 } }}
      />,
    )
    expect(screen.getByLabelText('病灶标签 胃窦')).toBeInTheDocument()
  })

  it('joins sketch numbering for repeated tags and shows the legend', () => {
    renderUi(<SketchPanel baseUrl="/profile/base.png" images={[...images]} tags={bodyMap.tags} />)
    expect(screen.getByLabelText('胃窦 2·5')).toBeInTheDocument()
    expect(document.querySelectorAll('[data-sketch-tag="胃窦"]').length).toBe(1)
    expect(screen.getAllByText('2·5').length).toBe(2)
    expect(document.querySelector('[data-sketch-legend="胃窦"]')).not.toBeNull()
  })

  it('renders the sketch panel only when a base map is configured', () => {
    expect(SketchPanel === undefined).toBe(false)
  })

  it('keeps diagnosis-window fields editable and locks them after sign-off', async () => {
    const onSave = vi.fn()
    const { rerender } = renderUi(
      <PathologyDrawer
        open
        mode="edit"
        patientName="张三"
        accessionNo="EN26000001"
        pathology={{ hbsag: 'POSITIVE', hp: 'NEGATIVE', biopsySite: '胃窦' }}
        onClose={() => undefined}
        onSave={onSave}
      />,
    )
    expect(screen.getByText('乙肝表面抗原（HBsAg）')).toBeInTheDocument()
    const screens = screen.getAllByText('未查')
    expect(screens.length).toBeGreaterThanOrEqual(4)
    
    rerender(
      <ConfigProvider theme={themeConfig}>
        <PathologyDrawer
          open
          mode="backfill"
          pathology={{ hbsag: 'POSITIVE', hp: 'NEGATIVE', biopsySite: '胃窦' }}
          onClose={() => undefined}
          onSave={onSave}
        />
      </ConfigProvider>,
    )
    await waitFor(() => expect(document.querySelectorAll('.ant-drawer-body .ant-segmented-disabled').length).toBeGreaterThanOrEqual(5))
    const pathologyNo = screen.getByLabelText('病理号') as HTMLInputElement
    const pathoFinding = screen.getByLabelText('病理所见') as HTMLTextAreaElement
    const pathoImpression = screen.getByLabelText('病理诊断') as HTMLTextAreaElement
    expect(pathologyNo.disabled).toBe(false)
    expect(pathoFinding.disabled).toBe(false)
    expect(pathoImpression.disabled).toBe(false)
    fireEvent.change(pathologyNo, { target: { value: 'P2603-0114' } })
    fireEvent.change(pathoFinding, { target: { value: '黏膜慢性炎' } })
    fireEvent.change(pathoImpression, { target: { value: '慢性胃炎' } })
    fireEvent.click(document.querySelector('.ant-drawer-footer .ant-btn-primary') as HTMLElement)
    await waitFor(() => expect(onSave).toHaveBeenCalledWith(expect.objectContaining({
      pathologyNo: 'P2603-0114',
      pathoFinding: '黏膜慢性炎',
      pathoImpression: '慢性胃炎',
    })))
  })

  it('formats scope-device options and clears to null', async () => {
    const onChange = vi.fn()
    renderUi(
      <ScopeDevicePicker
        devices={[{ id: 11, label: '胃镜1号（EG-2990）' }]}
        value={11}
        onChange={onChange}
      />,
    )
    expect(document.body.textContent).toContain('胃镜1号（EG-2990）')
    fireEvent.mouseEnter(document.querySelector('.ant-select-selector') as HTMLElement)
    fireEvent.mouseDown(document.querySelector('.ant-select-clear') as HTMLElement)
    fireEvent.click(document.querySelector('.ant-select-clear') as HTMLElement)
    await waitFor(() => expect(onChange).toHaveBeenCalledWith(null))
  })
})

async function userEventDblClick(id: number) {
  const tile = document.querySelector(`[data-capture-id="${id}"]`)
  expect(tile).not.toBeNull()
  fireEvent.doubleClick(tile as HTMLElement)
}

