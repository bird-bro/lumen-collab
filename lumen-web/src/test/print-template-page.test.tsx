import { fireEvent, render, screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { ConfigProvider } from 'antd'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import PrintTemplatePage from '@/pages/setting/print-template'
import * as printApi from '@/api/print-template'
import { resolveMenuRoute } from '@/routes/menu-paths'
import type { MenuNode } from '@/api/types'
import type { PrintTemplateConfig, PrintTemplateVO } from '@/api/print-template'
import { useAuthStore } from '@/stores/auth'
import { themeConfig } from '@/theme'

/**
 * 打印模板 page (report-print-template batch 5 tasks 5.2-5.5; spec delta
 * `web-system-console` § Print Template Settings Page; V65 re-anchor +
 * print-template-unbound-fallback - user rulings 2026-12-09). The page rides the
 * REAL backend contract (api seam mocked here per the no-mock-layer ruling's test
 * carve-out): the list (tool-row chrome - name filter + ConsoleAddButton - the
 * columns 名称/标题/类型/启用/创建人 创建时间 with unbound rows reading 通用,
 * ops 编辑/删除), the 1080px configurator drawer (prototype groups + the 检查类型
 * binding row over the dict-1024 modality tokens, chained into 保存) whose live
 * preview is the BACKEND renderer asset fed via
 * postMessage `lumen:print-data` (the page never re-implements pagination), the
 * 检查单信息 field-flow sub-panel (drag reorder / mini switches / ⏎ break bars),
 * and the atomic default switch. Empty values render BLANK (没有数据不要显示).
 */

vi.mock('@/api/print-template')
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
  { code: 1, value: 'US' },
  { code: 2, value: 'CT' },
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
    enable: 1,
    modality: null,
    createBy: 1,
    createTime: '2026-12-09 10:00',
    config: null,
    ...partial,
  }
}

const STANDARD = rowFixture({ id: 1, name: '标准版式', modality: null })
const COMPACT = rowFixture({ id: 2, name: '紧凑版式', modality: 'US' })
const BLANK = rowFixture({ id: 3, name: '空白底版', enable: 0, title: null, createBy: null, createTime: null })

const LIST_ROWS = [STANDARD, COMPACT, BLANK]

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
  vi.mocked(printApi.listPrintTemplates).mockImplementation(async () => LIST_ROWS)
  vi.mocked(printApi.getPrintTemplate).mockImplementation(async (id) =>
    rowFixture({ ...(id === 2 ? COMPACT : STANDARD), id, config: DETAIL_CONFIG }),
  )
  vi.mocked(printApi.savePrintTemplate).mockResolvedValue(9)
  vi.mocked(printApi.updatePrintTemplate).mockResolvedValue(true)
  vi.mocked(printApi.deletePrintTemplate).mockResolvedValue(true)
  vi.mocked(printApi.rendererAsset).mockResolvedValue('<html><body data-print-renderer="1"></body></html>')
})

