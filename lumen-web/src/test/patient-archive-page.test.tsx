import { fireEvent, render, screen, waitFor } from '@testing-library/react'
import { ConfigProvider } from 'antd'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import PatientArchivePage from '@/pages/system/patients'
import * as patientsApi from '@/api/patients'
import * as dictsApi from '@/api/dicts'
import type { PatientArchive } from '@/api/patients'
import { invalidateDictItemsCache } from '@/utils/dict-items'
import { ApiError } from '@/api/client'
import { useAuthStore } from '@/stores/auth'
import { themeConfig } from '@/theme'

/**
 * 患者档案修正页 (patient-archive-correction-web tasks 1.1; spec delta
 * `web-patient-archive`): the query band drives the paged archive list with the
 * typed filters verbatim; the correction drawer keeps the locked strip read-only
 * and saves the FIVE editable fields through the update endpoint (the 证件号 diff
 * asks before saving — the duplicate-archive detection confirm, never a silent
 * overwrite); a merged refusal surfaces verbatim; the deep link
 * `/system/patients?patUid=` opens that patient's drawer pre-selected; a
 * perm-less session degrades honestly (no fabricated rows — ruling 2026-11-05).
 * The api seam is mocked - no page data flows through a mock at runtime.
 */
vi.mock('@/api/patients')
vi.mock('@/api/dicts')

function archive(partial: Partial<PatientArchive> & { id: number }): PatientArchive {
  return {
    patId: 'P00000100',
    idType: '01',
    idNo: '330106198802140527',
    name: '张曼',
    pinyin: 'zhangman',
    // the dict-1004 CODE (100402 女) — the data spec's wire token
    gender: 100402,
    birthDate: '1988-02-14',
    phone: '13800000001',
    archiveStatus: 'RESOLVED',
    createTime: '2026-11-20 15:00:00',
    updateTime: '2026-12-01 15:47:00',
    ...partial,
  }
}

function pageFixture(records: PatientArchive[]) {
  return { records, total: records.length, size: 20, current: 1, pages: 1 }
}

function renderPage() {
  return render(
    <ConfigProvider theme={themeConfig}>
      <PatientArchivePage />
    </ConfigProvider>,
  )
}

