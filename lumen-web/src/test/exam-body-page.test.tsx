import { fireEvent, render, screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { ConfigProvider } from 'antd'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import ExamBodyPage from '@/pages/setting/exam-body'
import * as bodyApi from '@/api/exam-body'
import * as settingBodyMapApi from '@/api/setting-bodymap'
import type { BodyMapItem, LesionTagItem } from '@/api/setting-bodymap'
import { ApiError } from '@/api/client'
import type { BodyTreeNode } from '@/api/types'
import { useAuthStore } from '@/stores/auth'
import { themeConfig } from '@/theme'

/**
 * 检查部位 page (body-tree-unify task 2.1; spec delta `web-system-console`
 * § Exam Body Page): the group column retires - ONE tree from
 * `listExamBodies(modality)` covers the whole modality (former groups are
 * ordinary top-level nodes), the tool row carries 新建根部位 + the 检查类型
 * select + the 部位 keyword filter, every node carries 新建子部位/编辑/删除 and
 * a blocked delete surfaces the backend's message with the node kept. The 编辑
 * drawer's 上级部位 is a tree picker excluding the edited node's own subtree.
 * Api seam mocked (ruling 2026-11-05).
 */
vi.mock('@/api/exam-body')
vi.mock('@/api/setting-bodymap')
vi.mock('@/utils/dict-items', () => ({
  MODALITY_DICT_ID: 1024,
  TAG_COLOR_DICT_ID: 1038,
  dictItemsById: vi.fn(),
  resolveDictLabel: (items: { code: number; value: string }[], code: number) =>
    items.find((item) => item.code === code)?.value ?? String(code),
  resolveDictLabelByValue: (items: { value: string }[], value: string) =>
    items.find((item) => item.value === value)?.value ?? value,
}))

import * as dictUtils from '@/utils/dict-items'

const MODALITY_DICT = [
  { code: 1, value: 'CT' },
  { code: 2, value: 'MR' },
]

const TAG_COLOR_DICT = [
  { code: 103801, value: 'BLUE', tag: '蓝' },
  { code: 103802, value: 'GREEN', tag: '绿' },
  { code: 103803, value: 'AMBER', tag: '琥珀' },
  { code: 103804, value: 'CYAN', tag: '青' },
  { code: 103805, value: 'PURPLE', tag: '紫' },
  { code: 103806, value: 'GOLD', tag: '金' },
]

// The whole-modality forest - 胸部 is an ordinary top-level part node now.
const FOREST: BodyTreeNode[] = [
  {
    id: 9, modality: 'CT', upId: null, name: '胸部', code: 'XB',
    sort: 1, enable: 1, remark: null, children: [
      { id: 10, modality: 'CT', upId: 9, name: '肺', code: 'XB-F', sort: 2, enable: 1, remark: '含左肺与右肺', children: [] },
    ],
  },
  // second root - the prune-to-match filter must drop it on a 肺 keyword
  { id: 11, modality: 'CT', upId: null, name: '腹', code: 'WB', sort: 3, enable: 1, remark: null, children: [] },
]

const CHEST_TAG: LesionTagItem = {
  id: 201, bodyId: 9, tagName: '肺门', tagColor: 'GREEN',
  coordX: 42.5, coordY: 31.2, sortNo: 1,
}
const CHEST_MAP: BodyMapItem = {
  id: 101, bodyId: 9, bodyName: '胸部', imageUrl: '/profile/chest.png',
  updateTime: '2026-12-30 10:00', tags: [CHEST_TAG],
}

function renderPage() {
  return render(
    <ConfigProvider theme={themeConfig}>
      <ExamBodyPage />
    </ConfigProvider>,
  )
}

beforeEach(() => {
  vi.clearAllMocks()
  vi.mocked(dictUtils.dictItemsById).mockImplementation(async (catalId: number) => {
    if (catalId === dictUtils.MODALITY_DICT_ID) return MODALITY_DICT
    if (catalId === dictUtils.TAG_COLOR_DICT_ID) return TAG_COLOR_DICT
    return []
  })
  useAuthStore.getState().setSession({
    perms: [
      'setting:body:list', 'setting:body:create', 'setting:body:update', 'setting:body:delete',
      'setting:bodymap:list', 'setting:bodymap:create', 'setting:bodymap:update', 'setting:bodymap:delete',
    ],
  })
  vi.mocked(bodyApi.listExamBodies).mockResolvedValue(FOREST)
  vi.mocked(settingBodyMapApi.listBodyMaps).mockResolvedValue([CHEST_MAP])
  vi.mocked(settingBodyMapApi.upsertBodyMap).mockResolvedValue(true)
  vi.mocked(settingBodyMapApi.removeBodyMap).mockResolvedValue(true)
  vi.mocked(settingBodyMapApi.createLesionTag).mockResolvedValue(CHEST_TAG)
  vi.mocked(settingBodyMapApi.updateLesionTag).mockResolvedValue(CHEST_TAG)
  vi.mocked(settingBodyMapApi.deleteLesionTag).mockResolvedValue(true)
  vi.mocked(bodyApi.createExamBody).mockResolvedValue(11)
  vi.mocked(bodyApi.updateExamBody).mockResolvedValue(true)
  vi.mocked(bodyApi.deleteExamBody).mockResolvedValue(true)
})

describe('exam body page - body map modal', () => {
  const modalByTitle = (title: string | RegExp | HTMLElement) =>
    (title instanceof HTMLElement ? title : screen.getByText(title)).closest('.ant-modal') as HTMLElement
  // Entry rides the EDIT drawer (user ruling 2026-12-30): 编辑 row action →
  // drawer's 示意图配置 → the 720 modal. A created body has no id to map yet.
  const openMapModal = async (user: ReturnType<typeof userEvent.setup>, rowName: string) => {
    const row = screen.getByText(rowName).closest('tr') as HTMLElement
    await user.click(within(row).getByRole('button', { name: '编辑' }))
    const bodyDrawer = screen.getByText('编辑部位').closest('.ant-drawer') as HTMLElement
    await user.click(within(bodyDrawer).getByRole('button', { name: '示意图配置' }))
    return modalByTitle(screen.getByText(/^部位示意图$/, { selector: '.ant-modal-title' }))
  }
  const tagModal = () =>
    screen.getByText(/^(新增|编辑)标签$/, { selector: '.ant-modal-title' }).closest('.ant-modal') as HTMLElement
  const mockPickerRect = (picker: HTMLElement) => {
    vi.spyOn(picker, 'getBoundingClientRect').mockReturnValue({
      x: 0, y: 0, left: 0, top: 0, right: 200, bottom: 200, width: 200, height: 200, toJSON: () => ({}),
    } as DOMRect)
  }

  it('opens the modal from the edit drawer and renders genuine empty faces', async () => {
    const user = userEvent.setup()
    vi.mocked(settingBodyMapApi.listBodyMaps).mockResolvedValue([])
    renderPage()
    await screen.findByText('腹')

    const modal = await openMapModal(user, '腹')
    expect(settingBodyMapApi.listBodyMaps).toHaveBeenCalledWith('CT')
    expect(within(modal).getByText('暂无底图')).toBeInTheDocument()
    expect(within(modal).getByText('暂无标签')).toBeInTheDocument()
    expect(within(modal).getByRole('button', { name: '上传底图' })).toBeInTheDocument()
  })

  it('uploads an empty body base map and refreshes the configured map', async () => {
    const user = userEvent.setup()
    const abdomenMap: BodyMapItem = {
      id: 102, bodyId: 11, bodyName: '腹', imageUrl: '/profile/abdomen.png',
      updateTime: '2026-12-30 11:00', tags: [],
    }
    let mapLoad = 0
    vi.mocked(settingBodyMapApi.listBodyMaps).mockImplementation(async () => {
      mapLoad += 1
      return mapLoad === 1 ? [] : [abdomenMap]
    })
    renderPage()
    await screen.findByText('腹')

    const modal = await openMapModal(user, '腹')
    const input = modal.querySelector('input[type="file"]') as HTMLInputElement
    const file = new File(['base'], 'abdomen.png', { type: 'image/png' })
    fireEvent.change(input, { target: { files: [file] } })

    await waitFor(() => {
      expect(settingBodyMapApi.upsertBodyMap).toHaveBeenCalledWith(11, file)
    })
    await waitFor(() => {
      expect(within(modal).getByAltText('腹')).toBeInTheDocument()
    })
  })

  it('removes only the base map, drops the timestamp echo and keeps the tags listed', async () => {
    const user = userEvent.setup()
    let mapLoad = 0
    vi.mocked(settingBodyMapApi.listBodyMaps).mockImplementation(async () => {
      mapLoad += 1
      return mapLoad === 1
        ? [CHEST_MAP]
        : [{ ...CHEST_MAP, imageUrl: null }]
    })
    renderPage()
    await screen.findByText('肺')

    const modal = await openMapModal(user, '胸部')
    await waitFor(() => {
      expect(within(modal).getByAltText('胸部')).toBeInTheDocument()
    })
    expect(within(modal).queryByText(CHEST_MAP.updateTime ?? '')).toBeNull()

    await user.click(within(modal).getByRole('button', { name: '移除底图' }))
    await user.click(document.querySelector('.ant-popconfirm .ant-btn-primary') as HTMLElement)
    await waitFor(() => {
      expect(settingBodyMapApi.removeBodyMap).toHaveBeenCalledWith(9)
    })
    await waitFor(() => {
      expect(within(modal).getByText('暂无底图')).toBeInTheDocument()
    })
    expect(within(modal).getByText('肺门')).toBeInTheDocument()
  })

  it('renders the tag-color dictionary as ordered offset-ring swatches with no red', async () => {
    const user = userEvent.setup()
    renderPage()
    await screen.findByText('肺')

    const modal = await openMapModal(user, '胸部')
    await within(modal).findByAltText('胸部')
    await user.click(within(modal).getByRole('button', { name: /新增标签/ }))
    const tagForm = tagModal()
    await within(tagForm).findByLabelText('标签名称')

    const swatches = Array.from(tagForm.querySelectorAll('button[aria-pressed]')) as HTMLElement[]
    expect(swatches.map((swatch) => swatch.getAttribute('aria-label'))).toEqual([
      '蓝', '绿', '琥珀', '青', '紫', '金',
    ])
    expect(within(tagForm).queryByRole('button', { name: '红' })).toBeNull()
    expect(swatches[0].getAttribute('aria-pressed')).toBe('true')
  })

  it('creates a tag with a new dictionary color', async () => {
    const user = userEvent.setup()
    renderPage()
    await screen.findByText('肺')

    const modal = await openMapModal(user, '胸部')
    await within(modal).findByAltText('胸部')
    await user.click(within(modal).getByRole('button', { name: /新增标签/ }))
    const tagForm = tagModal()

    await user.type(within(tagForm).getByLabelText('标签名称'), '肺尖')
    await user.click(within(tagForm).getByRole('button', { name: '青' }))
    const picker = within(tagForm).getByTestId('tag-coordinate-picker') as HTMLElement
    mockPickerRect(picker)
    fireEvent.click(picker, { clientX: 100, clientY: 50 })
    await user.type(within(tagForm).getByLabelText('排序'), '{backspace}3')
    await user.click(within(tagForm).getByRole('button', { name: /^保\s*存$/ }))

    await waitFor(() => {
      expect(settingBodyMapApi.createLesionTag).toHaveBeenCalledWith(expect.objectContaining({
        bodyId: 9, tagName: '肺尖', tagColor: 'CYAN', coordX: 50, coordY: 25, sortNo: 3,
      }))
    })
  })

  it('degrades the palette to one neutral face when the dictionary fails', async () => {
    const user = userEvent.setup()
    vi.mocked(dictUtils.dictItemsById).mockImplementation(async (catalId: number) => {
      if (catalId === dictUtils.MODALITY_DICT_ID) return MODALITY_DICT
      return []
    })
    renderPage()
    await screen.findByText('肺')

    const modal = await openMapModal(user, '胸部')
    await within(modal).findByAltText('胸部')
    await user.click(within(modal).getByRole('button', { name: /新增标签/ }))
    const tagForm = tagModal()
    await within(tagForm).findByLabelText('标签名称')

    const swatches = Array.from(tagForm.querySelectorAll('button[aria-pressed]')) as HTMLElement[]
    expect(swatches).toHaveLength(1)
    expect(swatches[0].getAttribute('aria-label')).toBe('中性')
    expect(within(tagForm).queryByRole('button', { name: '蓝' })).toBeNull()
  })

  it('creates a tag through the tag modal with a click-picked percentage coordinate', async () => {
    const user = userEvent.setup()
    renderPage()
    await screen.findByText('肺')

    const modal = await openMapModal(user, '胸部')
    await within(modal).findByAltText('胸部')
    await user.click(within(modal).getByRole('button', { name: /新增标签/ }))
    const tagForm = tagModal()
    // the editor modal keeps its own picker; the tag modal carries its own
    expect(within(modal).getByTestId('coordinate-picker')).toBeInTheDocument()
    expect(within(tagForm).getByTestId('tag-coordinate-picker')).toBeInTheDocument()

    await user.type(within(tagForm).getByLabelText('标签名称'), '肺尖')
    await user.click(within(tagForm).getByRole('button', { name: '蓝' }))
    const picker = within(tagForm).getByTestId('tag-coordinate-picker') as HTMLElement
    mockPickerRect(picker)
    fireEvent.click(picker, { clientX: 100, clientY: 50 })
    await user.type(within(tagForm).getByLabelText('排序'), '{backspace}3')
    // antd auto-inserts a space between two CJK button glyphs -> 保 存
    await user.click(within(tagForm).getByRole('button', { name: /^保\s*存$/ }))

    await waitFor(() => {
      expect(settingBodyMapApi.createLesionTag).toHaveBeenCalledWith(expect.objectContaining({
        bodyId: 9, tagName: '肺尖', tagColor: 'BLUE', coordX: 50, coordY: 25, sortNo: 3,
      }))
    })
    expect(within(tagForm).queryByRole('button', { name: '红' })).toBeNull()
  })

  it('edits an existing tag through the tag modal', async () => {
    const user = userEvent.setup()
    renderPage()
    await screen.findByText('肺')

    const modal = await openMapModal(user, '胸部')
    await user.click(await within(modal).findByRole('button', { name: '编辑' }))
    const tagForm = tagModal()
    const nameInput = await within(tagForm).findByLabelText('标签名称')
    expect((nameInput as HTMLInputElement).value).toBe('肺门')

    await user.clear(nameInput)
    await user.type(nameInput, '肺门改')
    const picker = within(tagForm).getByTestId('tag-coordinate-picker') as HTMLElement
    mockPickerRect(picker)
    fireEvent.click(picker, { clientX: 50, clientY: 100 })
    await user.click(within(tagForm).getByRole('button', { name: '琥珀' }))
    await user.click(within(tagForm).getByRole('button', { name: /^保\s*存$/ }))

    await waitFor(() => {
      expect(settingBodyMapApi.updateLesionTag).toHaveBeenCalledWith(201, expect.objectContaining({
        bodyId: 9, tagName: '肺门改', tagColor: 'AMBER', coordX: 25, coordY: 50, sortNo: 1,
      }))
    })
  })

  it('repositions a selected tag by clicking the base map', async () => {
    const user = userEvent.setup()
    renderPage()
    await screen.findByText('肺')

    const modal = await openMapModal(user, '胸部')
    await within(modal).findByAltText('胸部')
    const tagRow = within(modal).getByText('肺门').closest('tr') as HTMLElement
    await user.click(within(tagRow).getByText('肺门'))
    const picker = within(modal).getByTestId('coordinate-picker') as HTMLElement
    mockPickerRect(picker)
    fireEvent.click(picker, { clientX: 60, clientY: 40 })

    await waitFor(() => {
      expect(settingBodyMapApi.updateLesionTag).toHaveBeenCalledWith(201, expect.objectContaining({
        bodyId: 9, tagName: '肺门', tagColor: 'GREEN', coordX: 30, coordY: 20, sortNo: 1,
      }))
    })
  })

  it('deletes a tag from the modal after confirmation', async () => {
    const user = userEvent.setup()
    renderPage()
    await screen.findByText('肺')

    const modal = await openMapModal(user, '胸部')
    await user.click(await within(modal).findByRole('button', { name: '删除' }))
    await user.click(document.querySelector('.ant-popconfirm .ant-btn-primary') as HTMLElement)

    await waitFor(() => {
      expect(settingBodyMapApi.deleteLesionTag).toHaveBeenCalledWith(201)
    })
  })
})

describe('exam body page - tree editor', () => {
  it('loads the WHOLE-modality forest and renders it expanded by default', async () => {
    renderPage()
    await screen.findByText('肺')
    const table = screen.getByRole('columnheader', { name: '编码' }).closest('table') as HTMLElement

    expect(bodyApi.listExamBodies).toHaveBeenCalledWith('CT')
    expect(within(table).getByText('XB')).toBeTruthy()

    // the parent row carries the caret, opened (controlled expand-all); leaves
    // carry NO toggle - the spacer keeps the indent
    const chestRow = within(table).getByText('XB').closest('tr') as HTMLElement
    const expand = chestRow.querySelector('button[data-tree-toggle]') as HTMLElement
    expect(expand).not.toBeNull()
    expect(expand.getAttribute('aria-expanded')).toBe('true')
    expect(screen.getByText('肺').closest('tr')!.querySelector('button[data-tree-toggle]')).toBeNull()

    // the hierarchy IS the parent read - no 上级部位 column
    expect(within(table).queryByRole('columnheader', { name: '上级部位' })).toBeNull()
  })

  it('creating a ROOT body saves with upId null and refetches the forest in place', async () => {
    const user = userEvent.setup()
    renderPage()
    await screen.findByText('肺')
    vi.mocked(bodyApi.listExamBodies).mockClear()

    await user.click(screen.getByRole('button', { name: /新建根部位/ }))
    await user.type(await screen.findByLabelText('部位'), '纵隔')
    await user.click(screen.getByRole('button', { name: /保 存|保存/ }))

    await waitFor(() => {
      expect(bodyApi.createExamBody).toHaveBeenCalledWith(
        expect.objectContaining({ modality: 'CT', upId: null, name: '纵隔' }),
      )
    })
    const payload = vi.mocked(bodyApi.createExamBody).mock.calls[0]?.[0] as unknown as Record<string, unknown>
    expect(payload).not.toHaveProperty('groupId')
    await waitFor(() => {
      expect(bodyApi.listExamBodies).toHaveBeenCalledWith('CT')
    })
  })

  it('creating a CHILD body presets the row as parent and saves with its upId', async () => {
    const user = userEvent.setup()
    renderPage()
    await screen.findByText('肺')

    const chestRow = screen.getByText('XB').closest('tr') as HTMLElement
    await user.click(within(chestRow).getByRole('button', { name: '新建子部位' }))
    await user.type(await screen.findByLabelText('部位'), '食管')
    await user.click(screen.getByRole('button', { name: /保 存|保存/ }))

    await waitFor(() => {
      expect(bodyApi.createExamBody).toHaveBeenCalledWith(
        expect.objectContaining({ modality: 'CT', upId: 9, name: '食管' }),
      )
    })
  })

  it('a blocked node delete surfaces the backend reason and keeps the node', async () => {
    const user = userEvent.setup()
    vi.mocked(bodyApi.deleteExamBody).mockRejectedValue(
      new ApiError('A0400', '该部位下仍有 1 个子部位，请先删除子部位'),
    )
    renderPage()
    await screen.findByText('肺')

    const chestRow = screen.getByText('XB').closest('tr') as HTMLElement
    await user.click(within(chestRow).getByRole('button', { name: '删除' }))
    const confirm = await screen.findByRole('tooltip')
    await user.click(within(confirm).getByRole('button', { name: /确\s*定|OK/ }))

    await screen.findByText('该部位下仍有 1 个子部位，请先删除子部位')
    expect(screen.getByText('XB')).toBeTruthy()
  })

  it('filters by 部位 keyword: hits keep their ancestor chain, no-hit empties the tree', async () => {
    const user = userEvent.setup()
    renderPage()
    await screen.findByText('肺')
    const table = screen.getByRole('columnheader', { name: '编码' }).closest('table') as HTMLElement

    await user.type(screen.getByLabelText('部位模糊查询'), '肺')
    await user.click(screen.getByRole('button', { name: /查\s*询|查询/ }))
    expect(within(table).getByText('肺')).toBeTruthy()
    expect(within(table).getByText('XB')).toBeTruthy()
    expect(within(table).queryByText('腹')).toBeNull()

    await user.clear(screen.getByLabelText('部位模糊查询'))
    await user.type(screen.getByLabelText('部位模糊查询'), '骨')
    await user.click(screen.getByRole('button', { name: /查\s*询|查询/ }))
    expect(within(table).queryByText('肺')).toBeNull()
    expect(within(table).queryByText('XB')).toBeNull()
  })

  it('carries the refresh affordance in the 操作 header and re-fetches the whole forest', async () => {
    const user = userEvent.setup()
    renderPage()
    await screen.findByText('肺')
    const table = screen.getByRole('columnheader', { name: '编码' }).closest('table') as HTMLElement

    const refresh = within(table).getByRole('button', { name: '刷新列表' })
    expect(within(refresh.closest('th') as HTMLElement).getByText('操作')).toBeTruthy()

    vi.mocked(bodyApi.listExamBodies).mockClear()
    await user.click(refresh)
    await waitFor(() => {
      expect(bodyApi.listExamBodies).toHaveBeenCalledWith('CT')
    })
  })

  it('renders 新建子部位 with the plus glyph, 删除 with the delete glyph', async () => {
    renderPage()
    await screen.findByText('肺')

    const lungRow = screen.getByText('肺').closest('tr') as HTMLElement
    expect(
      within(lungRow).getByRole('button', { name: '新建子部位' }).querySelector('.anticon-plus'),
    ).not.toBeNull()
    expect(
      within(lungRow).getByRole('button', { name: '编辑' }).querySelector('.anticon-edit'),
    ).not.toBeNull()
    expect(
      within(lungRow).getByRole('button', { name: '删除' }).querySelector('.anticon-delete'),
    ).not.toBeNull()
  })
})

describe('exam body page - body drawer', () => {
  it('edits echo the row and PUT the null-aware surface without groupId', async () => {
    const user = userEvent.setup()
    renderPage()
    await screen.findByText('肺')

    const lungRow = screen.getByText('肺').closest('tr') as HTMLElement
    await user.click(within(lungRow).getByRole('button', { name: '编辑' }))
    const nameInput = await screen.findByLabelText('部位')
    expect((nameInput as HTMLInputElement).value).toBe('肺')

    await user.clear(nameInput)
    await user.type(nameInput, '肺改')
    await user.click(screen.getByRole('button', { name: /保 存|保存/ }))

    await waitFor(() => {
      expect(bodyApi.updateExamBody).toHaveBeenCalledWith(
        10,
        expect.objectContaining({ modality: 'CT', name: '肺改', upId: 9 }),
      )
    })
    const payload = vi.mocked(bodyApi.updateExamBody).mock.calls[0]?.[1] as unknown as Record<string, unknown>
    expect(payload).not.toHaveProperty('groupId')
  })

  it('the 上级部位 picker is a TREE excluding the edited node\'s own subtree', async () => {
    const user = userEvent.setup()
    renderPage()
    await screen.findByText('肺')

    const chestRow = screen.getByText('XB').closest('tr') as HTMLElement
    await user.click(within(chestRow).getByRole('button', { name: '编辑' }))
    await user.click(await screen.findByLabelText('上级部位'))

    const dropdown = document.querySelector('.ant-select-dropdown') as HTMLElement
    expect(within(dropdown).getByText('腹')).toBeTruthy()
    // the edited node and its descendants drop as one subtree
    expect(within(dropdown).queryByText('胸部')).toBeNull()
    expect(within(dropdown).queryByText('肺')).toBeNull()
  })

  it('maintains the device field (exam-body-device-field-cleanup)', async () => {
    const user = userEvent.setup()
    const withDevice: BodyTreeNode = {
      id: 12, modality: 'CT', upId: null, name: '甲状腺', code: 'JZX',
      deviceBodyPart: 'THYROID', sort: 4, enable: 1, remark: null,
      children: [],
    }
    vi.mocked(bodyApi.listExamBodies).mockResolvedValue([
      { ...FOREST[0], children: [...FOREST[0].children, withDevice] },
      { ...FOREST[1], remark: '备注-腹' },
    ])
    renderPage()
    await screen.findByText('甲状腺')

    const thyroidRow = screen.getByText('甲状腺').closest('tr') as HTMLElement
    expect(within(thyroidRow).getByText('THYROID')).toBeInTheDocument()
    const plainRow = screen.getByText('腹').closest('tr') as HTMLElement
    expect(within(plainRow).queryByText('—')).not.toBeInTheDocument()

    await user.click(within(thyroidRow).getByRole('button', { name: '编辑' }))
    const tokenInput = await screen.findByLabelText('部位token')
    expect((tokenInput as HTMLInputElement).value).toBe('THYROID')
    await user.clear(tokenInput)
    await user.type(tokenInput, 'NECK')
    await user.click(screen.getByRole('button', { name: /保 存|保存/ }))
    await waitFor(() => {
      expect(bodyApi.updateExamBody).toHaveBeenCalledWith(
        12,
        expect.objectContaining({ deviceBodyPart: 'NECK' }),
      )
    })
  })
})

describe('exam body page - list polish (2026-11-16/17)', () => {
  const table = () => screen.getByRole('columnheader', { name: '编码' }).closest('table') as HTMLElement

  it('centers 编码, keeps 部位 / 备注 default alignment prose, drops 排序 and 创建时间', async () => {
    renderPage()
    await screen.findByText('肺')
    const bodiesTable = table()

    expect(within(bodiesTable).getByRole('columnheader', { name: '编码' })).toHaveStyle({
      textAlign: 'center',
    })
    expect(within(bodiesTable).queryByRole('columnheader', { name: '创建时间' })).toBeNull()
    expect(within(bodiesTable).getByRole('columnheader', { name: '部位' })).toHaveStyle({
      textAlign: 'center',
    })
    expect(within(bodiesTable).getByRole('columnheader', { name: '备注' })).toHaveStyle({
      textAlign: 'center',
    })
    expect(within(bodiesTable).queryByRole('columnheader', { name: '排序' })).toBeNull()

    expect(within(bodiesTable).getByText('含左肺与右肺')).toBeTruthy()
    const lungRow = screen.getByText('肺').closest('tr') as HTMLElement
    expect(within(lungRow).getByText('XB-F').closest('td')).toHaveStyle({ textAlign: 'center' })
  })

  it('hides 新建根部位/新建子部位 without setting:body:create', async () => {
    useAuthStore.getState().setSession({ perms: ['setting:body:list'] })
    renderPage()
    await screen.findByText('肺')

    expect(screen.queryByRole('button', { name: /新建根部位/ })).toBeNull()
    expect(screen.queryByRole('button', { name: '新建子部位' })).toBeNull()
  })
})