describe('print template page - list', () => {
  it('renders the ruled columns 名称/标题/类型/启用/创建人 创建时间; unbound rows read 通用', async () => {
    renderPage()
    await screen.findByText('标准版式')

    // The 类型 cell: EVERY unbound row reads 通用 (the fallback), the bound row
    // carries its modality tag (print-template-unbound-fallback).
    const standardRow = screen.getByText('标准版式').closest('tr') as HTMLElement
    expect(within(standardRow).getByText('通用')).toBeTruthy()
    const boundRow = screen.getByText('紧凑版式').closest('tr') as HTMLElement
    expect(within(boundRow).getByText('US')).toBeTruthy()
    const blankRow = screen.getByText('空白底版').closest('tr') as HTMLElement
    expect(within(blankRow).getByText('通用')).toBeTruthy()
    // Exactly TWO 通用 tags (the two unbound rows; the column header shares no word).
    expect(screen.getAllByText('通用')).toHaveLength(2)
    // The audit cell stacks UID / time (null creator renders NO first line).
    expect(within(standardRow).getByText('UID 1')).toBeTruthy()
    expect(within(blankRow).queryByText(/UID/)).toBeNull()
    // Three 启用 switches (one per row); the ops column has NO 绑定 verb.
    expect(screen.getAllByRole('switch', { name: /启用/ })).toHaveLength(3)
    expect(screen.queryByRole('button', { name: '绑定' })).toBeNull()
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
    // The fixed-skeleton hint + the sample-report note are GONE (user ruling).
    expect(within(drawer).queryByText(/固定骨架说明/)).toBeNull()
    expect(within(drawer).queryByText(/示例报告/)).toBeNull()
    // The renderer asset fetched once and cached; the iframe mounts with it.
    expect(printApi.rendererAsset).toHaveBeenCalledTimes(1)
    await waitFor(() => expect(within(drawer).getByTitle('打印预览')).toBeTruthy())
    // The logo upload rides the 医院logo row (the base64 preview flow is
    // browser-verified).
    expect(within(drawer).getByLabelText('上传医院logo')).toBeTruthy()
    // Every template binds (print-template-unbound-fallback) - the 检查类型
    // select is ENABLED under the full perm session.
    const typeSelect = within(drawer).getByRole('combobox', { name: '检查类型绑定' }) as HTMLInputElement
    expect(typeSelect.disabled).toBe(false)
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

    await user.type(within(configDrawer()).getByLabelText('报告标题'), '报告单')
    await waitFor(() => {
      const payload = postSpy.mock.calls.at(-1)?.[0] as { type: string; config: { header: { title: string } } }
      expect(payload?.type).toBe('lumen:print-data')
      expect(payload?.config?.header?.title).toBe('超声检查报告单报告单')
    })
    expect(printApi.updatePrintTemplate).not.toHaveBeenCalled()
  })

  it('the 每行张数 knob re-posts perRow and clamps the width slider to the row share', async () => {
    const user = userEvent.setup()
    renderPage()
    await screen.findByText('标准版式')
    const row = screen.getByText('标准版式').closest('tr') as HTMLElement
    await user.click(within(row).getByRole('button', { name: '编辑' }))
    await screen.findByRole('dialog')
    await waitFor(() => expect(configDrawer().querySelector('iframe')).toBeTruthy())
    const postSpy = spyPreviewPost()

    fireEvent.mouseDown(within(configDrawer()).getByRole('combobox', { name: '每行图片数' }))
    await user.click(await screen.findByTitle('2 张'))
    await waitFor(() => {
      const payload = postSpy.mock.calls.at(-1)?.[0] as { config: { image: { perRow: number; singleWidthPct: number } } }
      expect(payload?.config?.image?.perRow).toBe(2)
      expect(payload?.config?.image?.singleWidthPct).toBe(50) // 60 clamps to the 2-up share
    })
  })

  it('the QR caption knobs re-post qrNote + qrNoteFontSize into the header payload', async () => {
    const user = userEvent.setup()
    renderPage()
    await screen.findByText('标准版式')
    const row = screen.getByText('标准版式').closest('tr') as HTMLElement
    await user.click(within(row).getByRole('button', { name: '编辑' }))
    await screen.findByRole('dialog')
    await waitFor(() => expect(configDrawer().querySelector('iframe')).toBeTruthy())
    const postSpy = spyPreviewPost()

    await user.type(within(configDrawer()).getByLabelText('二维码备注'), '扫码')
    fireEvent.mouseDown(within(configDrawer()).getByRole('combobox', { name: '二维码备注字号' }))
    await user.click(await screen.findByTitle('10px'))
    await waitFor(() => {
      const payload = postSpy.mock.calls.at(-1)?.[0] as { config: { header: { qrNote: string; qrNoteFontSize: number } } }
      expect(payload?.config?.header?.qrNote).toBe('扫码')
      expect(payload?.config?.header?.qrNoteFontSize).toBe(10)
    })
  })

  it('the 节标签 and 页脚第二行 knobs re-post into the payload', async () => {
    const user = userEvent.setup()
    renderPage()
    await screen.findByText('标准版式')
    const row = screen.getByText('标准版式').closest('tr') as HTMLElement
    await user.click(within(row).getByRole('button', { name: '编辑' }))
    await screen.findByRole('dialog')
    await waitFor(() => expect(configDrawer().querySelector('iframe')).toBeTruthy())
    const postSpy = spyPreviewPost()

    await user.type(within(configDrawer()).getByLabelText('所见标签'), '检查所见')
    await user.type(within(configDrawer()).getByLabelText('页脚第二行'), '技术支持：XX')
    await waitFor(() => {
      const payload = postSpy.mock.calls.at(-1)?.[0] as {
        config: { sections: { findingLabel: string }; footer: { note2: string } }
      }
      expect(payload?.config?.sections?.findingLabel).toBe('检查所见')
      expect(payload?.config?.footer?.note2).toBe('技术支持：XX')
    })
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
    // The untouched single-select binding rides the save body verbatim (V68).
  })

  it('the 检查类型 row binds: picking a modality and saving chains the full-replace bindings PUT', async () => {
    const user = userEvent.setup()
    renderPage()
    await screen.findByText('标准版式')
    const row = screen.getByText('紧凑版式').closest('tr') as HTMLElement
    await user.click(within(row).getByRole('button', { name: '编辑' }))
    const drawer = await screen.findByRole('dialog')

    const select = within(drawer).getByRole('combobox', { name: '检查类型绑定' })
    expect((select as HTMLInputElement).disabled).toBe(false)
    // the loaded binding rides as a tag (US)
    expect(select.closest('.ant-select')?.textContent).toContain('US')

    fireEvent.mouseDown(select)
    await user.click(await screen.findByTitle('CT'))
    await user.click(within(drawer).getByRole('button', { name: /保\s*存|保存/ }))

    await waitFor(() => {
      expect(printApi.updatePrintTemplate).toHaveBeenCalledWith(
        2, expect.objectContaining({ name: '紧凑版式', modality: 'CT' }))
    })
  })

  it('新增: types chosen before the first save bind to the created id', async () => {
    const user = userEvent.setup()
    renderPage()
    await screen.findByText('标准版式')

    await user.click(screen.getByRole('button', { name: /新增模板/ }))
    const drawer = await screen.findByRole('dialog')
    // the add-drawer title reads 新建模板 (user ruling 2026-12-09)
    expect(within(drawer).getByText('新建模板')).toBeTruthy()
    await user.type(within(drawer).getByLabelText('模板名称'), '大图版式')
    fireEvent.mouseDown(within(drawer).getByRole('combobox', { name: '检查类型绑定' }))
    await user.click(await screen.findByTitle('US'))
    await user.click(within(drawer).getByRole('button', { name: /保\s*存|保存/ }))

    await waitFor(() => {
      expect(printApi.savePrintTemplate).toHaveBeenCalledWith(
        expect.objectContaining({ name: '大图版式', modality: 'US' }))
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
          config: expect.objectContaining({ version: 1, image: { singleWidthPct: 60, perRow: 4, align: 'center' } }),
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
    const grid = drawer.querySelector('[data-zone="grid"]') ?? drawer
    return Array.from(grid.querySelectorAll('[data-flow-i]')) as HTMLElement[]
  }

  function chipLabels(drawer: HTMLElement): string[] {
    return flowChips(drawer).map((chip) => (chip.textContent ?? '').replace(/[⏎─]/g, '').trim())
  }

  it('renders the fixed field set with mini switches; toggling hides a chip and mirrors show:false into the payload', async () => {
    const { user, drawer } = await openEdit()
    const panel = within(drawer).getByLabelText('字段与换行')
    expect(within(panel).getByText('姓名')).toBeTruthy()
    expect(within(panel).getByText('检查室')).toBeTruthy()
    // config-evolution merge: fields the stored flow predates ride hidden
    expect(within(panel).getByRole('switch', { name: '显示就诊卡号' }).getAttribute('aria-checked')).toBe('false')
    expect(within(panel).getByRole('switch', { name: '显示住院号/床号' }).getAttribute('aria-checked')).toBe('false')

    const postSpy = spyPreviewPost()
    await user.click(within(panel).getByRole('switch', { name: '显示姓名' }))
    const chip = (drawer.querySelector('[data-zone="grid"]') as HTMLElement).querySelector('[data-flow-i="0"]') as HTMLElement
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

  it('dragging a grid chip onto the head zone moves the field across zones', async () => {
    const { drawer } = await openEdit()
    const grid = drawer.querySelector('[data-zone="grid"]') as HTMLElement
    const head = drawer.querySelector('[data-zone="head"]') as HTMLElement
    const nameChip = grid.querySelector('[data-flow-i="0"]') as HTMLElement

    fireEvent.dragStart(nameChip)
    fireEvent.drop(head)

    // the head zone gains 姓名; the grid zone loses it
    expect(head.textContent).toContain('姓名')
    expect(grid.textContent).not.toContain('姓名')
    await waitFor(() => expect(within(drawer).getByTitle('打印预览')).toBeTruthy())
    const postSpy = spyPreviewPost()
    await waitFor(() => {
      const payload = postSpy.mock.calls.at(-1)?.[0] as { config: { strip: { headFields: { key: string }[] } } }
      expect(payload?.config?.strip?.headFields?.map((f) => f.key)).toEqual(['refunit', 'accno', 'name'])
    })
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

describe('print template page - perms', () => {
  it('without setting:printTemp:save the add button is absent; without update the 编辑 verb and 启用 switch hide/disable', async () => {
    useAuthStore.getState().setSession({
      perms: ['setting:printTemp:list', 'setting:printTemp:get', 'setting:printTemp:bind', 'setting:printTemp:delete'],
    })
    renderPage()
    await screen.findByText('标准版式')

    expect(screen.queryByRole('button', { name: /新增模板/ })).toBeNull()
    expect(screen.queryByRole('button', { name: '编辑' })).toBeNull()
    expect((screen.getByRole('switch', { name: '启用标准版式' }) as HTMLButtonElement).disabled).toBe(true)
    // 删除 rides its own perm and stays (one per row); 绑定 no longer exists.
    expect(screen.getAllByRole('button', { name: '删除' })).toHaveLength(3)
  })

  it('without setting:printTemp:bind the 绑定 verb is absent; without delete the 删除 verb is absent', async () => {
    const user = userEvent.setup()
    useAuthStore.getState().setSession({
      perms: ['setting:printTemp:list', 'setting:printTemp:get', 'setting:printTemp:update'],
    })
    renderPage()
    await screen.findByText('标准版式')

    expect(screen.queryByRole('button', { name: '绑定' })).toBeNull()
    expect(screen.queryByRole('button', { name: '删除' })).toBeNull()
    expect(screen.getAllByRole('button', { name: '编辑' })).toHaveLength(3)
    // The configurator's 检查类型 select rides the bind perm alone (every
    // template binds - no default-row disable clause).
    const row = screen.getByText('紧凑版式').closest('tr') as HTMLElement
    await user.click(within(row).getByRole('button', { name: '编辑' }))
    const drawer = await screen.findByRole('dialog')
    expect(
      (within(drawer).getByRole('combobox', { name: '检查类型绑定' }) as HTMLInputElement).disabled,
    ).toBe(true)
  })
})
