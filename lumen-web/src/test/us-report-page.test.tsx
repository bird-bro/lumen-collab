import { render, screen } from '@testing-library/react'
import { ConfigProvider } from 'antd'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import UsReportPage from '@/pages/us/report'
import * as usReportApi from '@/api/us-report'
import * as dictsApi from '@/api/dicts'
import { invalidateDictItemsCache } from '@/utils/dict-items'
import { useAuthStore } from '@/stores/auth'
import { useNavigate, useParams } from 'react-router-dom'
import { themeConfig } from '@/theme'

/**
 * The US report workbench (us-report-workflow-web spec delta `web-us-station`
 * § Diagnosis Page Shell + Diagnosis Queue Rail) — task 1.3's RED test: the
 * page and the api seams do not exist yet; this file greens across tasks
 * 2.1-2.3 (shell + api clients) and stays the slot-contract net for the
 * shared rail consumption.
 *
 * Stubbing idiom mirrors us-registration-page.test.tsx (api seam mocked —
 * no page data flows through a mock at runtime, ruling 2026-11-05).
 */
vi.mock('@/api/us-report')
vi.mock('@/api/dicts')
vi.mock('react-router-dom', async (importOriginal) => ({
  ...(await importOriginal<typeof import('react-router-dom')>()),
  useNavigate: vi.fn(),
  useParams: vi.fn(),
}))

const REPORT_PERMS = [
  'us:report:enter', 'us:report:draft', 'us:report:submit', 'us:report:abandon',
  'us:report:capture', 'us:report:paste', 'us:report:order', 'us:report:history',
]

const navigateFn = vi.fn()

describe('US report workbench (spec: web-us-station § Diagnosis Page Shell)', () => {
  beforeEach(() => {
    vi.clearAllMocks()
    vi.mocked(useNavigate).mockReturnValue(navigateFn)
    vi.mocked(useParams).mockReturnValue({ orderId: '33' })
    invalidateDictItemsCache()
    useAuthStore.getState().setSession({ perms: REPORT_PERMS })
    vi.mocked(dictsApi.fetchDictItemsById).mockImplementation(async (catalId: number) => {
      if (catalId === 1032) {
        // the 1032 报告状态 catalog (us-report-status-dict-sev): the merged
        // 待诊断 chip owns REGISTERED+IN_EXAM (the bridge contract)
        return [
          { code: 103201, value: '待诊断', tag: 'blue' },
          { code: 103202, value: '诊断中', tag: 'amber' },
          { code: 103203, value: '已诊断', tag: 'green' },
          { code: 103204, value: '已打印', tag: 'green' },
          { code: 103205, value: '已取消', tag: 'gray' },
        ]
      }
      if (catalId === 1004) {
        return [
          { code: 1, value: '男' },
          { code: 2, value: '女' },
        ]
      }
      return []
    })
    vi.mocked(usReportApi.enterReport).mockResolvedValue({
      report: { orderId: 33, content: { version: 1, sections: [], findingsText: '', impression: '' } },
      images: [],
      captures: [],
    } as never)
  })

  it('renders the three-column shell with the far-right icon rail (locked viewport)', async () => {
    render(
      <ConfigProvider theme={themeConfig}>
        <UsReportPage />
      </ConfigProvider>,
    )
    // the shell anchors: the queue rail, the report paper, the side rail
    expect(await screen.findByLabelText('报告侧栏')).toBeInTheDocument()
    expect(screen.getByLabelText('日期导航')).toBeInTheDocument()
    // the lock is OURS on enter (the enter call carries the order)
    expect(usReportApi.enterReport).toHaveBeenCalled()
  })

  it('renders the queue rail slots: 1032 chips + 呼叫 + 我·锁定 + the room dropdown', async () => {
    render(
      <ConfigProvider theme={themeConfig}>
        <UsReportPage />
      </ConfigProvider>,
    )
    // the 1032 chip set in dict sort order (the merged 待诊断 chip)
    const chips = [...document.querySelectorAll('[role="button"][data-status-hue]')]
    expect(chips.map((el) => el.getAttribute('aria-label'))).toEqual([
      '待诊断 1',
      '诊断中 0',
      '已诊断 0',
      '已打印 0',
      '已取消 0',
    ])
    // the quick search row carries the room dropdown (Station Room Directory)
    expect(screen.getByLabelText('快速查询')).toBeInTheDocument()
    expect(screen.getByLabelText('检查室条件')).toBeInTheDocument()
    // the queue cards share the station anatomy with the report slots
    expect(await screen.findAllByText('张三')).toBeTruthy()
    expect(screen.getByLabelText('呼叫')).toBeInTheDocument()
    expect(screen.getByText('我 · 锁定')).toBeInTheDocument()
  })
})
