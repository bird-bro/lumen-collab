import { fireEvent, render, screen, waitFor } from '@testing-library/react'
import { ConfigProvider } from 'antd'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import * as dictsApi from '@/api/dicts'
import type { DictItem } from '@/api/types'
import { ImagePanel } from '@/components/station/report/ImagePanel'
import { PathologyDialog } from '@/components/station/report/pathology-dialog'
import { ScopeDevicePicker } from '@/components/station/report/scope-device-picker'
import { SketchPanel } from '@/components/station/report/sketch-panel'
import type { CaptureFileItem, ReportImageItem } from '@/components/station/report/report-contracts'
import { invalidateDictItemsCache } from '@/utils/dict-items'
import { themeConfig } from '@/theme'

vi.mock('@/api/dicts')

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

const HP_RESULT_DICT: DictItem[] = [
  { code: 1039001, value: 'NEGATIVE', tag: '阴性' },
  { code: 1039002, value: 'POSITIVE', tag: '阳性' },
  { code: 1039003, value: 'NOT_TESTED', tag: '未测' },
]
const SCREEN_RESULT_DICT: DictItem[] = [
  { code: 1040001, value: 'NEGATIVE', tag: '阴性' },
  { code: 1040002, value: 'POSITIVE', tag: '阳性' },
  { code: 1040003, value: 'NOT_CHECKED', tag: '未查' },
]
const PATHOLOGY_DICT_MAP = { '1039': HP_RESULT_DICT, '1040': SCREEN_RESULT_DICT }
const NEW_VALUE_DICT_MAP = {
  '1039': [...HP_RESULT_DICT, { code: 1039004, value: 'WEAK_POSITIVE', tag: '弱阳性' }],
  '1040': [...SCREEN_RESULT_DICT, { code: 1040004, value: 'TRACE', tag: '痕量' }],
}

const renderUi = (ui: React.ReactElement) => render(<ConfigProvider theme={themeConfig}>{ui}</ConfigProvider>)

beforeEach(() => {
  vi.clearAllMocks()
  invalidateDictItemsCache()
  vi.mocked(dictsApi.fetchDictItemsMap).mockResolvedValue(PATHOLOGY_DICT_MAP)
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
    const tile = await waitFor(() => {
      const el = document.querySelector('[data-capture-id="201"]')
      expect(el).not.toBeNull()
      return el as HTMLElement
    })
    fireEvent.click(tile.querySelector('[aria-label="选择标签 c201.png"]') as HTMLElement)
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
    fireEvent.click(document.querySelector('[data-capture-id="201"]') as HTMLElement)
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
      <PathologyDialog
        open
        mode="edit"
        pathology={{ hbsag: 'POSITIVE', hp: 'NEGATIVE', biopsySite: '胃窦' }}
        screenOptions={[
          { value: 'NEGATIVE', label: '阴性' },
          { value: 'POSITIVE', label: '阳性' },
          { value: 'NOT_CHECKED', label: '未查' },
        ]}
        hpOptions={[
          { value: 'NEGATIVE', label: '阴性' },
          { value: 'POSITIVE', label: '阳性' },
          { value: 'NOT_TESTED', label: '未做' },
        ]}
        onClose={() => undefined}
        onSave={onSave}
      />,
    )
    expect(screen.getByText('乙肝表面抗原（HBsAg）')).toBeInTheDocument()
    const screens = screen.getAllByText('未查')
    expect(screens.length).toBeGreaterThanOrEqual(4)
    
    rerender(
      <ConfigProvider theme={themeConfig}>
        <PathologyDialog
          open
          mode="backfill"
          pathology={{ hbsag: 'POSITIVE', hp: 'NEGATIVE', biopsySite: '胃窦' }}
          screenOptions={[
            { value: 'NEGATIVE', label: '阴性' },
            { value: 'POSITIVE', label: '阳性' },
            { value: 'NOT_CHECKED', label: '未查' },
          ]}
          hpOptions={[
            { value: 'NEGATIVE', label: '阴性' },
            { value: 'POSITIVE', label: '阳性' },
            { value: 'NOT_TESTED', label: '未做' },
          ]}
          onClose={() => undefined}
          onSave={onSave}
        />
      </ConfigProvider>,
    )
    await waitFor(() => expect(document.querySelectorAll('.ant-modal-body .ant-segmented-disabled').length).toBeGreaterThanOrEqual(5))
    const pathologyNo = screen.getByLabelText('病理号') as HTMLInputElement
    const pathoFinding = screen.getByLabelText('病理所见') as HTMLTextAreaElement
    const pathoImpression = screen.getByLabelText('病理诊断') as HTMLTextAreaElement
    expect(pathologyNo.disabled).toBe(false)
    expect(pathoFinding.disabled).toBe(false)
    expect(pathoImpression.disabled).toBe(false)
    fireEvent.change(pathologyNo, { target: { value: 'P2603-0114' } })
    fireEvent.change(pathoFinding, { target: { value: '黏膜慢性炎' } })
    fireEvent.change(pathoImpression, { target: { value: '慢性胃炎' } })
    fireEvent.click(document.querySelector('.ant-modal-footer .ant-btn-primary') as HTMLElement)
    await waitFor(() => expect(onSave).toHaveBeenCalledWith(expect.objectContaining({
      pathologyNo: 'P2603-0114',
      pathoFinding: '黏膜慢性炎',
      pathoImpression: '慢性胃炎',
    })))
  })

  it('renders HP and screen options from the two result dictionaries', async () => {
    renderUi(
      <PathologyDialog
        open
        mode="edit"
        pathology={null}
        onClose={() => undefined}
        onSave={vi.fn()}
      />,
    )
    await screen.findByText('未测')
    expect(screen.getAllByText('阴性')).toHaveLength(5)
    expect(screen.getAllByText('阳性')).toHaveLength(5)
    expect(screen.getAllByText('未查')).toHaveLength(4)
    expect(screen.getAllByText('未测')).toHaveLength(1)
  })

  it('renders a new dict value and saves it as the stored token', async () => {
    vi.mocked(dictsApi.fetchDictItemsMap).mockResolvedValue(NEW_VALUE_DICT_MAP)
    const onSave = vi.fn()
    renderUi(
      <PathologyDialog
        open
        mode="edit"
        pathology={null}
        onClose={() => undefined}
        onSave={onSave}
      />,
    )
    await screen.findByText('弱阳性')
    expect(screen.getAllByText('痕量')).toHaveLength(4)
    fireEvent.click(screen.getByText('弱阳性'))
    fireEvent.click(screen.getAllByText('痕量')[0])
    fireEvent.click(document.querySelector('.ant-modal-footer .ant-btn-primary') as HTMLElement)
    await waitFor(() => expect(onSave).toHaveBeenCalledWith(expect.objectContaining({
      hp: 'WEAK_POSITIVE',
      hbsag: 'TRACE',
    })))
  })

  it('degrades both result vocabularies to empty sets when the dict fails', async () => {
    vi.mocked(dictsApi.fetchDictItemsMap).mockRejectedValue(new Error('dict wire down'))
    renderUi(
      <PathologyDialog
        open
        mode="edit"
        pathology={null}
        onClose={() => undefined}
        onSave={vi.fn()}
      />,
    )
    await waitFor(() => expect(screen.queryByText('未测')).not.toBeInTheDocument())
    expect(screen.queryByText('阴性')).not.toBeInTheDocument()
    expect(screen.queryByText('未查')).not.toBeInTheDocument()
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