describe('患者档案修正页 (web-patient-archive)', () => {
  beforeEach(() => {
    vi.clearAllMocks()
    history.replaceState(null, '', '/system/patients')
    // the dict cache must not leak across suites (the worklist test's guard)
    invalidateDictItemsCache()
    useAuthStore.getState().setSession({
      perms: ['patient:archive:list', 'patient:archive:update'],
    })
    // the gender vocabulary (dict 1004): the page resolves the stored dict CODE
    // through it (100401 男 / 100402 女 / 100403 未知)
    vi.mocked(dictsApi.fetchDictItemsById).mockImplementation(async (catalId: number) =>
      catalId === 1004
        ? [
            { code: 100401, value: '男' },
            { code: 100402, value: '女' },
            { code: 100403, value: '未知' },
          ] as never
        : [] as never,
    )
    vi.mocked(patientsApi.pagePatientArchives).mockResolvedValue(
      pageFixture([
        archive({ id: 103 }),
        archive({
          id: 104,
          name: '李慕青',
          patId: 'P00000200',
          // gender/birthDate ride NULL — the no-data-no-display probe row (the
          // cell renders BLANK, never a 未知 word or an em-dash filler)
          gender: null,
          birthDate: null,
          archiveStatus: 'PROVISIONAL',
          createTime: '2026-11-28 09:12:00',
          updateTime: '2026-11-28 09:12:00',
        }),
      ]) as never,
    )
    vi.mocked(patientsApi.getPatientArchive).mockResolvedValue(archive({ id: 103 }) as never)
    vi.mocked(patientsApi.updatePatientArchive).mockResolvedValue(archive({ id: 103 }) as never)
  })

  it('the query band drives the paged list with the typed filters verbatim', async () => {
    renderPage()
    // the mount auto-load: the empty-band page query
    await screen.findByText('张曼')
    expect(patientsApi.pagePatientArchives).toHaveBeenCalledWith({
      pageNum: 1,
      pageSize: 20,
      idNo: '',
      cardNo: '',
      name: '',
    })
    // the pager owns the OPS counter — ONE copy (the tool-row trailing retired,
    // user ruling 2026-12-02: 不要乱加 div)
    expect(screen.getAllByText(/共 2 条/)).toHaveLength(1)
    // ...and the size changer rides (the standard 20 条/页 select)
    expect(document.querySelector('.ant-pagination-options-size-changer')).toBeTruthy()
    // 证件号 + 就诊卡号 (mono inputs) ride the query verbatim
    fireEvent.change(screen.getByLabelText('证件号条件'), {
      target: { value: '330106198802140527' },
    })
    fireEvent.click(screen.getByRole('button', { name: /查询/ }))
    await waitFor(() =>
      expect(patientsApi.pagePatientArchives).toHaveBeenLastCalledWith(
        expect.objectContaining({ pageNum: 1, idNo: '330106198802140527' }),
      ),
    )
    fireEvent.change(screen.getByLabelText('就诊卡号条件'), {
      target: { value: 'M0001120001' },
    })
    fireEvent.click(screen.getByRole('button', { name: /查询/ }))
    await waitFor(() =>
      expect(patientsApi.pagePatientArchives).toHaveBeenLastCalledWith(
        expect.objectContaining({ cardNo: 'M0001120001', idNo: '330106198802140527' }),
      ),
    )
    // the list rides the station table grammar (patient-archive-page-sync, user
    // rulings 2026-12-03: the /us/worklist list style, 项目级统一) — the two-line
    // patient cell: L1 name 20px/500, L2 性别·年龄 16px/500 default ink
    const nameSpan = screen.getByText('张曼') as HTMLElement
    expect(nameSpan.style.fontSize).toBe('20px')
    expect(nameSpan.style.fontWeight).toBe('500')
    // the patient cell's L2 carries the computed age ALONE (the 2026-12-03
    // ruling: the list is small — 性别 rides its own narrow column)
    expect(screen.getByText('38岁')).toBeInTheDocument()
    const genderCell = screen.getByText('女').closest('td') as HTMLElement
    expect(genderCell.getAttribute('data-col')).toBe('gender')
    expect(genderCell.style.textAlign).toBe('center')
    // the stamp family: centered + nowrap at the DEFAULT font (the mono audit
    // family retires); the STORED birth date rides its own column
    const birthCell = screen.getByText('1988-02-14').closest('td') as HTMLElement
    expect(birthCell.style.textAlign).toBe('center')
    expect(birthCell.style.whiteSpace).toBe('nowrap')
    expect(birthCell.style.fontFamily).toBe('')
    // 没有数据不要显示 (project rule 2026-12-03): the row stripe is OFF (one hue
    // on every row carries no data) and absent values render BLANK — never an
    // em-dash filler, never a 未知 placeholder word
    const row103 = nameSpan.closest('tr') as HTMLElement
    expect(row103.querySelector('[data-stripe]')).toBeNull()
    const row104 = screen.getByText('李慕青').closest('tr') as HTMLElement
    expect((row104.querySelector('td[data-col="birthDate"]') as HTMLElement).textContent).toBe('')
    expect((row104.querySelector('td[data-col="gender"]') as HTMLElement).textContent).toBe('')
    expect(screen.queryByText('—')).not.toBeInTheDocument()
    expect(screen.queryByText('未知')).not.toBeInTheDocument()
    // the 档案状态 pill = the RCP status-tag grammar (black text + pastel fill +
    // solid hue hairline); the PROVISIONAL row rides amber
    const bluePill = document.querySelector('[data-status-hue="blue"]') as HTMLElement
    expect(bluePill.textContent).toBe('已建档')
    expect(bluePill.style.borderRadius).toBe('999px')
    expect(bluePill.style.padding).toBe('6px 12px')
    const amberPill = document.querySelector('[data-status-hue="amber"]') as HTMLElement
    expect(amberPill.textContent).toBe('预建档')
    // the 操作 header's refresh glyph re-reads the CURRENT filters (the console
    // idiom — NO 重置 button in the band; the inputs' allowClear covers clearing,
    // user ruling 2026-12-02 参考 /system/users 统一)
    fireEvent.click(screen.getAllByRole('button', { name: '刷新列表' })[0])
    await waitFor(() => expect(patientsApi.pagePatientArchives).toHaveBeenCalledTimes(4))
  })

  it('修正档案 opens the drawer; 保存 posts the five editable fields and re-reads', async () => {
    renderPage()
    await screen.findByText('张曼')
    fireEvent.click(screen.getAllByRole('button', { name: '修正档案' })[0])
    // the drawer prefills from the by-id detail (the deep-link parity read)
    expect(patientsApi.getPatientArchive).toHaveBeenCalledWith(103)
    await screen.findByLabelText('姓名')
    expect((screen.getByLabelText('姓名') as HTMLInputElement).value).toBe('张曼')
    expect((screen.getByLabelText('证件号') as HTMLInputElement).value).toBe('330106198802140527')
    // the locked strip stays read-only (档案号/建档/最近修正 — no inputs)
    expect(screen.getByText('P00000100')).toBeInTheDocument()
    expect(screen.queryByLabelText('档案号')).not.toBeInTheDocument()
    // save the unchanged idNo (no confirm) — the FIVE-field block posts
    fireEvent.change(screen.getByLabelText('姓名'), { target: { value: '张曼乙' } })
    fireEvent.click(screen.getByRole('button', { name: '保存档案' }))
    await waitFor(() =>
      expect(patientsApi.updatePatientArchive).toHaveBeenCalledWith(
        103,
        expect.objectContaining({
          idType: '01',
          name: '张曼乙',
          idNo: '330106198802140527',
          gender: 100402,
          phone: '13800000001',
        }),
      ),
    )
    // the list re-reads after the save (the corrected row shows)
    await waitFor(() => expect(patientsApi.pagePatientArchives).toHaveBeenCalledTimes(2))
  })

  it('a 证件号 diff asks before saving (never a silent overwrite)', async () => {
    renderPage()
    await screen.findByText('张曼')
    fireEvent.click(screen.getAllByRole('button', { name: '修正档案' })[0])
    await screen.findByLabelText('姓名')
    fireEvent.change(screen.getByLabelText('证件号'), {
      target: { value: '330106199901010019' },
    })
    fireEvent.click(screen.getByRole('button', { name: '保存档案' }))
    // the confirmation names the duplicate-archive detection before the post
    expect(await screen.findByText(/重复档案/)).toBeInTheDocument()
    expect(patientsApi.updatePatientArchive).not.toHaveBeenCalled()
    fireEvent.click(screen.getByRole('button', { name: '确认保存' }))
    await waitFor(() => expect(patientsApi.updatePatientArchive).toHaveBeenCalled())
  })

  it('a merged refusal surfaces verbatim', async () => {
    vi.mocked(patientsApi.updatePatientArchive).mockRejectedValue(
      new ApiError('A0715', '该档案已合并入其他主档，不可修正') as never,
    )
    renderPage()
    await screen.findByText('张曼')
    fireEvent.click(screen.getAllByRole('button', { name: '修正档案' })[0])
    await screen.findByLabelText('姓名')
    fireEvent.change(screen.getByLabelText('姓名'), { target: { value: '张曼乙' } })
    fireEvent.click(screen.getByRole('button', { name: '保存档案' }))
    expect(await screen.findByText('该档案已合并入其他主档，不可修正')).toBeInTheDocument()
  })

  it('the deep link opens the patient drawer pre-selected', async () => {
    history.replaceState(null, '', '/system/patients?patUid=104')
    renderPage()
    // the patUid rides the by-id read and the drawer opens WITHOUT the operator
    // touching the list (the amendment-drawer 档案纠错 landing)
    await waitFor(() => expect(patientsApi.getPatientArchive).toHaveBeenCalledWith(104))
    await screen.findByLabelText('姓名')
    expect((screen.getByLabelText('姓名') as HTMLInputElement).value).toBe('张曼')
    expect(screen.getByText('P00000100')).toBeInTheDocument()
  })

  it('the list rides the station fill mode — the card clips, the table scrolls inside (2026-12-03)', async () => {
    renderPage()
    await screen.findByText('张曼')
    // the station fill idiom (the worklist table-area mirror): the card clips
    // its height and the table scrolls INSIDE — the pager keeps its 48px and
    // narrow viewports scroll horizontally instead of squeezing columns
    const card = document.querySelector('[data-list-card]') as HTMLElement
    expect(card).toBeTruthy()
    expect(card.style.overflow).toBe('hidden')
    expect(card.style.display).toBe('flex')
    const scrollZone = card.firstElementChild as HTMLElement
    expect(scrollZone.style.overflowX).toBe('auto')
  })

  it('an unprivileged session degrades honestly (no fabricated rows)', async () => {    useAuthStore.getState().setSession({ perms: [] })
    vi.mocked(patientsApi.pagePatientArchives).mockRejectedValue(
      new ApiError('A0301', '无访问权限') as never,
    )
    renderPage()
    // no 修正 affordance without the update perm
    expect(screen.queryByRole('button', { name: '修正档案' })).not.toBeInTheDocument()
    fireEvent.click(screen.getByRole('button', { name: /查询/ }))
    // the deny envelope surfaces verbatim — never a fabricated empty result
    expect(await screen.findByText('无访问权限')).toBeInTheDocument()
    expect(screen.queryByText('张曼')).not.toBeInTheDocument()
  })
})
