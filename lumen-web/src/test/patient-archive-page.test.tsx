import { fireEvent, render, screen, waitFor } from '@testing-library/react'
import { ConfigProvider } from 'antd'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import PatientArchivePage from '@/pages/system/patients'
import * as patientsApi from '@/api/patients'
import type { PatientArchive } from '@/api/patients'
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

function archive(partial: Partial<PatientArchive> & { id: number }): PatientArchive {
  return {
    patId: 'P00000100',
    idType: '01',
    idNo: '330106198802140527',
    name: '张曼',
    pinyin: 'zhangman',
    gender: 2,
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
    useAuthStore.getState().setSession({
      perms: ['patient:archive:list', 'patient:archive:update'],
    })
    vi.mocked(patientsApi.pagePatientArchives).mockResolvedValue(
      pageFixture([
        archive({ id: 103 }),
        archive({
          id: 104,
          name: '李慕青',
          patId: 'P00000200',
          idNo: '330108199706030028',
          phone: '13800001111',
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
    // the number columns read the mono family (the audit-echo grammar)
    const idCell = screen.getByText('330106198802140527').closest('td') as HTMLElement
    expect(idCell).toBeTruthy()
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
          gender: 2,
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

  it('the list rides the scrollX fill mode — narrow viewports scroll horizontally, never squeeze (2026-12-02 ruling)', async () => {
    renderPage()
    await screen.findByText('张曼')
    // the ConsoleTable fill idiom (the logs/users audit, shared layer): the card
    // clips its height and the table scrolls INSIDE — the pager keeps its 48px
    const card = document.querySelector('.lumen-console-table')?.parentElement
    expect(card).toHaveClass('lumen-console-table-fill')
    expect(card?.style.overflow).toBe('hidden')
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
