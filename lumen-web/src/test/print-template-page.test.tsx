import { fireEvent, render, screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { ConfigProvider } from 'antd'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import PrintTemplatePage from '@/pages/setting/print-template'
import * as printApi from '@/api/print-template'
import * as tempApi from '@/api/rep-temp'
import { ApiError } from '@/api/client'
import { resolveMenuRoute } from '@/routes/menu-paths'
import type { MenuNode } from '@/api/types'
import type { PrintTemplateConfig, PrintTemplateVO } from '@/api/print-template'
import type { RepTempNode } from '@/api/types'
import { useAuthStore } from '@/stores/auth'
import { themeConfig } from '@/theme'

/**
 * 打印模板 page (report-print-template batch 5 tasks 5.2-5.5; spec delta
 * `web-system-console` § Print Template Settings Page). The page rides the
 * REAL backend contract (api seam mocked here per the no-mock-layer ruling's
 * test carve-out): the list (tool-row chrome - name filter + ConsoleAddButton -
 * binding-count sub-rows, bound tags, exactly-one 默认 pill, 启用 switch, ops
 * chrome), the 1080px configurator
 * drawer (prototype groups + the fixed-skeleton ConsoleFormHint 钉底) whose
 * live preview is the BACKEND renderer asset fed via postMessage
 * `lumen:print-data` (the page never re-implements pagination), the
 * 检查单信息 field-flow sub-panel (drag reorder / mini switches / ⏎ break
 * bars), the exam-type binding drawer (chips + proactive conflict banner +
 * backend-conflict surfacing keeping the editor open, full-replace save), and
 * the atomic default switch. Empty values render BLANK (没有数据不要显示).
 */

vi.mock('@/api/print-template')
vi.mock('@/api/rep-temp')
vi.mock('@/utils/dict-items', () => ({
  MODALITY_DICT_ID: 1024,
  dictItemsById: vi.fn(),
  resolveDictLabel: (items: { code: number; value: string }[], code: number) =>
    items.find((item) => item.code === code)?.value ?? String(code),
  resolveDictLabelByValue: (items: { value: string }[], value: string) =>
    items.find((item) => item.value === value)?.value ?? value,
}))

import * as dictUtils from '@/utils/dict-items'

const MODALITY_DICT = [{ code: 1, value: 'US' }]

/** The rep-temp 公共 directory tree (dirs only after the page's prune) - the
 * binding catalog AND the id->name resolver for the list's bound tags. */
const US_TREE: RepTempNode[] = [
  { id: 31, name: '腹部', flag: 0, upId: null, children: [{ id: 32, name: '腹部常规', flag: 1, upId: 31, children: [] }] },
  { id: 33, name: '心脏', flag: 0, upId: null, children: [] },
  { id: 35, name: '血管', flag: 0, upId: null, children: [] },
]

/** The detail read's full config (mirrors the V64 seed shape). */
const DETAIL_CONFIG: PrintTemplateConfig = {
  version: 1,
  page: { margins: [15, 15, 15, 18] },
  header: { title: '超声检查报告单', titleAlign: 'center', hospitalName: 'XX 医院', qr: true },
  sections: { strip: true, imgs: true, measure: true, finding: true, impression: true, crit: true, sign: true, condensed: true },
  strip: {
    fontSize: 14,
    align: 'left',
    fields: [
      { key: 'name', show: true },
      { key: 'genderAge', show: true },
      { key: 'imgno', show: true },
      { key: 'accno', show: true },
      { break: true },
      { key: 'room', show: true },
      { key: 'device', show: true },
      { key: 'applydoc', show: true },
      { key: 'diag', show: true },
      { break: true },
      { key: 'examitem', show: true },
    ],
  },
  image: { singleWidthPct: 60, align: 'center' },
  measure: { groupCount: 2 },
  fonts: { imgs: 14, measure: 13, finding: 14, impression: 14, sign: 13, findingAlign: 'left', impressionAlign: 'left' },
  footer: { note: '本报告仅作临床参考' },
}

function rowFixture(partial: Partial<PrintTemplateVO> & { id: number; name: string }): PrintTemplateVO {
  return {
    title: '超声检查报告单',
    isDefault: 0,
    enable: 1,
    typeIds: [],
    config: null,
    ...partial,
  }
}

const STANDARD = rowFixture({ id: 1, name: '标准版式', isDefault: 1, typeIds: [31, 35] })
const COMPACT = rowFixture({ id: 2, name: '紧凑版式', typeIds: [33] })
const BLANK = rowFixture({ id: 3, name: '空白底版', enable: 0, title: null })

let defaultHolderId = 1
const LIST_DEFAULT_FIRST = [STANDARD, COMPACT, BLANK]
const LIST_DEFAULT_SECOND = [rowFixture({ ...STANDARD, isDefault: 0 }), rowFixture({ ...COMPACT, isDefault: 1 }), BLANK]

function renderPage() {
  return render(
    <ConfigProvider theme={themeConfig}>
      <PrintTemplatePage />
    </ConfigProvider>,
  )
}

/** The open drawer's wrapper carries the prototype's 1080px width. */
function drawerWrapper(): HTMLElement {
  return screen.getByRole('dialog').closest('.ant-drawer-content-wrapper') as HTMLElement
}

function configDrawer(): HTMLElement {
  return screen.getAllByRole('dialog')[0]
}

/** The preview iframe's postMessage spy (the handshake seam - the renderer
 * asset listens for `lumen:print-data`). */
function spyPreviewPost(): ReturnType<typeof vi.fn> {
  const frame = configDrawer().querySelector('iframe') as HTMLIFrameElement
  const win = frame.contentWindow
  expect(win).toBeTruthy()
  return vi.spyOn(win as Window, 'postMessage').mockImplementation(() => undefined)
}

beforeEach(() => {
  vi.clearAllMocks()
  defaultHolderId = 1
  vi.mocked(dictUtils.dictItemsById).mockImplementation(async (catalId: number) =>
    catalId === dictUtils.MODALITY_DICT_ID ? MODALITY_DICT : [],
  )
  useAuthStore.getState().setSession({
    perms: [
      'setting:printTemp:list',
      'setting:printTemp:get',
      'setting:printTemp:save',
      'setting:printTemp:update',
      'setting:printTemp:delete',
      'setting:printTemp:bind',
      'setting:printTemp:renderer',
    ],
  })
  vi.mocked(tempApi.repTempTree).mockResolvedValue(US_TREE)
  vi.mocked(printApi.listPrintTemplates).mockImplementation(async () =>
    defaultHolderId === 1 ? LIST_DEFAULT_FIRST : LIST_DEFAULT_SECOND,
  )
  vi.mocked(printApi.getPrintTemplate).mockImplementation(async (id) =>
    rowFixture({ ...STANDARD, id, config: DETAIL_CONFIG }),
  )
  vi.mocked(printApi.savePrintTemplate).mockResolvedValue(9)
  vi.mocked(printApi.updatePrintTemplate).mockResolvedValue(true)
  vi.mocked(printApi.deletePrintTemplate).mockResolvedValue(true)
  vi.mocked(printApi.replacePrintBindings).mockResolvedValue(true)
  vi.mocked(printApi.setPrintDefault).mockImplementation(async (id) => {
    defaultHolderId = id
    return true
  })
  vi.mocked(printApi.rendererAsset).mockResolvedValue('<html><body data-print-renderer="1"></body></html>')
})

describe('print template page - list', () => {
  it('renders the prototype columns: name + binding-count sub-row, title, bound tags, one 默认 pill, 启用 switches', async () => {
    renderPage()
    await screen.findByText('标准版式')

    // The bound-count sub-row: bound vs unbound rows (blank 绑定检查类型 tags
    // for the unbound one - the fallback note rides the sub-row).
    expect(screen.getByText('2 类型绑定')).toBeTruthy()
    expect(screen.getByText('1 类型绑定')).toBeTruthy()
    expect(screen.getByText('未绑定类型（回落默认模板）')).toBeTruthy()
    // Bound tags resolve directory names (first two + the +N overflow rule).
    expect(screen.getByText('腹部')).toBeTruthy()
    expect(screen.getByText('血管')).toBeTruthy()
    expect(screen.getByText('心脏')).toBeTruthy()
    // Empty values render BLANK (没有数据不要显示) - no dash filler.
    const blankRow = screen.getByText('空白底版').closest('tr') as HTMLElement
    expect(within(blankRow).queryByText('—')).toBeNull()
    // Exactly ONE 默认 pill among the rows (the column header shares the word).
    const pills = screen.getAllByText('默认').filter((el) => el.closest('td'))
    expect(pills).toHaveLength(1)
    expect(pills[0].closest('tr')?.textContent).toContain('标准版式')
    // Three 启用 switches (one per row).
    expect(screen.getAllByRole('switch', { name: /启用/ })).toHaveLength(3)
  })

  it('the V64 menu seed component anchor resolves to the page route', () => {
    const node = {
      mid: 900, title: '打印模板', upId: 1, type: 'C', path: 'print-template',
      component: 'setting/print-template/index', children: null,
      query: null, sort: 5, visible: true, redirect: null, app: null,
      breadcrumb: null, action: null, isCache: null, isFrame: null,
      perms: 'setting:printTemp:list', remark: null, icon: null,
    } as unknown as MenuNode
    expect(resolveMenuRoute(node)).toBe('/setting/print-templates')
  })

  it('the tool-row name filter prunes the list client-side on 查询', async () => {
    const user = userEvent.setup()
    renderPage()
    await screen.findByText('标准版式')

    await user.type(screen.getByLabelText('模板名称模糊查询'), '紧凑')
    await user.click(screen.getByRole('button', { name: /查\s*询/ }))

    expect(screen.queryByText('标准版式')).toBeNull()
    expect(screen.getByText('紧凑版式')).toBeTruthy()
  })

  it('设为默认 calls the atomic switch and the list lands exactly one default pill on the chosen row', async () => {
    const user = userEvent.setup()
    renderPage()
    await screen.findByText('标准版式')

    const row = screen.getByText('紧凑版式').closest('tr') as HTMLElement
    await user.click(within(row).getByRole('button', { name: '设为默认' }))

    await waitFor(() => expect(printApi.setPrintDefault).toHaveBeenCalledWith(2))
    await waitFor(() => {
      const pills = screen.getAllByText('默认').filter((el) => el.closest('td'))
      expect(pills).toHaveLength(1)
      expect(pills[0].closest('tr')?.textContent).toContain('紧凑版式')
    })
  })

  it('启用 switch rides the detail-then-full-replace update (the list row carries no config)', async () => {
    const user = userEvent.setup()
    renderPage()
    await screen.findByText('标准版式')

    await user.click(screen.getByRole('switch', { name: '启用标准版式' }))

    await waitFor(() => {
      expect(printApi.getPrintTemplate).toHaveBeenCalledWith(1)
      expect(printApi.updatePrintTemplate).toHaveBeenCalledWith(
        1,
        expect.objectContaining({ name: '标准版式', enable: 0, config: DETAIL_CONFIG }),
      )
    })
  })

  it('删除 is the danger bare action behind a Popconfirm', async () => {
    const user = userEvent.setup()
    renderPage()
    await screen.findByText('标准版式')

    const row = screen.getByText('空白底版').closest('tr') as HTMLElement
    await user.click(within(row).getByRole('button', { name: '删除' }))
    const confirm = await screen.findByRole('tooltip')
    await user.click(within(confirm).getByRole('button', { name: /确\s*定|OK/ }))

    await waitFor(() => expect(printApi.deletePrintTemplate).toHaveBeenCalledWith(3))
  })
})

describe('print template page - configurator drawer', () => {
  it('编辑 opens the 1080px drawer with the prototype groups, the fixed-skeleton hint 钉底, and the renderer-fed preview', async () => {
    const user = userEvent.setup()
    renderPage()
    await screen.findByText('标准版式')
    const row = screen.getByText('标准版式').closest('tr') as HTMLElement
    await user.click(within(row).getByRole('button', { name: '编辑' }))
    const drawer = await screen.findByRole('dialog')

    expect(drawerWrapper().style.width).toBe('1080px')
    expect(within(drawer).getByText('基础')).toBeTruthy()
    expect(within(drawer).getByText('页眉页脚')).toBeTruthy()
    expect(within(drawer).getByText('各区显隐与字号')).toBeTruthy()
    expect(within(drawer).getByText('贴图')).toBeTruthy()
    expect(within(drawer).getByText(/固定骨架说明/)).toBeTruthy()
    // The renderer asset fetched once and cached; the iframe mounts with it.
    expect(printApi.rendererAsset).toHaveBeenCalledTimes(1)
    await waitFor(() => expect(within(drawer).getByTitle('打印预览')).toBeTruthy())
    // The sample report rides the footer hint.
    expect(within(drawer).getByText(/示例报告（张三/)).toBeTruthy()
  })

  it('a knob change re-posts `lumen:print-data` with the updated config before saving', async () => {
    const user = userEvent.setup()
    renderPage()
    await screen.findByText('标准版式')
    const row = screen.getByText('标准版式').closest('tr') as HTMLElement
    await user.click(within(row).getByRole('button', { name: '编辑' }))
    await screen.findByRole('dialog')
    await waitFor(() => expect(configDrawer().querySelector('iframe')).toBeTruthy())
    const postSpy = spyPreviewPost()

    await user.type(within(configDrawer()).getByLabelText('报告标题文本'), '报告单')
    await waitFor(() => {
      const payload = postSpy.mock.calls.at(-1)?.[0] as { type: string; config: { header: { title: string } } }
      expect(payload?.type).toBe('lumen:print-data')
      expect(payload?.config?.header?.title).toBe('超声检查报告单报告单')
    })
    expect(printApi.updatePrintTemplate).not.toHaveBeenCalled()
  })

  it('saving an edit PUTs the full-replace body with the typed config', async () => {
    const user = userEvent.setup()
    renderPage()
    await screen.findByText('标准版式')
    const row = screen.getByText('标准版式').closest('tr') as HTMLElement
    await user.click(within(row).getByRole('button', { name: '编辑' }))
    const drawer = await screen.findByRole('dialog')
    await user.click(within(drawer).getByRole('button', { name: /保\s*存|保存/ }))

    await waitFor(() => {
      expect(printApi.updatePrintTemplate).toHaveBeenCalledWith(
        1,
        expect.objectContaining({
          name: '标准版式',
          title: '超声检查报告单',
          enable: 1,
          config: expect.objectContaining({ version: 1, measure: { groupCount: 2 } }),
        }),
      )
    })
  })

  it('新增模板 (tool-row add button) saves with the default knob set', async () => {
    const user = userEvent.setup()
    renderPage()
    await screen.findByText('标准版式')

    await user.click(screen.getByRole('button', { name: /新增模板/ }))
    const drawer = await screen.findByRole('dialog')
    await user.type(within(drawer).getByLabelText('模板名称'), '大图版式')
    await user.click(within(drawer).getByRole('button', { name: /保\s*存|保存/ }))

    await waitFor(() => {
      expect(printApi.savePrintTemplate).toHaveBeenCalledWith(
        expect.objectContaining({
          name: '大图版式',
          enable: 1,
          config: expect.objectContaining({ version: 1, image: { singleWidthPct: 60, align: 'center' } }),
        }),
      )
    })
  })

  it('an empty 模板名称 is refused with a naming message and no request', async () => {
    const user = userEvent.setup()
    renderPage()
    await screen.findByText('标准版式')

    await user.click(screen.getByRole('button', { name: /新增模板/ }))
    const drawer = await screen.findByRole('dialog')
    await user.click(within(drawer).getByRole('button', { name: /保\s*存|保存/ }))

    await screen.findByText('模板名称不能为空')
    expect(printApi.savePrintTemplate).not.toHaveBeenCalled()
  })
})

describe('print template page - field flow sub-panel', () => {
  async function openEdit() {
    const user = userEvent.setup()
    renderPage()
    await screen.findByText('标准版式')
    const row = screen.getByText('标准版式').closest('tr') as HTMLElement
    await user.click(within(row).getByRole('button', { name: '编辑' }))
    const drawer = await screen.findByRole('dialog')
    await waitFor(() => expect(within(drawer).getByLabelText('字段与换行')).toBeTruthy())
    return { user, drawer }
  }

  function flowChips(drawer: HTMLElement): HTMLElement[] {
    return Array.from(drawer.querySelectorAll('[data-flow-i]')) as HTMLElement[]
  }

  function chipLabels(drawer: HTMLElement): string[] {
    return flowChips(drawer).map((chip) => (chip.textContent ?? '').replace('⏎', '').trim())
  }

  it('renders the fixed field set with mini switches; toggling hides a chip and mirrors show:false into the payload', async () => {
    const { user, drawer } = await openEdit()
    const panel = within(drawer).getByLabelText('字段与换行')
    expect(within(panel).getByText('姓名')).toBeTruthy()
    expect(within(panel).getByText('检查项目')).toBeTruthy()

    const postSpy = spyPreviewPost()
    await user.click(within(panel).getByRole('switch', { name: '显示姓名' }))
    const chip = drawer.querySelector('[data-flow-i="0"]') as HTMLElement
    expect(chip.style.opacity).toBe('0.45')

    await waitFor(() => {
      const payload = postSpy.mock.calls.at(-1)?.[0] as { config: { strip: { fields: { key: string; show?: boolean }[] } } }
      expect(payload?.config?.strip?.fields?.[0]).toEqual({ key: 'name', show: false })
    })
  })

  it('hover ⏎ inserts a break bar after the chip; clicking the bar removes it', async () => {
    const { user, drawer } = await openEdit()
    const panel = within(drawer).getByLabelText('字段与换行')

    await user.click(within(panel).getAllByRole('button', { name: '换行' })[0])
    const bars = within(panel).getAllByRole('button', { name: '移除换行' })
    expect(bars).toHaveLength(3) // the default flow carries two breaks already
    expect(within(panel).getAllByText(/换行（点击移除）/).length).toBe(3)

    await user.click(bars[0])
    expect(within(panel).getAllByRole('button', { name: '移除换行' })).toHaveLength(2)
  })

  it('dragstart + drop reorder the flow (fireEvent drag events; jsdom has no DragEvent ctor)', async () => {
    const { drawer } = await openEdit()
    expect(chipLabels(drawer)[0]).toBe('姓名')

    const chips = flowChips(drawer)
    fireEvent.dragStart(chips[0])
    fireEvent.drop(chips[chips.length - 1])

    const after = chipLabels(drawer)
    expect(after[0]).toBe('性别年龄')
    expect(after[after.length - 1]).toBe('姓名')
  })
})

describe('print template page - binding drawer', () => {
  /** Opens 绑定 on the 标准版式 row (the verbs repeat per row - scope to it). */
  async function openBind() {
    const user = userEvent.setup()
    renderPage()
    await screen.findByText('标准版式')
    const row = screen.getByText('标准版式').closest('tr') as HTMLElement
    await user.click(within(row).getByRole('button', { name: '绑定' }))
    const drawer = await screen.findByRole('dialog')
    return { user, drawer }
  }

  it('opens with the catalog checkboxes, bound chips, and the 已绑定 count', async () => {
    const { drawer } = await openBind()
    const catalog = within(drawer).getByLabelText('检查类型目录')
    const side = within(drawer).getByLabelText('已绑定类型')

    expect(within(drawer).getByText(/报告模板目录；勾选即绑定/)).toBeTruthy()
    expect(within(catalog).getByRole('checkbox', { name: '腹部' }).closest('input')).toBeTruthy()
    expect((within(catalog).getByRole('checkbox', { name: '腹部' }) as HTMLInputElement).checked).toBe(true)
    expect((within(catalog).getByRole('checkbox', { name: '心脏' }) as HTMLInputElement).checked).toBe(false)
    expect(within(side).getByText('已绑定（2 类型）')).toBeTruthy()
    expect(within(side).getByText('腹部')).toBeTruthy()
    expect(within(side).getByText('血管')).toBeTruthy()
    expect(within(drawer).getByText(/报告按其书写模板所在类型解析打印模板/)).toBeTruthy()
  })

  it('checking a type held by another template banners the conflict proactively', async () => {
    const { user, drawer } = await openBind()
    const catalog = within(drawer).getByLabelText('检查类型目录')

    await user.click(within(catalog).getByRole('checkbox', { name: '心脏' }))

    expect(await screen.findByText(/心脏 已绑定至「紧凑版式」——若保留勾选，保存将被拒绝/)).toBeTruthy()
  })

  it('保存绑定 PUTs the full-replace type id set', async () => {
    const { user, drawer } = await openBind()
    const catalog = within(drawer).getByLabelText('检查类型目录')
    await user.click(within(catalog).getByRole('checkbox', { name: '心脏' }))
    await user.click(within(drawer).getByRole('button', { name: /保存绑定/ }))

    await waitFor(() => {
      expect(printApi.replacePrintBindings).toHaveBeenCalledTimes(1)
      const [id, typeIds] = vi.mocked(printApi.replacePrintBindings).mock.calls[0]
      expect(id).toBe(1)
      expect(typeIds).toHaveLength(3)
      expect(typeIds).toEqual(expect.arrayContaining([31, 35, 33]))
    })
  })

  it('a backend conflict surfaces verbatim inside the drawer and the editor stays open', async () => {
    vi.mocked(printApi.replacePrintBindings).mockRejectedValue(
      new ApiError('A0400', '检查类型 33 已绑定至模板「紧凑版式」'),
    )
    const { user, drawer } = await openBind()
    const catalog = within(drawer).getByLabelText('检查类型目录')
    await user.click(within(catalog).getByRole('checkbox', { name: '心脏' }))
    await user.click(within(drawer).getByRole('button', { name: /保存绑定/ }))

    await screen.findByText('检查类型 33 已绑定至模板「紧凑版式」')
    expect(within(drawer).getByRole('button', { name: /保存绑定/ })).toBeTruthy()
    expect(printApi.listPrintTemplates).toHaveBeenCalledTimes(1) // no reload on refusal
  })
})

describe('print template page - perms', () => {
  it('without setting:printTemp:save the add button is absent; without update the 编辑/设为默认 verbs and 启用 switch hide/disable', async () => {
    useAuthStore.getState().setSession({
      perms: ['setting:printTemp:list', 'setting:printTemp:get', 'setting:printTemp:bind', 'setting:printTemp:delete'],
    })
    renderPage()
    await screen.findByText('标准版式')

    expect(screen.queryByRole('button', { name: /新增模板/ })).toBeNull()
    expect(screen.queryByRole('button', { name: '编辑' })).toBeNull()
    expect(screen.queryByRole('button', { name: '设为默认' })).toBeNull()
    expect((screen.getByRole('switch', { name: '启用标准版式' }) as HTMLButtonElement).disabled).toBe(true)
    // 绑定 + 删除 ride their own perms and stay (one per row).
    expect(screen.getAllByRole('button', { name: '绑定' })).toHaveLength(3)
    expect(screen.getAllByRole('button', { name: '删除' })).toHaveLength(3)
  })

  it('without setting:printTemp:bind the 绑定 verb is absent; without delete the 删除 verb is absent', async () => {
    useAuthStore.getState().setSession({
      perms: ['setting:printTemp:list', 'setting:printTemp:get', 'setting:printTemp:update'],
    })
    renderPage()
    await screen.findByText('标准版式')

    expect(screen.queryByRole('button', { name: '绑定' })).toBeNull()
    expect(screen.queryByRole('button', { name: '删除' })).toBeNull()
    expect(screen.getAllByRole('button', { name: '编辑' })).toHaveLength(3)
    expect(screen.getAllByRole('button', { name: '设为默认' })).toHaveLength(2) // the current default row hides it
  })
})
