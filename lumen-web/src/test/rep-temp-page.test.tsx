import { render, screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { ConfigProvider } from 'antd'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import RepTemplatePage from '@/pages/setting/rep-template'
import * as tempApi from '@/api/rep-temp'
import * as examBodyApi from '@/api/exam-body'
import { ApiError } from '@/api/client'
import type { BodyTreeNode, Page, RepTemp, RepTempNode } from '@/api/types'
import { useAuthStore } from '@/stores/auth'
import { themeConfig } from '@/theme'

/**
 * 报告模板 page (exam-setting-web task 6.1; spec delta `web-system-console`
 * § Report Template Page). TWO typed drawers (2026-11-18 ruling - the mixed
 * 目录/模板 flag drawer is gone): the left 新建目录 / tree 新建子目录 /
 * 编辑目录 route to the DIRECTORY drawer (目录名称 only), and the right-pane
 * 添加模板 / right-table 编辑 route to the WIDE TEMPLATE DRAWER (目录 echo + 名称/影像学表现/
 * 影像意见 under the selected directory). The DIRECTORY drawer carries a
 * 上级 select (无 = 顶层): the left 新建目录 button prefills the selected
 * directory (top-level when none fits), the tree 新建子目录 prebinds its
 * node, and editing can MOVE a directory - self + subtree drop from the
 * options (a parent-under-own-descendant move cycles both out of the server's
 * tree render). The left tree renders DIRECTORIES ONLY
 * (rep-temp-tree-dirs-only-web 2026-11-20): template leaves never render on
 * the left - a tree-side template edit would PUT content-blind (the tree node
 * carries no finding/impression and the backend update is full-replace), so
 * template edits/deletes live in the right table where the full row is
 * loaded. The
 * 公共/个人 Segmented threads scope `type` into EVERY call and reloads both
 * panes; the server keeps private rows owner-scoped. Structured-content delta
 * (2026-11-18): the template drawer is DUAL-FORM (类型 radio (2026-11-20 ex-Select) - 简单模板/分节模板;
 * 2026-11-19 rename+restyle ex-模板形态 radio, fixed 960 width) with section
 * cards serializing content jsonb — content v3 since rep-temp-content-v3
 * (2026-12-03): sections carry name + measures ONLY, the 影像学表现/影像意见
 * pair inputs ride BOTH modes at the drawer top reading the finding/impression
 * COLUMNS (D1 互斥 retired), edits backfill the sections from the row's
 * content and the pair from the columns, conversions map NOTHING
 * (分节→简单 still refused), and the right table's 意见 cell reads the
 * impression column for all rows.
 * Scope-keyed perms delta (rep-temp-scope-perms 2026-11-19): the Segmented
 * 公共 option needs `setting:temp:public:list`, the default scope is lazy
 * (个人 without it), and every action consults the CURRENT scope's family -
 * the legacy fixtures grant BOTH families (dual-family users, behavior
 * unchanged); the trimmed-permission cases live in the last describe block.
 * Api seam mocked (ruling 2026-11-05).
 */
vi.mock('@/api/rep-temp')
vi.mock('@/api/exam-body')
vi.mock('@/utils/dict-items', () => ({
  MODALITY_DICT_ID: 1024,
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

const PUBLIC_TREE: RepTempNode[] = [
  {
    id: 31, name: '呼吸系统', flag: 0, upId: null,
    bodyId: 7, bodyName: '肺',
    children: [
      { id: 32, name: '肺结节随访', flag: 1, upId: 31, children: [] },
    ],
  },
  {
    id: 33, name: '心血管系统', flag: 0, upId: null, children: [
      { id: 35, name: '心律失常', flag: 0, upId: 33, children: [] },
    ],
  },
]
const PRIVATE_TREE: RepTempNode[] = [
  {
    id: 41, name: '我的短语', flag: 0, upId: null, children: [
      { id: 42, name: '我的肺结节', flag: 1, upId: 41, children: [] },
    ],
  },
]

const PUBLIC_TEMP: RepTemp = {
  id: 32, type: 1, ownerUid: null, modality: 'CT', flag: 1, upId: 31,
  name: '肺结节随访', finding: '右肺上叶见磨玻璃结节影…', impression: '建议随访。',
  content: null,
  createTime: '2026-11-12 10:00:00',
}

function pageFixture(records: RepTemp[], total = records.length): Page<RepTemp> {
  return { records, total, size: 20, current: 1, pages: 1 }
}

/** Structured row (delta 2026-11-18; v3 content since rep-temp-content-v3): 2 sections /
 * 5 range measures — sections carry name + measures only; the pair rides the
 * finding/impression COLUMNS (D1 互斥 retired). */
const STRUCTURED_TEMP: RepTemp = {
  id: 36, type: 1, ownerUid: null, modality: 'CT', flag: 1, upId: 31,
  name: '心脏超声', finding: '左房增大。', impression: '先随访后复查。',
  content: {
    version: 3,
    sections: [
      {
        name: '心腔', measures: [
          { code: null, label: '左房内径', unit: 'mm', normal: { kind: 'range', min: 19, max: 40 } },
          { code: 'AO', label: '主动脉根部内径', unit: 'mm', normal: { kind: 'range', min: 20, max: 37 } },
        ],
      },
      {
        name: '心功能', measures: [
          { code: 'EF', label: '射血分数', unit: '%', normal: { kind: 'range', min: 50, max: 75 } },
          { code: 'FS', label: '短轴缩短率', unit: '%', normal: { kind: 'range', min: 25, max: 45 } },
          { code: 'SV', label: '每搏输出量', unit: 'ml', normal: { kind: 'range', min: 55, max: 90 } },
        ],
      },
    ],
  },
  createTime: '2026-11-18 09:00:00',
}

/** Override the paged rows under directory 31 (structured-row scenarios). */
function mockPageRows(rows: RepTemp[]) {
  vi.mocked(tempApi.pageRepTemps).mockImplementation(async (query: { upId: number }) =>
    query.upId === 31 ? pageFixture(rows) : pageFixture([]),
  )
}

/** The open template drawer's wrapper carries the FIXED inline width (960, 2026-11-19
 * ruling - the 类型 select never resizes it). */
function drawerWrapper(): HTMLElement {
  const wrapper = screen.getByRole('dialog').closest('.ant-drawer-content-wrapper') as HTMLElement
  expect(wrapper).toBeTruthy()
  return wrapper
}

/** The 类型 radio group's shown value (ux-polish follow-up 2026-11-20: the
 * dropdown returned to a single-select radio per user ruling — the checked
 * radio's value maps back to its label for the label-style assertions). */
function shownTemplateType(): string | null {
  // The mode-switch confirm dialog can STAY in the DOM after closing (rc-motion
  // never fires transitionend under jsdom) - the drawer is always the FIRST
  // dialog node (mounted before any confirm), so query within it, not the
  // ambiguous single-dialog `screen.getByRole('dialog')`.
  const drawer = screen.getAllByRole('dialog')[0]
  const checked = drawer.querySelector('input[type=radio]:checked') as
    | HTMLInputElement
    | null
  if (!checked) return null
  return checked.value === 'structured' ? '分节模板' : '简单模板'
}

/** Switch the template drawer's 类型 radio group: a plain antd Radio click (the
 * input is directly clickable, unlike Segmented's pointer-events:none input). */
async function pickTemplateType(user: ReturnType<typeof userEvent.setup>, label: string) {
  await user.click(within(screen.getByRole('dialog')).getByRole('radio', { name: label }))
}

/** Switch a measure row's 正常范围类型 select (kind dropdown, user ruling
 * 2026-11-20 ex-Segmented): open the row's named combobox, then click the
 * matching option row (`.at(-1)` because antd keeps the previous dropdown in
 * the DOM while it animates closed; option titles 区间/文本 are unique - the
 * drawer's 类型 select offers 简单模板/分节模板). */
async function pickNormalKind(user: ReturnType<typeof userEvent.setup>, scope: HTMLElement, label: string, index = 0) {
  await user.click(within(scope).getAllByRole('combobox', { name: '正常范围类型' })[index])
  const option = await waitFor(() => {
    const els = Array.from(document.querySelectorAll(`.ant-select-item-option[title="${label}"]`))
    if (els.length === 0) throw new Error(`normal kind option ${label} not found`)
    return els.at(-1) as HTMLElement
  })
  await user.click(option)
}

function renderPage() {
  return render(
    <ConfigProvider theme={themeConfig}>
      <RepTemplatePage />
    </ConfigProvider>,
  )
}

beforeEach(() => {
  vi.clearAllMocks()
  vi.mocked(dictUtils.dictItemsById).mockImplementation(async (catalId: number) => {
    if (catalId === dictUtils.MODALITY_DICT_ID) return MODALITY_DICT
    return []
  })
  useAuthStore.getState().setSession({
    // Dual-family user (rep-temp-scope-perms 2026-11-19): the legacy cases run
    // with BOTH families granted - the base four strings plus the four public
    // variants - so the scope-keyed actions and the lazy 公共 default behave
    // exactly as before the ruling (enrichment, not weakening).
    perms: [
      'setting:temp:list', 'setting:temp:create', 'setting:temp:update', 'setting:temp:delete',
      'setting:temp:public:list', 'setting:temp:public:create', 'setting:temp:public:update', 'setting:temp:public:delete',
    ],
  })
  vi.mocked(tempApi.repTempTree).mockImplementation(async (_modality, type) =>
    type === 2 ? PRIVATE_TREE : PUBLIC_TREE,
  )
  vi.mocked(tempApi.pageRepTemps).mockImplementation(
    async (query: { type: number; upId: number }) => {
      // Arg-aware: the private scope only serves the private tree's node 41.
      if (query.type === 2 && query.upId === 41) {
        return pageFixture([
          { ...PUBLIC_TEMP, id: 42, type: 2, ownerUid: 990001, upId: 41, name: '我的肺结节' },
        ])
      }
      if (query.type === 1 && query.upId === 31) return pageFixture([PUBLIC_TEMP])
      return pageFixture([])
    },
  )
  vi.mocked(tempApi.createRepTemp).mockResolvedValue(50)
  vi.mocked(tempApi.updateRepTemp).mockResolvedValue(true)
  vi.mocked(tempApi.deleteRepTemp).mockResolvedValue(true)
  // the directory drawer's body tree picker defaults to an empty forest
  vi.mocked(examBodyApi.listExamBodies).mockResolvedValue([])
})

describe('report template page - scope tabs', () => {
  it('loads the public tree + files on mount with type=1', async () => {
    renderPage()
    await screen.findByText('肺结节随访')

    expect(tempApi.repTempTree).toHaveBeenCalledWith('CT', 1)
    expect(tempApi.pageRepTemps).toHaveBeenCalledWith(
      expect.objectContaining({ type: 1, modality: 'CT', upId: 31 }),
    )
    expect(screen.getByText('呼吸系统')).toBeTruthy()
  })

  it('switching to the 个人 tab reloads BOTH panes with type=2', async () => {
    const user = userEvent.setup()
    renderPage()
    await screen.findByText('肺结节随访')
    vi.mocked(tempApi.repTempTree).mockClear()
    vi.mocked(tempApi.pageRepTemps).mockClear()

    // 2026-11-18 ruling: the 公共/个人 scope switch is a Segmented control
    // (radio options, exam-body aside alignment) - no button pair anymore.
    // Segmented's radio input is pointer-events:none - the click lands on the
    // wrapping label (label activation drives the change event).
    expect(screen.queryByRole('button', { name: '个人' })).toBeNull()
    await user.click(screen.getByRole('radio', { name: '个人' }).closest('label') as HTMLElement)

    await screen.findAllByText('我的肺结节')
    expect(tempApi.repTempTree).toHaveBeenCalledWith('CT', 2)
    // The right pane selects the private tree's first node and pages under it.
    await waitFor(() => {
      expect(tempApi.pageRepTemps).toHaveBeenCalledWith(
        expect.objectContaining({ type: 2, upId: 41 }),
      )
    })
    expect(screen.queryByText('肺结节随访')).toBeNull()
  })
})

describe('report template page - directory drawer', () => {
  it('新建目录 opens with the 上级 select prefilled to the selected directory', async () => {
    const user = userEvent.setup()
    renderPage()
    await screen.findByText('呼吸系统')

    await user.click(screen.getByRole('button', { name: /新建目录$/ }))
    const drawer = screen.getByRole('dialog')
    expect(within(drawer).getByText('新建目录')).toBeTruthy()
    // The mount auto-selects the first node (呼吸系统, a directory) - the
    // button lands the new directory under it; clearing the select (无) goes
    // top-level. No 节点类型 radio, no content fields.
    expect(within(drawer).getByText('呼吸系统')).toBeTruthy()
    expect(within(drawer).getByLabelText('目录名称')).toBeTruthy()
    expect(within(drawer).queryByLabelText('影像学表现')).toBeNull()
    expect(within(drawer).queryByLabelText('影像意见')).toBeNull()
    expect(within(drawer).queryByRole('radio')).toBeNull()
  })

  it('saving a directory under the selected parent POSTs flag=0 with its id', async () => {
    const user = userEvent.setup()
    renderPage()
    await screen.findByText('呼吸系统')

    await user.click(screen.getByRole('button', { name: /新建目录$/ }))
    const drawer = screen.getByRole('dialog')
    await user.type(within(drawer).getByLabelText('目录名称'), '头颈部')
    await user.click(within(drawer).getByRole('button', { name: /保 存|保存/ }))

    await waitFor(() => {
      expect(tempApi.createRepTemp).toHaveBeenCalledWith(
        expect.objectContaining({
          type: 1, modality: 'CT', flag: 0, upId: 31, name: '头颈部',
          finding: null, impression: null,
        }),
      )
    })
  })

  it('an empty tree opens the drawer at 顶层 and POSTs upId=null', async () => {
    const user = userEvent.setup()
    vi.mocked(tempApi.repTempTree).mockResolvedValue([])
    renderPage()
    await screen.findByText('暂无节点')

    await user.click(screen.getByRole('button', { name: /新建目录$/ }))
    const drawer = screen.getByRole('dialog')
    await user.type(within(drawer).getByLabelText('目录名称'), '胸部分区')
    await user.click(within(drawer).getByRole('button', { name: /保 存|保存/ }))

    await waitFor(() => {
      expect(tempApi.createRepTemp).toHaveBeenCalledWith(
        expect.objectContaining({ flag: 0, upId: null, name: '胸部分区' }),
      )
    })
  })

  it('tree 新建子目录 prebinds the parent select', async () => {
    const user = userEvent.setup()
    renderPage()
    await screen.findByText('呼吸系统')

    await user.click(screen.getAllByRole('button', { name: /新建子目录/ })[0])
    const drawer = screen.getByRole('dialog')
    expect(within(drawer).getByText('呼吸系统')).toBeTruthy()
    await user.type(within(drawer).getByLabelText('目录名称'), '纵隔分区')
    await user.click(within(drawer).getByRole('button', { name: /保 存|保存/ }))

    await waitFor(() => {
      expect(tempApi.createRepTemp).toHaveBeenCalledWith(
        expect.objectContaining({ flag: 0, upId: 31, name: '纵隔分区' }),
      )
    })
  })

  it('editing a directory can move it under another directory', async () => {
    const user = userEvent.setup()
    renderPage()
    await screen.findByText('呼吸系统')

    await user.click(screen.getAllByRole('button', { name: '编辑目录' })[0])
    const drawer = screen.getByRole('dialog')
    expect((within(drawer).getByLabelText('目录名称') as HTMLInputElement).value).toBe('呼吸系统')
    // Root node - the select sits empty; pick the sibling root as the new parent.
    await user.click(await screen.findByLabelText('上级'))
    await user.click(
      within(document.querySelector('.ant-select-dropdown') as HTMLElement).getByText('心血管系统'),
    )
    await user.click(within(drawer).getByRole('button', { name: /保 存|保存/ }))

    await waitFor(() => {
      expect(tempApi.updateRepTemp).toHaveBeenCalledWith(
        31,
        expect.objectContaining({ flag: 0, upId: 33, name: '呼吸系统' }),
      )
    })
  })

  it('the 上级 options exclude the edited node and its subtree (no cycles)', async () => {
    const user = userEvent.setup()
    renderPage()
    await screen.findByText('心血管系统')

    // Editing 心血管系统 (id 33): 心律失常 (35) is its child - moving the
    // parent under its own subtree cycles both nodes out of the server's tree
    // render (every member keeps a resolvable parent, none becomes a root).
    await user.click(screen.getAllByRole('button', { name: '编辑目录' })[1])
    await user.click(await screen.findByLabelText('上级'))
    const dropdown = within(document.querySelector('.ant-select-dropdown') as HTMLElement)
    expect(dropdown.getByText('呼吸系统')).toBeTruthy()
    expect(dropdown.queryByText('心血管系统')).toBeNull()
    expect(dropdown.queryByText('心律失常')).toBeNull()
  })

  it('the left tree renders directories only - template leaves stay in the right table', async () => {
    renderPage()
    await screen.findByText('肺结节随访')

    // Dirs-only tree (2026-11-20 ruling): the template leaf (肺结节随访,
    // flag=1) never renders on the left; the three directory nodes keep their
    // full verb set. The template row remains in the right table under the
    // selected directory (its 删除/编辑 live there).
    const treeArea = document.querySelector('div[aria-busy]') as HTMLElement
    expect(within(treeArea).queryByText('肺结节随访')).toBeNull()
    // Directory nodes carry the folder glyph (2026-11-20 swap, ex-▰ text glyph).
    expect(treeArea.querySelector('.anticon-folder')).not.toBeNull()
    expect(screen.getAllByRole('button', { name: '新建子目录' })).toHaveLength(3)
    expect(screen.getAllByRole('button', { name: '编辑目录' })).toHaveLength(3)
    expect(screen.getAllByRole('button', { name: '删除节点' })).toHaveLength(3)
    expect(screen.getByText('肺结节随访')).toBeTruthy()
  })
})

describe('report template page - template drawer', () => {
  it('添加模板 opens the template drawer under the selected directory', async () => {
    const user = userEvent.setup()
    renderPage()
    await screen.findByText('呼吸系统')

    await user.click(screen.getByRole('button', { name: /添加模板/ }))
    const drawer = screen.getByRole('dialog')
    expect(within(drawer).getByText('添加模板')).toBeTruthy()
    expect(within(drawer).getByLabelText('名称')).toBeTruthy()
    expect(within(drawer).getByLabelText('影像学表现')).toBeTruthy()
    expect(within(drawer).getByLabelText('影像意见')).toBeTruthy()
    expect(within(drawer).queryByLabelText('目录名称')).toBeNull()
    // Delta (structured content 2026-11-18): the template surface is DUAL-FORM -
    // the 类型 select (简单模板/分节模板; 2026-11-19 rename+restyle) replaces the
    // retired 节点类型 one and defaults to 简单模板 at the FIXED 960 width.
    expect(within(drawer).getByRole('radio', { name: '简单模板' })).toBeTruthy()
    expect(within(drawer).getByRole('radio', { name: '分节模板' })).toBeTruthy()
    expect(shownTemplateType()).toBe('简单模板')
    expect(drawerWrapper().style.width).toBe('960px')
    // The owning directory rides the TITLE as a tag (ux-polish follow-up:
    // 编辑模板 [目录：头颅-1] shape — the form's echo row is retired).
    expect(within(drawer).getByText('目录：呼吸系统')).toBeTruthy()
  })

  it('saving a template POSTs flag=1 under the selected directory', async () => {
    const user = userEvent.setup()
    renderPage()
    await screen.findByText('呼吸系统')

    await user.click(screen.getByRole('button', { name: /添加模板/ }))
    const drawer = screen.getByRole('dialog')
    await user.type(within(drawer).getByLabelText('名称'), '胸腔积液')
    await user.type(within(drawer).getByLabelText('影像学表现'), '左侧胸腔积液')
    await user.click(within(drawer).getByRole('button', { name: /保 存|保存/ }))

    await waitFor(() => {
      expect(tempApi.createRepTemp).toHaveBeenCalledWith(
        expect.objectContaining({
          type: 1, modality: 'CT', flag: 1, upId: 31,
          name: '胸腔积液', finding: '左侧胸腔积液',
        }),
      )
    })
  })

  it('right-table 编辑 prefills and PUTs the full template content', async () => {
    const user = userEvent.setup()
    renderPage()
    await screen.findByText('肺结节随访')

    // The tree's directory edit is 编辑目录 - the bare 编辑 belongs to the
    // right table's template row alone.
    await user.click(screen.getByRole('button', { name: '编辑' }))
    const drawer = screen.getByRole('dialog')
    expect(within(drawer).getByText('编辑模板')).toBeTruthy()
    expect((within(drawer).getByLabelText('名称') as HTMLInputElement).value).toBe('肺结节随访')
    expect(
      (within(drawer).getByLabelText('影像学表现') as HTMLTextAreaElement).value,
    ).toBe('右肺上叶见磨玻璃结节影…')
    await user.click(within(drawer).getByRole('button', { name: /保 存|保存/ }))

    await waitFor(() => {
      expect(tempApi.updateRepTemp).toHaveBeenCalledWith(
        32,
        expect.objectContaining({
          flag: 1, upId: 31,
          finding: '右肺上叶见磨玻璃结节影…',
          impression: '建议随访。',
        }),
      )
    })
  })

  it('添加模板 without a directory warns 请先选择目录 and opens nothing', async () => {
    const user = userEvent.setup()
    vi.mocked(tempApi.repTempTree).mockResolvedValue([])
    renderPage()
    await screen.findByText('暂无节点')

    await user.click(screen.getByRole('button', { name: /添加模板/ }))

    await screen.findByText('请先选择目录')
    expect(screen.queryByRole('dialog')).toBeNull()
  })
})

describe('report template page - tree node actions', () => {
  it('node delete refuses surface the backend message verbatim', async () => {
    const user = userEvent.setup()
    vi.mocked(tempApi.deleteRepTemp).mockRejectedValue(
      new ApiError('A0400', '该目录下仍有子节点，请先删除子节点'),
    )
    renderPage()
    await screen.findByText('呼吸系统')

    await user.click(screen.getAllByRole('button', { name: /删/ })[0])
    const confirm = await screen.findByRole('tooltip')
    await user.click(within(confirm).getByRole('button', { name: /确\s*定|OK/ }))

    await screen.findByText('该目录下仍有子节点，请先删除子节点')
    expect(screen.getByText('呼吸系统')).toBeTruthy()
  })
})

describe('report template page - perm gating', () => {
  it('hides node 新建 without setting:temp:create', async () => {
    useAuthStore.getState().setSession({ perms: ['setting:temp:list'] })
    renderPage()
    // Base-only user: without public:list the lazy default is 个人 - the tree
    // loads the private fixture; the 新建 affordances still key to the (missing)
    // base create perm.
    await screen.findByText('我的短语')

    expect(screen.queryByRole('button', { name: /新建子目录/ })).toBeNull()
    expect(screen.queryByRole('button', { name: /新建目录$/ })).toBeNull()
  })
})

describe('report template page - structured form (dual mode)', () => {
  it('节名 edits IN PLACE inside the hand-rolled card head (borderless input + 节 N tag)', async () => {
    const user = userEvent.setup()
    renderPage()
    await screen.findByText('呼吸系统')

    await user.click(screen.getByRole('button', { name: /添加模板/ }))
    const drawer = screen.getByRole('dialog')
    await pickTemplateType(user, '分节模板')

    // The 节名 input LIVES in the card head (no standalone body row): the
    // borderless input carries the example placeholder and the gray 节 1 tag
    // sits beside it for verbal reference.
    const card = within(drawer).getByRole('group', { name: '节卡片 1' })
    const headRow = card.querySelector('.rep-sec-head') as HTMLElement
    const nameInput = within(headRow as HTMLElement).getByLabelText('节名') as HTMLInputElement
    expect((nameInput as HTMLInputElement).placeholder).toBe('节名（如：心腔、肝脏）')
    expect(within(headRow).getByText('节 1')).toBeTruthy()
    // No standalone 节名 input row remains in the card body.
    expect(within(card).getAllByLabelText('节名')).toHaveLength(1)

    // Typing updates the name (rendered nowhere else — the head IS the field);
    // the positional tag stays.
    await user.type(nameInput, '心腔')
    expect((within(card).getByLabelText('节名') as HTMLInputElement).value).toBe('心腔')
    expect(within(headRow).getByText('节 1')).toBeTruthy()
  })

  it('分节模板 keeps the shared pair inputs BELOW the section cards — 节区 → 表现 → 意见 (no per-section 所见) at the fixed 960 width', async () => {
    const user = userEvent.setup()
    renderPage()
    await screen.findByText('呼吸系统')

    await user.click(screen.getByRole('button', { name: /添加模板/ }))
    const drawer = screen.getByRole('dialog')
    await pickTemplateType(user, '分节模板')

    expect(drawerWrapper().style.width).toBe('960px')
    // v3 (rep-temp-content-v3): the pair inputs ride BOTH modes BELOW the
    // section cards — the cards carry NO per-section 所见 textarea.
    expect(within(drawer).getByLabelText('影像学表现')).toBeTruthy()
    expect(within(drawer).getByLabelText('影像意见')).toBeTruthy()
    expect(within(drawer).queryByLabelText('所见')).toBeNull()
    expect(within(drawer).getByLabelText('节名')).toBeTruthy()
    expect(within(drawer).getByRole('button', { name: '添加测量项' })).toBeTruthy()
    expect(within(drawer).getByRole('button', { name: '添加节' })).toBeTruthy()
    expect(within(drawer).getByRole('button', { name: '删除节' })).toBeTruthy()
    // The section cards come FIRST; the pair textareas sit BELOW them (the
    // paper's three-block order, order ruling 2026-12-03).
    const finding = within(drawer).getByLabelText('影像学表现')
    const impression = within(drawer).getByLabelText('影像意见')
    const card = within(drawer).getByRole('group', { name: '节卡片 1' })
    expect(card.compareDocumentPosition(finding) & Node.DOCUMENT_POSITION_FOLLOWING).toBeTruthy()
    expect(card.compareDocumentPosition(impression) & Node.DOCUMENT_POSITION_FOLLOWING).toBeTruthy()
  })

  it('structured save validates 节名 and measure 名称 (the 项目 code input is retired), naming the field', async () => {
    const user = userEvent.setup()
    renderPage()
    await screen.findByText('呼吸系统')

    await user.click(screen.getByRole('button', { name: /添加模板/ }))
    const drawer = screen.getByRole('dialog')
    await user.type(within(drawer).getByLabelText('名称'), '心脏超声')
    // v3: the pair rides both modes — the shared 表现 field fills before save.
    await user.type(within(drawer).getByLabelText('影像学表现'), '左房增大。')
    await pickTemplateType(user, '分节模板')

    await user.click(within(drawer).getByRole('button', { name: /保 存|保存/ }))
    await screen.findByText('节名不能为空')
    expect(tempApi.createRepTemp).not.toHaveBeenCalled()

    await user.type(within(drawer).getByLabelText('节名'), '心腔')
    await user.click(within(drawer).getByRole('button', { name: '添加测量项' }))
    await user.click(within(drawer).getByRole('button', { name: /保 存|保存/ }))
    await screen.findByText('测量项项目不能为空')
    expect(tempApi.createRepTemp).not.toHaveBeenCalled()

    const card = within(drawer).getByRole('group', { name: '节卡片 1' })
    await user.type(within(card).getByLabelText('项目'), '左房内径')
    await user.click(within(drawer).getByRole('button', { name: /保 存|保存/ }))

    await waitFor(() => {
      expect(tempApi.createRepTemp).toHaveBeenCalledWith(
        expect.objectContaining({
          flag: 1, name: '心脏超声',
          finding: '左房增大。', impression: null,
          content: {
            version: 3,
            sections: [
              { name: '心腔', measures: [{ code: null, label: '左房内径', unit: null, normal: null }] },
            ],
          },
        }),
      )
    })
  })

  it('structured save serializes v3 content (name + measures only) and submits the pair columns', async () => {
    const user = userEvent.setup()
    renderPage()
    await screen.findByText('呼吸系统')

    await user.click(screen.getByRole('button', { name: /添加模板/ }))
    const drawer = screen.getByRole('dialog')
    await user.type(within(drawer).getByLabelText('名称'), '心脏超声')
    await pickTemplateType(user, '分节模板')
    // v3: 所见/意见 ride the SHARED pair inputs (the per-section 所见 textarea
    // is retired; the bottom 影像意见 block is gone — the pair sits BELOW the
    // section cards).
    await user.type(within(drawer).getByLabelText('影像学表现'), '左房增大。')
    const card = within(drawer).getByRole('group', { name: '节卡片 1' })
    await user.type(within(card).getByLabelText('节名'), '心腔')
    await user.click(within(card).getByRole('button', { name: '添加测量项' }))
    await user.type(within(card).getByLabelText('项目'), '左房内径')
    await user.type(within(card).getByLabelText('单位'), 'mm')
    await pickNormalKind(user, card, '区间')
    await user.type(within(card).getByLabelText('正常范围最小值'), '19')
    await user.type(within(card).getByLabelText('正常范围最大值'), '40')
    await user.type(within(drawer).getByLabelText('影像意见'), '先随访后复查。')
    await user.click(within(drawer).getByRole('button', { name: /保 存|保存/ }))

    await waitFor(() => {
      expect(tempApi.createRepTemp).toHaveBeenCalledWith(
        expect.objectContaining({
          type: 1, modality: 'CT', flag: 1, upId: 31, name: '心脏超声',
          finding: '左房增大。', impression: '先随访后复查。',
          content: {
            version: 3,
            sections: [
              { name: '心腔', measures: [{ code: null, label: '左房内径', unit: 'mm', normal: { kind: 'range', min: 19, max: 40 } }] },
            ],
          },
        }),
      )
    })
    // v3 shape pin: NO section finding key, NO top-level impression key.
    const arg = vi.mocked(tempApi.createRepTemp).mock.calls.at(-1)?.[0]
    expect(arg?.content && 'impression' in arg.content).toBe(false)
    expect(arg?.content?.sections[0] && 'finding' in arg.content.sections[0]).toBe(false)
  })

  it('添加测量项/删除测量项/添加节/删除节 keep the serialized shape in sync', async () => {
    const user = userEvent.setup()
    renderPage()
    await screen.findByText('呼吸系统')

    await user.click(screen.getByRole('button', { name: /添加模板/ }))
    const drawer = screen.getByRole('dialog')
    await user.type(within(drawer).getByLabelText('名称'), '心脏超声')
    await user.type(within(drawer).getByLabelText('影像学表现'), '左房增大。')
    await pickTemplateType(user, '分节模板')
    const card = within(drawer).getByRole('group', { name: '节卡片 1' })
    await user.type(within(card).getByLabelText('节名'), '心腔')
    // Two measure rows, only the first filled; the empty second row is deleted.
    await user.click(within(card).getByRole('button', { name: '添加测量项' }))
    await user.click(within(card).getByRole('button', { name: '添加测量项' }))
    await user.type(within(card).getAllByLabelText('项目')[0], '左房内径')
    await user.click(within(card).getAllByRole('button', { name: '删除测量项' })[1])
    // A second section is added then removed - the cards renumber back to 节 1.
    await user.click(within(drawer).getByRole('button', { name: '添加节' }))
    expect(within(drawer).getByRole('group', { name: '节卡片 2' })).toBeTruthy()
    await user.click(
      within(within(drawer).getByRole('group', { name: '节卡片 2' })).getByRole('button', { name: '删除节' }),
    )
    expect(within(drawer).queryByRole('group', { name: '节卡片 2' })).toBeNull()

    await user.click(within(drawer).getByRole('button', { name: /保 存|保存/ }))
    await waitFor(() => {
      expect(tempApi.createRepTemp).toHaveBeenCalledWith(
        expect.objectContaining({
          finding: '左房增大。', impression: null,
          content: {
            version: 3,
            sections: [
              { name: '心腔', measures: [{ code: null, label: '左房内径', unit: null, normal: null }] },
            ],
          },
        }),
      )
    })
  })
})

describe('report template page - mode conversion (3.3 / rep-temp-content-v3)', () => {
  it('简单→分节 keeps the pair texts UNTOUCHED and starts an empty sections skeleton', async () => {
    const user = userEvent.setup()
    renderPage()
    await screen.findByText('呼吸系统')

    await user.click(screen.getByRole('button', { name: /添加模板/ }))
    const drawer = screen.getByRole('dialog')
    await user.type(within(drawer).getByLabelText('影像学表现'), '左肺上叶磨玻璃结节')
    await user.type(within(drawer).getByLabelText('影像意见'), '建议三个月随访')
    await pickTemplateType(user, '分节模板')

    // v3 (rep-temp-content-v3): conversion maps NOTHING — the pair texts stay
    // exactly as typed (both modes share the columns; the former
    // 表现→首节所见 mapping and the content.impression write are retired).
    expect((within(drawer).getByLabelText('影像学表现') as HTMLTextAreaElement).value).toBe('左肺上叶磨玻璃结节')
    expect((within(drawer).getByLabelText('影像意见') as HTMLTextAreaElement).value).toBe('建议三个月随访')
    expect(within(drawer).queryByLabelText('所见')).toBeNull()
    // The content starts as an EMPTY sections skeleton — 节名 left empty for
    // the user, no measure rows.
    expect((within(drawer).getByLabelText('节名') as HTMLInputElement).value).toBe('')
    const card = within(drawer).getByRole('group', { name: '节卡片 1' })
    expect(within(card).queryByLabelText('项目')).toBeNull()
  })

  it('分节→简单: an unconfigured skeleton switches DIRECTLY (no confirm)', async () => {
    const user = userEvent.setup()
    renderPage()
    await screen.findByText('呼吸系统')

    await user.click(screen.getByRole('button', { name: /添加模板/ }))
    const drawer = screen.getByRole('dialog')
    await pickTemplateType(user, '分节模板')
    // The auto-created empty节 carries no 节名 and no measure rows - switching
    // back is direct (user ruling 2026-12-04), no confirm dialog at all.
    await user.click(within(drawer).getByRole('radio', { name: '简单模板' }))

    expect(within(drawer).queryByLabelText('节名')).toBeNull()
    expect(within(drawer).getByLabelText('影像学表现')).toBeTruthy()
    expect(shownTemplateType()).toBe('简单模板')
  })

  it('分节→简单: configured sections confirm first; cancel keeps 分节模式', async () => {
    const user = userEvent.setup()
    renderPage()
    await screen.findByText('呼吸系统')

    await user.click(screen.getByRole('button', { name: /添加模板/ }))
    const drawer = screen.getByRole('dialog')
    await pickTemplateType(user, '分节模板')
    await user.type(within(drawer).getByLabelText('节名'), '心腔')
    await pickTemplateType(user, '简单模板')

    // The confirm names the dropped section count; the shared pair inputs stay.
    expect(await screen.findByText('将丢弃 1 节测量配置，影像学表现/影像意见保留')).toBeTruthy()
    await user.click(within(document.body.querySelector('.ant-modal-confirm') as HTMLElement).getByRole('button', { name: /取\s*消/ }))
    expect(within(drawer).getByLabelText('节名')).toBeTruthy()
    expect(within(drawer).getByLabelText('影像学表现')).toBeTruthy()
    expect(shownTemplateType()).toBe('分节模板')
  })

  it('分节→简单: confirming the dialog drops the sections and lands on 简单模式', async () => {
    const user = userEvent.setup()
    renderPage()
    await screen.findByText('呼吸系统')

    await user.click(screen.getByRole('button', { name: /添加模板/ }))
    const drawer = screen.getByRole('dialog')
    await pickTemplateType(user, '分节模板')
    await user.type(within(drawer).getByLabelText('节名'), '心腔')
    await pickTemplateType(user, '简单模板')
    await screen.findByText('将丢弃 1 节测量配置，影像学表现/影像意见保留')
    await user.click(within(document.body.querySelector('.ant-modal-confirm') as HTMLElement).getByRole('button', { name: /切\s*换/ }))

    // Sections dropped, the pair fields SURVIVE (both forms share the columns).
    await waitFor(() => expect(shownTemplateType()).toBe('简单模板'))
    expect(within(drawer).queryByLabelText('节名')).toBeNull()
    expect(within(drawer).getByLabelText('影像学表现')).toBeTruthy()
    expect(within(drawer).getByLabelText('影像意见')).toBeTruthy()
  })
})

describe('report template page - structured edit backfill (3.4 / rep-temp-content-v3)', () => {
  it('editing a structured row opens 分节模式 with the pair backfilled from the columns and PUTs v3 content verbatim', async () => {
    const user = userEvent.setup()
    mockPageRows([STRUCTURED_TEMP])
    renderPage()
    await screen.findByText('心脏超声')

    await user.click(screen.getByRole('button', { name: '编辑' }))
    const drawer = screen.getByRole('dialog')
    // content != null lands in 分节模式 at the fixed wide drawer — the pair
    // inputs ride the drawer top reading the COLUMNS (D1 互斥 retired).
    expect(shownTemplateType()).toBe('分节模板')
    expect(drawerWrapper().style.width).toBe('960px')
    expect((within(drawer).getByLabelText('影像学表现') as HTMLTextAreaElement).value).toBe('左房增大。')
    expect((within(drawer).getByLabelText('影像意见') as HTMLTextAreaElement).value).toBe('先随访后复查。')
    expect(within(drawer).queryByLabelText('所见')).toBeNull()
    const card1 = within(drawer).getByRole('group', { name: '节卡片 1' })
    expect((within(card1).getByLabelText('节名') as HTMLInputElement).value).toBe('心腔')
    const card2 = within(drawer).getByRole('group', { name: '节卡片 2' })
    expect((within(card2).getByLabelText('节名') as HTMLInputElement).value).toBe('心功能')

    await user.click(within(drawer).getByRole('button', { name: /保 存|保存/ }))
    await waitFor(() => {
      expect(tempApi.updateRepTemp).toHaveBeenCalledWith(
        36,
        expect.objectContaining({
          flag: 1, upId: 31, name: '心脏超声',
          finding: '左房增大。', impression: '先随访后复查。',
          content: {
            version: 3,
            sections: [
              {
                name: '心腔', measures: [
                  { code: null, label: '左房内径', unit: 'mm', normal: { kind: 'range', min: 19, max: 40 } },
                  { code: 'AO', label: '主动脉根部内径', unit: 'mm', normal: { kind: 'range', min: 20, max: 37 } },
                ],
              },
              {
                name: '心功能', measures: [
                  { code: 'EF', label: '射血分数', unit: '%', normal: { kind: 'range', min: 50, max: 75 } },
                  { code: 'FS', label: '短轴缩短率', unit: '%', normal: { kind: 'range', min: 25, max: 45 } },
                  { code: 'SV', label: '每搏输出量', unit: 'ml', normal: { kind: 'range', min: 55, max: 90 } },
                ],
              },
            ],
          },
        }),
      )
    })
  })

  it('editing a prose row stays 简单模式 and PUTs content null', async () => {
    const user = userEvent.setup()
    renderPage()
    await screen.findByText('肺结节随访')

    await user.click(screen.getByRole('button', { name: '编辑' }))
    const drawer = screen.getByRole('dialog')
    expect(shownTemplateType()).toBe('简单模板')
    expect(within(drawer).getByLabelText('影像学表现')).toBeTruthy()
    await user.click(within(drawer).getByRole('button', { name: /保 存|保存/ }))

    await waitFor(() => {
      expect(tempApi.updateRepTemp).toHaveBeenCalledWith(
        32,
        expect.objectContaining({ finding: '右肺上叶见磨玻璃结节影…', impression: '建议随访。' }),
      )
      const arg = vi.mocked(tempApi.updateRepTemp).mock.calls.at(-1)?.[1]
      expect(arg?.content).toBeNull()
    })
  })
})

describe('report template page - normal range union editor (rep-temp-normal-range)', () => {
  /** v2 union fixture (v3 content: sections of name + measures only): a range row, a text row, and a null-normal row. */
  const UNION_TEMP: RepTemp = {
    id: 37, type: 1, ownerUid: null, modality: 'CT', flag: 1, upId: 31,
    name: '甲状腺超声', finding: null, impression: null,
    content: {
      version: 3,
      sections: [
        {
          name: '甲状腺', measures: [
            { code: 'TG', label: '甲状腺左叶', unit: 'mm', normal: { kind: 'range', min: 3, max: 20 } },
            { code: 'NOD', label: '结节边界', unit: null, normal: { kind: 'text', text: '清晰' } },
            { code: 'FLW', label: '血流信号', unit: null, normal: null },
          ],
        },
      ],
    },
  }

  it('区间 normal serializes the v2 range variant (two-sided and single-sided)', async () => {
    const user = userEvent.setup()
    renderPage()
    await screen.findByText('呼吸系统')

    await user.click(screen.getByRole('button', { name: /添加模板/ }))
    const drawer = screen.getByRole('dialog')
    await user.type(within(drawer).getByLabelText('名称'), '心脏超声')
    await user.type(within(drawer).getByLabelText('影像学表现'), '左房增大。')
    await pickTemplateType(user, '分节模板')
    const card = within(drawer).getByRole('group', { name: '节卡片 1' })
    await user.type(within(card).getByLabelText('节名'), '心腔')
    await user.click(within(card).getByRole('button', { name: '添加测量项' }))
    // Row 0: two-sided decimal range.
    await user.type(within(card).getByLabelText('项目'), '左房内径')
    await pickNormalKind(user, card, '区间')
    await user.type(within(card).getByLabelText('正常范围最小值'), '19.5')
    await user.type(within(card).getByLabelText('正常范围最大值'), '40')
    // Row 1: min-only open interval (max left blank).
    await user.click(within(card).getByRole('button', { name: '添加测量项' }))
    await user.type(within(card).getAllByLabelText('项目')[1], '左室内径')
    await pickNormalKind(user, card, '区间', 1)
    await user.type(within(card).getAllByLabelText('正常范围最小值')[1], '3')
    await user.click(within(drawer).getByRole('button', { name: /保 存|保存/ }))

    await waitFor(() => {
      expect(tempApi.createRepTemp).toHaveBeenCalledWith(
        expect.objectContaining({
          content: expect.objectContaining({
            version: 3,
            sections: [expect.objectContaining({
              measures: [
                { code: null, label: '左房内径', unit: null, normal: { kind: 'range', min: 19.5, max: 40 } },
                { code: null, label: '左室内径', unit: null, normal: { kind: 'range', min: 3, max: null } },
              ],
            })],
          }),
        }),
      )
    })
  })

  it('文本 normal serializes the v2 text variant', async () => {
    const user = userEvent.setup()
    renderPage()
    await screen.findByText('呼吸系统')

    await user.click(screen.getByRole('button', { name: /添加模板/ }))
    const drawer = screen.getByRole('dialog')
    await user.type(within(drawer).getByLabelText('名称'), '心脏超声')
    await user.type(within(drawer).getByLabelText('影像学表现'), '左房增大。')
    await pickTemplateType(user, '分节模板')
    const card = within(drawer).getByRole('group', { name: '节卡片 1' })
    await user.type(within(card).getByLabelText('节名'), '心腔')
    await user.click(within(card).getByRole('button', { name: '添加测量项' }))
    await user.type(within(card).getByLabelText('项目'), '二尖瓣反流')
    // Switch the row to 文本 and type the qualitative phrase.
    await pickNormalKind(user, card, '文本')
    await user.type(within(card).getByLabelText('正常范围'), '阴性')
    await user.click(within(drawer).getByRole('button', { name: /保 存|保存/ }))

    await waitFor(() => {
      expect(tempApi.createRepTemp).toHaveBeenCalledWith(
        expect.objectContaining({
          content: expect.objectContaining({
            version: 3,
            sections: [expect.objectContaining({
              measures: [
                { code: null, label: '二尖瓣反流', unit: null, normal: { kind: 'text', text: '阴性' } },
              ],
            })],
          }),
        }),
      )
    })
  })

  it('empty normal serializes null (cleared 区间 stays null, never an empty object)', async () => {
    const user = userEvent.setup()
    renderPage()
    await screen.findByText('呼吸系统')

    await user.click(screen.getByRole('button', { name: /添加模板/ }))
    const drawer = screen.getByRole('dialog')
    await user.type(within(drawer).getByLabelText('名称'), '心脏超声')
    await user.type(within(drawer).getByLabelText('影像学表现'), '左房增大。')
    await pickTemplateType(user, '分节模板')
    const card = within(drawer).getByRole('group', { name: '节卡片 1' })
    await user.type(within(card).getByLabelText('节名'), '心腔')
    await user.click(within(card).getByRole('button', { name: '添加测量项' }))
    await user.type(within(card).getByLabelText('项目'), '心包积液')
    // Switch to 文本 and back to 区间 - the round-trip leaves both ends empty.
    await pickNormalKind(user, card, '文本')
    await pickNormalKind(user, card, '区间')
    await user.click(within(drawer).getByRole('button', { name: /保 存|保存/ }))

    await waitFor(() => {
      const arg = vi.mocked(tempApi.createRepTemp).mock.calls.at(-1)?.[0]
      const measure = arg?.content?.sections[0]?.measures[0]
      expect(measure?.code).toBeNull()
      expect(measure?.normal).toBeNull()
    })
  })

  it('无参考范围 serializes null directly and the measure header renders with rows', async () => {
    const user = userEvent.setup()
    renderPage()
    await screen.findByText('呼吸系统')

    await user.click(screen.getByRole('button', { name: /添加模板/ }))
    const drawer = screen.getByRole('dialog')
    await pickTemplateType(user, '分节模板')
    const card = within(drawer).getByRole('group', { name: '节卡片 1' })
    // No rows yet - the column header stays hidden.
    expect(within(card).queryByText('参考范围')).toBeNull()
    await user.click(within(card).getByRole('button', { name: '添加测量项' }))
    // Rows present - the header labels appear above the grid.
    expect(within(card).getByText('项目')).toBeTruthy()
    expect(within(card).getByText('单位')).toBeTruthy()
    expect(within(card).getByText('类型')).toBeTruthy()
    expect(within(card).getByText('参考范围')).toBeTruthy()
    // A fresh measure row defaults to the explicit 无参考范围 state.
    expect(
      within(card)
        .getByRole('combobox', { name: '正常范围类型' })
        .closest('.ant-select')?.textContent,
    ).toContain('无')
    await user.type(within(drawer).getByLabelText('名称'), '心包超声')
    await user.type(within(drawer).getByLabelText('影像学表现'), '心包腔内未见明显液性暗区。')
    await user.type(within(card).getByLabelText('节名'), '心包')
    await user.type(within(card).getByLabelText('项目'), '心包积液')
    await user.click(within(drawer).getByRole('button', { name: /保 存|保存/ }))

    await waitFor(() => {
      const arg = vi.mocked(tempApi.createRepTemp).mock.calls.at(-1)?.[0]
      const measure = arg?.content?.sections[0]?.measures[0]
      expect(measure?.label).toBe('心包积液')
      expect(measure?.normal).toBeNull()
    })
  })

  it('inverted range is blocked client-side with a naming message and no request', async () => {
    const user = userEvent.setup()
    renderPage()
    await screen.findByText('呼吸系统')

    await user.click(screen.getByRole('button', { name: /添加模板/ }))
    const drawer = screen.getByRole('dialog')
    await user.type(within(drawer).getByLabelText('名称'), '心脏超声')
    await user.type(within(drawer).getByLabelText('影像学表现'), '左房增大。')
    await pickTemplateType(user, '分节模板')
    const card = within(drawer).getByRole('group', { name: '节卡片 1' })
    await user.type(within(card).getByLabelText('节名'), '心腔')
    await user.click(within(card).getByRole('button', { name: '添加测量项' }))
    await user.type(within(card).getByLabelText('项目'), '主动脉')
    await pickNormalKind(user, card, '区间')
    await user.type(within(card).getByLabelText('正常范围最小值'), '40')
    await user.type(within(card).getByLabelText('正常范围最大值'), '19')
    await user.click(within(drawer).getByRole('button', { name: /保 存|保存/ }))

    await screen.findByText('正常范围最小值不能大于最大值')
    expect(tempApi.createRepTemp).not.toHaveBeenCalled()
  })

  it('backfill reads the stored kind (text row / range row / null row)', async () => {
    const user = userEvent.setup()
    mockPageRows([UNION_TEMP])
    renderPage()
    await screen.findByText('甲状腺超声')

    await user.click(screen.getByRole('button', { name: '编辑' }))
    const drawer = screen.getByRole('dialog')
    const card = within(drawer).getByRole('group', { name: '节卡片 1' })
    // Row 0 (range): the stored ends backfilled.
    expect((within(card).getAllByLabelText('正常范围最小值')[0] as HTMLInputElement).value).toBe('3')
    expect((within(card).getAllByLabelText('正常范围最大值')[0] as HTMLInputElement).value).toBe('20')
    // Row 1 (text): the 文本-mode input EXISTS (only a text-kind row renders it)
    // with the stored phrase - the mode itself is the kind proof.
    expect((within(card).getByLabelText('正常范围') as HTMLInputElement).value).toBe('清晰')
    // Row 2 (null): the explicit 无参考范围 state (user ruling 2026-12-04) —
    // the kind select shows it and NO value inputs render for the row.
    // AntD5 mirrors the aria-label on BOTH the select root and its search input -
// query by combobox role (one per row) and read the selected label off the root.
    expect(
      within(card)
        .getAllByRole('combobox', { name: '正常范围类型' })[2]
        ?.closest('.ant-select')?.textContent,
    ).toContain('无')
    expect(within(card).queryAllByLabelText('正常范围最小值')).toHaveLength(1)
    expect(within(card).getAllByLabelText('正常范围')).toHaveLength(1)
  })
})

describe('report template page - structured table cells (3.5 / rep-temp-content-v3)', () => {
  it('structured rows render the finding COLUMN text (the 「N 节 · M 项」 summary retires) and the impression COLUMN; prose rows unchanged', async () => {
    mockPageRows([PUBLIC_TEMP, STRUCTURED_TEMP])
    renderPage()
    await screen.findByText('心脏超声')

    // v3 (rep-temp-content-v3, 表现列全文 ruling 2026-12-03): the structured
    // row's 表现 cell renders the finding COLUMN text uniformly with prose
    // rows — the former 「N 节 · M 项」 summary is retired; the 意见 cell
    // reads the impression COLUMN for ALL rows (content v3 carries no
    // impression key, so this text can only come from the column).
    expect(screen.getByText('左房增大。')).toBeTruthy()
    expect(screen.queryByText('2 节 · 5 项')).toBeNull()
    expect(screen.getByText('先随访后复查。')).toBeTruthy()
    // The prose row's cells render the raw columns as before.
    expect(screen.getByText('右肺上叶见磨玻璃结节影…')).toBeTruthy()
    expect(screen.getByText('建议随访。')).toBeTruthy()
  })
})

describe('report template page - structured save chain (3.6)', () => {
  it('directory saves carry no content key (D8: directories are content-free)', async () => {
    const user = userEvent.setup()
    renderPage()
    await screen.findByText('呼吸系统')

    await user.click(screen.getByRole('button', { name: /新建目录$/ }))
    const drawer = screen.getByRole('dialog')
    await user.type(within(drawer).getByLabelText('目录名称'), '头颈部')
    await user.click(within(drawer).getByRole('button', { name: /保 存|保存/ }))

    await waitFor(() => {
      expect(tempApi.createRepTemp).toHaveBeenCalledWith(
        expect.objectContaining({ flag: 0, name: '头颈部' }),
      )
      const arg = vi.mocked(tempApi.createRepTemp).mock.calls.at(-1)?.[0]
      expect(arg && 'content' in arg).toBe(false)
    })
  })

  it('structured save surfaces backend ApiError.msg verbatim and keeps the drawer open', async () => {
    const user = userEvent.setup()
    vi.mocked(tempApi.createRepTemp).mockRejectedValue(new ApiError('A0400', 'content.version 必须为 3'))
    renderPage()
    await screen.findByText('呼吸系统')

    await user.click(screen.getByRole('button', { name: /添加模板/ }))
    const drawer = screen.getByRole('dialog')
    await user.type(within(drawer).getByLabelText('名称'), '心脏超声')
    await user.type(within(drawer).getByLabelText('影像学表现'), '左房增大。')
    await pickTemplateType(user, '分节模板')
    await user.type(within(drawer).getByLabelText('节名'), '心腔')
    await user.click(within(drawer).getByRole('button', { name: /保 存|保存/ }))

    await screen.findByText('content.version 必须为 3')
    expect(screen.getByRole('dialog')).toBeTruthy()
  })
})

/**
 * Placeholder convention + preview modal (rep-temp-placeholder-preview-web
 * 2026-11-20; ux-polish ruling: the always-on bottom preview retired — the
 * footer 预览 button summons the print shape in a modal). The 【左|右】
 * delimited token highlights amber (`.rep-ph`) in the preview modal and the
 * right table's prose cells; the modal renders paragraphs per line with a 2em
 * first-line indent (the print shape) and, in 分节模式, the B-form mini
 * measure table (拍板点 2: B 测值表式起步); insert affordances are retired (ux-polish follow-up 2026-11-20) — the token types by hand; the
 * save normalizes leading whitespace per line (the indent
 * belongs to the renderer, never the stored text). v3 (rep-temp-content-v3
 * 2026-12-03): the 分节 preview renders the report paper's THREE-BLOCK order —
 * the sections' 节名 + two-up tables first, then the 影像所见 paragraphs (read
 * from the SHARED 表现 field), then the 影像意见 paragraph; the per-section
 * 所见 paragraphs are retired (v3 sections carry no prose).
 */
describe('report template page - placeholder preview (rep-temp-placeholder-preview-web)', () => {
  it('简单模式 预览弹框 renders paragraphs with 2em indent and amber placeholders', async () => {
    const user = userEvent.setup()
    renderPage()
    await screen.findByText('呼吸系统')

    await user.click(screen.getByRole('button', { name: /添加模板/ }))
    const drawer = screen.getByRole('dialog')
    await user.type(within(drawer).getByLabelText('名称'), '胸腔积液')
    await user.type(within(drawer).getByLabelText('影像学表现'), '【左|右】侧肺野清晰。\n两肺纹理增多。')

    await user.click(within(drawer).getByRole('button', { name: /预 览|预览/ }))
    const preview = await waitFor(() => screen.getByLabelText('报告预览'))
    await waitFor(() => {
      expect(preview.querySelectorAll('.rep-ph').length).toBeGreaterThanOrEqual(1)
      expect(preview.querySelectorAll('.rep-ph')[0].textContent).toBe('【左|右】')
    })
    const paras = preview.querySelectorAll('p')
    expect(paras.length).toBeGreaterThanOrEqual(2)
    expect(paras[0].style.textIndent).toBe('2em')
    expect(paras[0].textContent).toBe('【左|右】侧肺野清晰。')
    expect(paras[1].textContent).toBe('两肺纹理增多。')
  })

  it('分节模式 预览弹框 shows the 检验报告 two-up table: 项目/结果/参考范围/单位 columns, centered headers, visible grid', async () => {
    const user = userEvent.setup()
    renderPage()
    await screen.findByText('呼吸系统')

    await user.click(screen.getByRole('button', { name: /添加模板/ }))
    const drawer = screen.getByRole('dialog')
    await user.type(within(drawer).getByLabelText('名称'), '心脏超声')
    await pickTemplateType(user, '分节模板')
    const card = within(drawer).getByRole('group', { name: '节卡片 1' })
    await user.type(within(card).getByLabelText('节名'), '心功能')
    await user.click(within(card).getByRole('button', { name: '添加测量项' }))
    await user.type(within(card).getByLabelText('项目'), '左房内径')
    await user.type(within(card).getByLabelText('单位'), 'mm')
    await pickNormalKind(user, card, '区间')
    await user.type(within(card).getByLabelText('正常范围最小值'), '19')
    await user.type(within(card).getByLabelText('正常范围最大值'), '40')
    // v3: the placeholder token types into the SHARED 表现 field (the
    // per-section 所见 textarea is retired).
    await user.type(within(drawer).getByLabelText('影像学表现'), '【左|右】房增大。')

    await user.click(within(drawer).getByRole('button', { name: /预 览|预览/ }))
    const preview = await waitFor(() => screen.getByLabelText('报告预览'))
    await waitFor(() => {
      // The 8-column header row: 项目/结果/参考范围/单位 ×2 halves — centered
      // (style assert), and the unit is its own column (no parens).
      expect(within(preview).getAllByText('项目')).toHaveLength(2)
      expect(within(preview).getAllByText('结果')).toHaveLength(2)
      expect(within(preview).getAllByText('参考范围')).toHaveLength(2)
      expect(within(preview).getAllByText('单位')).toHaveLength(2)
      expect(within(preview).getByText('左房内径')).toBeTruthy()
      expect(within(preview).getByText('19 ~ 40')).toBeTruthy()
      expect(within(preview).getByText('mm')).toBeTruthy()
    })
    const ph = preview.querySelector('.rep-ph')
    expect(ph?.textContent).toBe('【左|右】')
    // Visible grid: the cells carry the colorBorder border (ex-colorSplit).
    const firstTd = preview.querySelector('td') as HTMLElement
    expect(firstTd.style.borderBottom).toContain('rgb')

    // A second measure fills the RIGHT half of the same row.
    await user.click(within(card).getByRole('button', { name: '添加测量项' }))
    await user.type(within(card).getAllByLabelText('项目')[1], '射血分数')
    await user.type(within(card).getAllByLabelText('单位')[1], '%')
    await pickNormalKind(user, card, '区间', 1)
    await user.type(within(card).getAllByLabelText('正常范围最小值')[1], '50')
    await user.type(within(card).getAllByLabelText('正常范围最大值')[1], '75')
    await user.click(within(drawer).getByRole('button', { name: /预 览|预览/ }))

    await waitFor(() => {
      expect(within(preview).getByText('射血分数')).toBeTruthy()
      expect(within(preview).getByText('50 ~ 75')).toBeTruthy()
      expect(within(preview).getByText('%')).toBeTruthy()
    })
  })

  it('分节模式 预览弹框 renders the three-block paper order: sections → 影像所见 → 影像意见 (per-section paragraphs retired)', async () => {
    const user = userEvent.setup()
    renderPage()
    await screen.findByText('呼吸系统')

    await user.click(screen.getByRole('button', { name: /添加模板/ }))
    const drawer = screen.getByRole('dialog')
    await user.type(within(drawer).getByLabelText('名称'), '心脏超声')
    await pickTemplateType(user, '分节模板')
    const card = within(drawer).getByRole('group', { name: '节卡片 1' })
    await user.type(within(card).getByLabelText('节名'), '心功能')
    await user.click(within(card).getByRole('button', { name: '添加测量项' }))
    await user.type(within(card).getByLabelText('项目'), '左房内径')
    // v3: the 所见/意见 paragraphs read the SHARED pair fields.
    await user.type(within(drawer).getByLabelText('影像学表现'), '两肺纹理增多。')
    await user.type(within(drawer).getByLabelText('影像意见'), '建议三个月随访。')

    await user.click(within(drawer).getByRole('button', { name: /预 览|预览/ }))
    const preview = await waitFor(() => screen.getByLabelText('报告预览'))
    await waitFor(() => {
      expect(within(preview).getByText('两肺纹理增多。')).toBeTruthy()
      expect(within(preview).getByText('建议三个月随访。')).toBeTruthy()
    })

    // Three-block order (the report paper): the sections' 节名 + two-up tables
    // FIRST, then the 影像所见 paragraphs, then the 影像意见 paragraph.
    const blocks = Array.from(preview.children) as HTMLElement[]
    const texts = blocks.map((b) => b.textContent ?? '')
    const sectionIdx = texts.findIndex((t) => t.includes('心功能'))
    const findingIdx = texts.findIndex((t) => t.includes('两肺纹理增多。'))
    const impressionIdx = texts.findIndex((t) => t.includes('建议三个月随访。'))
    expect(sectionIdx).toBeGreaterThanOrEqual(0)
    expect(findingIdx).toBeGreaterThan(sectionIdx)
    expect(impressionIdx).toBeGreaterThan(findingIdx)
    // The 所见 block rides the paper heading (parallel to the 影像意见 block).
    expect(within(blocks[findingIdx]).getByText('影像所见')).toBeTruthy()
    expect(within(blocks[impressionIdx]).getByText('影像意见')).toBeTruthy()

    // The per-section 所见 paragraphs are RETIRED — a section block renders
    // only the 节名 heading + the mini measure table (no prose paragraphs).
    expect(blocks[sectionIdx].querySelectorAll('p')).toHaveLength(0)
  })

  it('right-table prose cells highlight placeholder tokens inline', async () => {
    mockPageRows([{ ...PUBLIC_TEMP, finding: '【左|右】侧肺野清晰。' }])
    renderPage()
    await screen.findByText('肺结节随访')

    const row = screen.getByText('肺结节随访').closest('tr') as HTMLElement
    const ph = within(row).getByText('【左|右】')
    expect(ph.classList.contains('rep-ph')).toBe(true)
  })

  it('save normalizes leading whitespace per line (indent belongs to the renderer)', async () => {
    const user = userEvent.setup()
    renderPage()
    await screen.findByText('呼吸系统')

    await user.click(screen.getByRole('button', { name: /添加模板/ }))
    const drawer = screen.getByRole('dialog')
    await user.type(within(drawer).getByLabelText('名称'), '胸腔积液')
    await user.type(within(drawer).getByLabelText('影像学表现'), '第一段。\n　　第二段。')
    await user.click(within(drawer).getByRole('button', { name: /保 存|保存/ }))

    await waitFor(() => {
      expect(tempApi.createRepTemp).toHaveBeenCalledWith(
        expect.objectContaining({ finding: '第一段。\n第二段。' }),
      )
    })
  })
})

/**
 * Shell ops chrome (rep-temp-ops-chrome-web 2026-11-20, the exam-method-page
 * "rides the shell ops chrome" idiom): the right table's 操作 column rides the
 * shared ConsoleTable chrome - the 操作 header carries the refresh glyph at its
 * right edge re-running the current page query, and the row verbs keep their
 * proper glyphs (删除 the delete glyph - ConsoleAction's default is the edit
 * glyph, so the verb must pass icon="remove" explicitly).
 */
describe('report template page - shell ops chrome (rep-temp-ops-chrome-web)', () => {
  it('rides the shell ops chrome: refresh in the 操作 header, delete glyph on 删除', async () => {
    const user = userEvent.setup()
    renderPage()
    await screen.findByText('肺结节随访')

    const refresh = screen.getByRole('button', { name: '刷新列表' })
    expect(within(refresh.closest('th') as HTMLElement).getByText('操作')).toBeTruthy()
    vi.mocked(tempApi.pageRepTemps).mockClear()
    await user.click(refresh)
    await waitFor(() => {
      expect(tempApi.pageRepTemps).toHaveBeenCalled()
    })

    const row = screen.getByText('右肺上叶见磨玻璃结节影…').closest('tr') as HTMLElement
    expect(
      within(row).getByRole('button', { name: '删除' }).querySelector('.anticon-delete'),
    ).not.toBeNull()
    expect(
      within(row).getByRole('button', { name: '编辑' }).querySelector('.anticon-edit'),
    ).not.toBeNull()
  })
})

/**
 * Scope-keyed perm families (rep-temp-scope-perms 2026-11-19): the Segmented
 * 公共 option renders only for `setting:temp:public:list` holders (default
 * scope flips to 个人 without it - no public tree/table request), and EVERY
 * action keys its hasPerm check on the CURRENT scope - 公共 consults the
 * `setting:temp:public:*` family, 个人 the base `setting:temp:*` family
 * (tempPerm helper, D4). These cases use TRIMMED permission sets (re-setSession
 * overrides); the 26 legacy cases above run as dual-family users.
 */
describe('report template page - scope-keyed perms (rep-temp-scope-perms)', () => {
  const BASE_FAMILY = ['setting:temp:list', 'setting:temp:create', 'setting:temp:update', 'setting:temp:delete']

  it('公共 option hidden without setting:temp:public:list - defaults to 个人 with no public requests', async () => {
    // Delta scenario: without the public list perm the page IS a personal
    // template library - Segmented shows 个人 alone, initial scope 个人.
    useAuthStore.getState().setSession({ perms: [...BASE_FAMILY] })
    renderPage()
    await screen.findByText('我的短语')

    expect(screen.queryByRole('radio', { name: '公共' })).toBeNull()
    expect(screen.getByRole('radio', { name: '个人' })).toBeTruthy()
    const treeCalls = vi.mocked(tempApi.repTempTree).mock.calls
    expect(treeCalls.length).toBeGreaterThan(0)
    expect(treeCalls.every((call) => call[1] !== 1)).toBe(true)
    const pageCalls = vi.mocked(tempApi.pageRepTemps).mock.calls
    expect(pageCalls.every((call) => call[0].type !== 1)).toBe(true)
  })

  it('公共 scope actions consult the public family - read-only without public create/update, base family restored on 个人', async () => {
    const user = userEvent.setup()
    // Base family full + public:list only: 公共 scope reads fine while every
    // write affordance keys to the (missing) public family and hides.
    useAuthStore.getState().setSession({ perms: [...BASE_FAMILY, 'setting:temp:public:list'] })
    renderPage()
    await screen.findByText('呼吸系统')

    // Table read unaffected (prose finding cell renders), but the write
    // affordances are all hidden in the 公共 scope.
    await screen.findByText('右肺上叶见磨玻璃结节影…')
    expect(screen.queryByRole('button', { name: /新建目录$/ })).toBeNull()
    expect(screen.queryByRole('button', { name: /新建子目录/ })).toBeNull()
    expect(screen.queryByRole('button', { name: /添加模板/ })).toBeNull()
    expect(screen.queryByRole('button', { name: '编辑' })).toBeNull()

    // The same affordances reappear on the 个人 scope (base family held).
    await user.click(screen.getByRole('radio', { name: '个人' }).closest('label') as HTMLElement)
    await screen.findByRole('button', { name: '编辑' })
    expect(screen.getByRole('button', { name: /新建目录$/ })).toBeTruthy()
    expect(screen.getAllByRole('button', { name: /新建子目录/ }).length).toBeGreaterThan(0)
    expect(screen.getByRole('button', { name: /添加模板/ })).toBeTruthy()
  })

  it('个人 scope actions keep the base family - base-only user behaves exactly as before', async () => {
    const user = userEvent.setup()
    useAuthStore.getState().setSession({ perms: [...BASE_FAMILY] })
    renderPage()
    await screen.findByText('我的短语')

    // All base-family affordances render in the 个人 scope...
    expect(screen.getByRole('button', { name: /新建目录$/ })).toBeTruthy()
    expect(screen.getAllByRole('button', { name: /新建子目录/ }).length).toBeGreaterThan(0)
    expect(screen.getAllByRole('button', { name: '编辑目录' }).length).toBeGreaterThan(0)
    expect(screen.getAllByRole('button', { name: '删除节点' }).length).toBeGreaterThan(0)
    expect(screen.getByRole('button', { name: /添加模板/ })).toBeTruthy()
    await screen.findByRole('button', { name: '编辑' })

    // ...and a write consults the base family: the directory POST carries type=2.
    await user.click(screen.getByRole('button', { name: /新建目录$/ }))
    const drawer = screen.getByRole('dialog')
    await user.type(within(drawer).getByLabelText('目录名称'), '私人目录')
    await user.click(within(drawer).getByRole('button', { name: /保 存|保存/ }))
    await waitFor(() => {
      expect(tempApi.createRepTemp).toHaveBeenCalledWith(
        expect.objectContaining({ type: 2, flag: 0, name: '私人目录' }),
      )
    })
  })

  it('end-to-end: base-only user gets a single-option Segmented, full personal actions, zero type=1 calls', async () => {
    const user = userEvent.setup()
    useAuthStore.getState().setSession({ perms: [...BASE_FAMILY] })
    renderPage()
    await screen.findByText('我的短语')

    expect(screen.queryByRole('radio', { name: '公共' })).toBeNull()
    expect(screen.getByRole('radio', { name: '个人' })).toBeTruthy()

    // The full personal write path works under the base family.
    await screen.findByRole('button', { name: '编辑' })
    await user.click(screen.getByRole('button', { name: /添加模板/ }))
    const drawer = screen.getByRole('dialog')
    await user.type(within(drawer).getByLabelText('名称'), '个人模板')
    await user.type(within(drawer).getByLabelText('影像学表现'), '个人所见')
    await user.click(within(drawer).getByRole('button', { name: /保 存|保存/ }))
    await waitFor(() => {
      expect(tempApi.createRepTemp).toHaveBeenCalledWith(
        expect.objectContaining({ type: 2, flag: 1, name: '个人模板' }),
      )
    })

    // The whole session never issued a public (type=1) tree or page request.
    const treeTypes = vi.mocked(tempApi.repTempTree).mock.calls.map((call) => call[1])
    expect(treeTypes).not.toContain(1)
    const pageTypes = vi.mocked(tempApi.pageRepTemps).mock.calls.map((call) => call[0].type)
    expect(pageTypes).not.toContain(1)
  })
})

describe('report template page - directory body anchor (body-tree-unify)', () => {
  // 肺 is a CONTAINER node (covers 左肺 through the ancestor hit rule); 心 a leaf.
  const BODY_FOREST: BodyTreeNode[] = [
    { id: 7, modality: 'CT', upId: null, name: '肺', code: null,
      deviceBodyPart: null, sort: 1, enable: 1, remark: null, children: [
        { id: 70, modality: 'CT', upId: 7, name: '左肺', code: null,
          deviceBodyPart: null, sort: 1, enable: 1, remark: null, children: [] },
      ] },
    { id: 8, modality: 'CT', upId: null, name: '心', code: null,
      deviceBodyPart: null, sort: 2, enable: 1, remark: null, children: [] },
  ]

  it('编辑目录 echoes the stored node id directly and the picker rebinds', async () => {
    vi.mocked(examBodyApi.listExamBodies).mockResolvedValue(BODY_FOREST)
    const user = userEvent.setup()
    renderPage()
    await screen.findByText('呼吸系统')
    await user.click(screen.getAllByRole('button', { name: '编辑目录' })[0])
    const drawer = screen.getAllByRole('dialog')[0]
    // the stored anchor echoes from the picker itself - no group derive
    await waitFor(() => expect(drawer.querySelector('.ant-select-selection-item[title="肺"]')).toBeTruthy())
    await user.click(within(drawer).getAllByRole('combobox', { name: '检查部位' })[0])
    await user.click(await screen.findByTitle('心'))
    await user.click(within(drawer).getByRole('button', { name: /保\s*存/ }))
    await waitFor(() => expect(tempApi.updateRepTemp).toHaveBeenCalledWith(
      31, expect.objectContaining({ bodyId: 8 }),
    ))
  })

  it('新建目录 binds a CONTAINER node - the coverage case', async () => {
    vi.mocked(examBodyApi.listExamBodies).mockResolvedValue(BODY_FOREST)
    const user = userEvent.setup()
    renderPage()
    await screen.findByText('呼吸系统')
    await user.click(screen.getByRole('button', { name: /新建目录$/ }))
    const drawer = screen.getAllByRole('dialog')[0]
    await user.type(within(drawer).getByLabelText('目录名称'), '呼吸目录')
    await user.click(within(drawer).getByRole('combobox', { name: '检查部位' }))
    // the picker renders the forest as a TREE (左肺 nested under 肺); binding
    // the container 肺 covers its descendants through the ancestor hit rule
    expect(await screen.findByTitle('左肺')).toBeTruthy()
    await user.click(screen.getByTitle('肺'))
    await user.click(within(drawer).getByRole('button', { name: /保\s*存/ }))
    await waitFor(() => expect(tempApi.createRepTemp).toHaveBeenCalledWith(
      expect.objectContaining({ flag: 0, name: '呼吸目录', bodyId: 7 }),
    ))
  })

  it('新建目录 saves an unbound anchor when untouched (null unbinds)', async () => {
    const user = userEvent.setup()
    renderPage()
    await screen.findByText('呼吸系统')
    await user.click(screen.getByRole('button', { name: /新建目录$/ }))
    const drawer = screen.getAllByRole('dialog')[0]
    await user.type(within(drawer).getByLabelText('目录名称'), '新目录')
    await user.click(within(drawer).getByRole('button', { name: /保\s*存/ }))
    await waitFor(() => expect(tempApi.createRepTemp).toHaveBeenCalledWith(
      expect.objectContaining({ flag: 0, name: '新目录', bodyId: null }),
    ))
  })

  it('个人 scope renders no 检查部位 field', async () => {
    const user = userEvent.setup()
    renderPage()
    await screen.findByText('呼吸系统')
    await user.click(screen.getByText('个人'))
    await screen.findByText('我的短语')
    await user.click(screen.getByRole('button', { name: /新建目录$/ }))
    const drawer = screen.getAllByRole('dialog')[0]
    expect(within(drawer).queryAllByRole('combobox', { name: '检查部位' })).toHaveLength(0)
    expect(within(drawer).queryByText('检查部位')).toBeNull()
  })

  it('the folder tree echoes the bound body name', async () => {
    renderPage()
    expect(await screen.findByText('呼吸系统')).toBeInTheDocument()
    expect(screen.getByText('· 肺')).toBeInTheDocument()
  })
})
