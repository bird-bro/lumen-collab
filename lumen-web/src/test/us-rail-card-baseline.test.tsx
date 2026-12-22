import { render, screen } from '@testing-library/react'
import { ConfigProvider } from 'antd'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import UsRegistrationPage from '@/pages/us/registration'
import * as usOrdersApi from '@/api/us-orders'
import type { UsOrderStatus, UsOrderView } from '@/api/us-orders'
import * as examItemApi from '@/api/exam-item'
import * as dictsApi from '@/api/dicts'
import { invalidateDictItemsCache } from '@/utils/dict-items'
import { useAuthStore } from '@/stores/auth'
import { useNavigate } from 'react-router-dom'
import { themeConfig } from '@/theme'

/**
 * The RAIL CARD BYTE BASELINE (us-report-workflow-web task 1.1 — the shared
 * rail extraction gate): captures the CURRENT narrow-rail card DOM (the
 * `us-ocard` outerHTML, byte-for-byte) plus the shell's aria-anchor set BEFORE
 * the QueueRail/QueueOrderCard extraction. Task 1.2 (the byte-faithful
 * refactor) MUST keep this file green UNCHANGED — the snapshot IS the
 * equivalence proof; the shell anchors pin the QueueRail surface.
 *
 * The datenav text (the live date) is deliberately OUT of the snapshots — it
 * is date-unstable; the shell pins structure via aria-labels/ids instead.
 *
 * Stubbing idiom mirrors us-registration-page.test.tsx verbatim (the api seam
 * is mocked — no page data flows through a mock at runtime, ruling 2026-11-05).
 */
vi.mock('@/api/us-orders')
vi.mock('@/api/search-filters')
vi.mock('@/api/exam-item', async (importOriginal) => ({
  ...(await importOriginal<typeof examItemApi>()),
  pageExamItems: vi.fn(),
}))
vi.mock('@/api/dicts')
vi.mock('react-router-dom', async (importOriginal) => ({
  ...(await importOriginal<typeof import('react-router-dom')>()),
  useNavigate: vi.fn(),
}))

const BASE_PERMS = ['us:order:list', 'us:order:create', 'us:order:update', 'us:order:cancel']

const navigateFn = vi.fn()

function orderView(partial: Partial<UsOrderView> & { orderId: number }): UsOrderView {
  return {
    accessionNo: 'US26000001',
    status: 'REGISTERED',
    patientUid: 101,
    patientSnapshot: { name: '张三', patId: 'P00000100', gender: 1, phone: '13800000001' },
    examItems: [{ itemId: 1, itemName: '腹部彩超' }],
    emgFlag: 0,
    cancelReason: null,
    createTime: '2026-11-20 15:00:00',
    createBy: null,
    registrarName: null,
    registrationType: null,
    bookingTime: null,
    roomId: null,
    deviceId: null,
    deviceName: null,
    roomName: null,
    pregnancyStatus: null,
    gestationalWeeks: null,
    note: null,
    applyDept: null,
    applyDoctor: null,
    applyTime: null,
    applyDeptId: null,
    applyDoctorId: null,
    examType: null,
    examBody: null,
    ...partial,
  }
}

function pageFixture(records: UsOrderView[]) {
  return { records, total: records.length, size: 20, current: 1, pages: 1 }
}

const ZERO_COUNTS: Record<UsOrderStatus, number> = {
  REGISTERED: 0,
  IN_EXAM: 0,
  IN_DIAGNOSIS: 0,
  COMPLETED: 0,
  PRINTED: 0,
  CANCELLED: 0,
}

/** 四卡覆盖全部卡片解剖变体：蓝条 / 红框急 / 绿条已诊断 / 斜纹取消。 */
const BASE_ROWS: UsOrderView[] = [
  orderView({ orderId: 11, status: 'REGISTERED', bookingTime: '2026-11-25 09:17:00' }),
  orderView({
    orderId: 12,
    status: 'REGISTERED',
    accessionNo: 'US26000002',
    patientUid: 102,
    patientSnapshot: { name: '李四', patId: 'P00000101', gender: 1, phone: '13800000002' },
    emgFlag: 1,
  }),
  orderView({
    orderId: 13,
    status: 'COMPLETED',
    accessionNo: 'US26000003',
    patientUid: 103,
    patientSnapshot: { name: '王五', patId: 'P00000102', gender: 2, phone: '13800000003' },
    createTime: '2026-11-20 08:47:00',
  }),
  orderView({
    orderId: 14,
    status: 'CANCELLED',
    accessionNo: 'US26000004',
    patientUid: 104,
    patientSnapshot: { name: '赵六', patId: 'P00000103', gender: 2, phone: '13800000004' },
    cancelReason: '患者放弃',
    createTime: '2026-11-20 08:20:00',
  }),
]

function renderPage() {
  return render(
    <ConfigProvider theme={themeConfig}>
      <UsRegistrationPage />
    </ConfigProvider>,
  )
}

describe('us rail card byte baseline (task 1.1 — the extraction gate)', () => {
  beforeEach(() => {
    vi.clearAllMocks()
    vi.mocked(useNavigate).mockReturnValue(navigateFn)
    invalidateDictItemsCache()
    useAuthStore.getState().setSession({ perms: BASE_PERMS })
    vi.mocked(usOrdersApi.listStationRooms).mockResolvedValue([
      { id: 1, name: '1 号诊室' },
      { id: 2, name: '2 号诊室' },
    ])
    vi.mocked(usOrdersApi.listSlotOptions).mockResolvedValue({
      configured: true,
      slots: [
        { start: '09:00', end: '09:30', booked: 0, capacity: 4 },
        { start: '09:30', end: '10:00', booked: 3, capacity: 4 },
        { start: '10:00', end: '10:30', booked: 4, capacity: 4 },
      ],
    })
    vi.mocked(usOrdersApi.statusCounts).mockResolvedValue({
      ...ZERO_COUNTS,
      REGISTERED: 2,
      COMPLETED: 1,
      CANCELLED: 1,
    })
    vi.mocked(dictsApi.fetchDictItemsMap).mockResolvedValue({
      // the 1004 codes MATCH the fixture gender values (1/2) — resolveDictLabel's
      // raw-code fallback would otherwise render the numeric code on the cards
      1004: [
        { code: 1, value: '男' },
        { code: 2, value: '女' },
        { code: 3, value: '未知' },
      ],
      1023: [
        { code: 1, value: '门诊' },
        { code: 2, value: '住院' },
        { code: 3, value: '急诊' },
        { code: 4, value: '体检' },
      ],
      1031: [
        { code: 103101, value: '已登记', tag: 'blue' },
        { code: 103102, value: '检查中', tag: 'amber' },
        { code: 103103, value: '诊断中', tag: 'amber' },
        { code: 103104, value: '已完成', tag: 'green' },
        { code: 103105, value: '已打印', tag: 'green' },
        { code: 103106, value: '已取消', tag: 'gray' },
      ],
    })
    vi.mocked(usOrdersApi.pageOrders).mockResolvedValue(pageFixture(BASE_ROWS) as never)
  })

  it('pins the four-card anatomy byte-for-byte (the QueueOrderCard gate)', async () => {
    renderPage()
    expect(await screen.findAllByText('张三')).toBeTruthy()
    // the dict-resolved gate: cards paint BEFORE the gender catalog resolves —
    // wait for the resolved label so the snapshot captures the steady state
    expect((await screen.findAllByText('男')).length).toBeGreaterThanOrEqual(1)
    const cards = [...document.querySelectorAll('.us-ocard')]
    expect(cards).toHaveLength(4)
    expect(cards.map((el) => el.outerHTML).join('\n\n')).toMatchInlineSnapshot(`
      "<div class="us-ocard" data-stripe="blue" style="position: relative; overflow: hidden; flex-shrink: 0; border-width: 1px 1px 1px medium; border-style: solid solid solid none; border-color: rgb(240, 240, 240) rgb(240, 240, 240) rgb(240, 240, 240) currentcolor; border-image: none; border-radius: 8px; background: rgb(255, 255, 255); padding: 9px 12px 11px 14px;"><span aria-hidden="true" data-stripe="true" style="position: absolute; left: 0px; top: 0px; bottom: 0px; width: 4px; background: rgb(49, 120, 252);"></span><div style="display: flex; align-items: center; gap: 6px;"><span style="display: flex; align-items: center; gap: 5px; min-width: 0px;"><span style="font-size: 18px; font-weight: 500; overflow: hidden; text-overflow: ellipsis; white-space: nowrap;" title="张三">张三</span><span style="flex: 0 0 auto; margin-left: 8px; font-size: 16px; font-weight: 500; color: rgb(51, 51, 51); white-space: nowrap;">男</span></span><span style="display: flex; align-items: center; gap: 4px; margin-left: auto; flex: 0 0 auto;"><div style="display: flex; align-items: center; gap: 2px;"><button aria-label="修改登记单" aria-describedby="test-id" type="button" class="ant-btn css-dev-only-do-not-override-1mcra3g ant-btn-text ant-btn-color-default ant-btn-variant-text ant-btn-sm ant-btn-icon-only"><span class="ant-btn-icon"><span role="img" aria-label="edit" style="color: rgb(49, 120, 252);" class="anticon anticon-edit"><svg viewBox="64 64 896 896" focusable="false" data-icon="edit" width="1em" height="1em" fill="currentColor" aria-hidden="true"><path d="M257.7 752c2 0 4-.2 6-.5L431.9 722c2-.4 3.9-1.3 5.3-2.8l423.9-423.9a9.96 9.96 0 000-14.1L694.9 114.9c-1.9-1.9-4.4-2.9-7.1-2.9s-5.2 1-7.1 2.9L256.8 538.8c-1.5 1.5-2.4 3.3-2.8 5.3l-29.5 168.2a33.5 33.5 0 009.4 29.8c6.6 6.4 14.9 9.9 23.8 9.9zm67.4-174.4L687.8 215l73.3 73.3-362.7 362.6-88.9 15.7 15.6-89zM880 836H144c-17.7 0-32 14.3-32 32v36c0 4.4 3.6 8 8 8h784c4.4 0 8-3.6 8-8v-36c0-17.7-14.3-32-32-32z"></path></svg></span></span></button><button aria-label="取消登记" aria-describedby="test-id" type="button" class="ant-btn css-dev-only-do-not-override-1mcra3g ant-btn-text ant-btn-color-default ant-btn-variant-text ant-btn-sm ant-btn-icon-only"><span class="ant-btn-icon"><span role="img" aria-label="close-circle" style="color: rgb(153, 153, 153);" class="anticon anticon-close-circle"><svg fill-rule="evenodd" viewBox="64 64 896 896" focusable="false" data-icon="close-circle" width="1em" height="1em" fill="currentColor" aria-hidden="true"><path d="M512 64c247.4 0 448 200.6 448 448S759.4 960 512 960 64 759.4 64 512 264.6 64 512 64zm0 76c-205.4 0-372 166.6-372 372s166.6 372 372 372 372-166.6 372-372-166.6-372-372-372zm128.01 198.83c.03 0 .05.01.09.06l45.02 45.01a.2.2 0 01.05.09.12.12 0 010 .07c0 .02-.01.04-.05.08L557.25 512l127.87 127.86a.27.27 0 01.05.06v.02a.12.12 0 010 .07c0 .03-.01.05-.05.09l-45.02 45.02a.2.2 0 01-.09.05.12.12 0 01-.07 0c-.02 0-.04-.01-.08-.05L512 557.25 384.14 685.12c-.04.04-.06.05-.08.05a.12.12 0 01-.07 0c-.03 0-.05-.01-.09-.05l-45.02-45.02a.2.2 0 01-.05-.09.12.12 0 010-.07c0-.02.01-.04.06-.08L466.75 512 338.88 384.14a.27.27 0 01-.05-.06l-.01-.02a.12.12 0 010-.07c0-.03.01-.05.05-.09l45.02-45.02a.2.2 0 01.09-.05.12.12 0 01.07 0c.02 0 .04.01.08.06L512 466.75l127.86-127.86c.04-.05.06-.06.08-.06a.12.12 0 01.07 0z"></path></svg></span></span></button></div></span></div><div style="height: 1px; background: rgb(240, 240, 240); margin-top: 7px;"></div><div style="margin-top: 7px; display: flex; align-items: flex-start; gap: 2px;"><div style="flex: 1 1 0%; min-width: 0px; font-size: 14px; color: rgb(102, 102, 102); line-height: 1.5; display: -webkit-box; -webkit-box-orient: vertical; -webkit-line-clamp: 1; overflow: hidden;">腹部彩超</div></div><div style="font-size: 16px; color: rgb(153, 153, 153); margin-top: 6px; display: flex; align-items: center; gap: 10px; font-family: monospace;"><span style="display: inline-flex; align-items: center; gap: 4px;"><svg viewBox="0 0 24 24" xmlns="http://www.w3.org/2000/svg" width="14" height="14" fill="currentColor" class="remixicon "><path d="M4 16V20H8V22H2V16H4ZM22 16V22H16V20H20V16H22ZM7.5 7C7.5 9.1416 8.99603 10.9338 11 11.3885L11 17H13L13.001 11.3883C15.0045 10.9332 16.5 9.14125 16.5 7H18.5C18.5 9.50729 17.0804 11.683 15.0011 12.7672L15 19H9L8.99992 12.7677C6.92007 11.6837 5.5 9.50769 5.5 7H7.5ZM12 5C13.3807 5 14.5 6.11929 14.5 7.5C14.5 8.88071 13.3807 10 12 10C10.6193 10 9.5 8.88071 9.5 7.5C9.5 6.11929 10.6193 5 12 5ZM8 2V4L4 3.999V8H2V2H8ZM22 2V8H20V4H16V2H22Z"></path></svg>P00000100</span><span style="display: inline-flex; align-items: center; gap: 4px;"><span role="img" aria-label="barcode" style="font-size: 14px;" class="anticon anticon-barcode"><svg viewBox="64 64 896 896" focusable="false" data-icon="barcode" width="1em" height="1em" fill="currentColor" aria-hidden="true"><path d="M120 160H72c-4.4 0-8 3.6-8 8v688c0 4.4 3.6 8 8 8h48c4.4 0 8-3.6 8-8V168c0-4.4-3.6-8-8-8zm833 0h-48c-4.4 0-8 3.6-8 8v688c0 4.4 3.6 8 8 8h48c4.4 0 8-3.6 8-8V168c0-4.4-3.6-8-8-8zM200 736h112c4.4 0 8-3.6 8-8V168c0-4.4-3.6-8-8-8H200c-4.4 0-8 3.6-8 8v560c0 4.4 3.6 8 8 8zm321 0h48c4.4 0 8-3.6 8-8V168c0-4.4-3.6-8-8-8h-48c-4.4 0-8 3.6-8 8v560c0 4.4 3.6 8 8 8zm126 0h178c4.4 0 8-3.6 8-8V168c0-4.4-3.6-8-8-8H647c-4.4 0-8 3.6-8 8v560c0 4.4 3.6 8 8 8zm-255 0h48c4.4 0 8-3.6 8-8V168c0-4.4-3.6-8-8-8h-48c-4.4 0-8 3.6-8 8v560c0 4.4 3.6 8 8 8zm-79 64H201c-4.4 0-8 3.6-8 8v48c0 4.4 3.6 8 8 8h112c4.4 0 8-3.6 8-8v-48c0-4.4-3.6-8-8-8zm257 0h-48c-4.4 0-8 3.6-8 8v48c0 4.4 3.6 8 8 8h48c4.4 0 8-3.6 8-8v-48c0-4.4-3.6-8-8-8zm256 0H648c-4.4 0-8 3.6-8 8v48c0 4.4 3.6 8 8 8h178c4.4 0 8-3.6 8-8v-48c0-4.4-3.6-8-8-8zm-385 0h-48c-4.4 0-8 3.6-8 8v48c0 4.4 3.6 8 8 8h48c4.4 0 8-3.6 8-8v-48c0-4.4-3.6-8-8-8z"></path></svg></span>US26000001</span></div><div style="font-size: 16px; color: rgb(51, 51, 51); margin-top: 7px; display: flex; align-items: center; gap: 6px;"><span role="img" aria-label="检查时间" style="display: inline-flex; align-items: center; flex: 0 0 auto; gap: 4px; color: rgb(153, 153, 153);"><span role="img" aria-label="clock-circle" style="font-size: 16px;" class="anticon anticon-clock-circle"><svg viewBox="64 64 896 896" focusable="false" data-icon="clock-circle" width="1em" height="1em" fill="currentColor" aria-hidden="true"><path d="M512 64C264.6 64 64 264.6 64 512s200.6 448 448 448 448-200.6 448-448S759.4 64 512 64zm0 820c-205.4 0-372-166.6-372-372s166.6-372 372-372 372 166.6 372 372-166.6 372-372 372z"></path><path d="M686.7 638.6L544.1 535.5V288c0-4.4-3.6-8-8-8H488c-4.4 0-8 3.6-8 8v275.4c0 2.6 1.2 5 3.3 6.5l165.4 120.6c3.6 2.6 8.6 1.8 11.2-1.7l28.6-39c2.6-3.7 1.8-8.7-1.8-11.2z"></path></svg></span></span><span style="font-family: monospace; flex: 0 0 auto;">2026-11-25 09:17</span><span style="margin-left: auto; display: flex; align-items: center; gap: 4px; flex: 0 0 auto;"><span data-status-hue="blue" style="display: inline-flex; align-items: center; padding: 6px 12px; line-height: 1; border-radius: 999px; white-space: nowrap; font-weight: 500; font-size: 16px; border: 1px solid rgb(49, 120, 252); background: rgb(212, 233, 255); color: rgb(51, 51, 51);">已登记</span></span></div></div>

      <div class="us-ocard" data-stripe="blue" style="position: relative; overflow: hidden; flex-shrink: 0; border-width: 1px 1px 1px medium; border-style: solid solid solid none; border-color: rgb(255, 77, 79) rgb(255, 77, 79) rgb(255, 77, 79) currentcolor; border-image: none; border-radius: 8px; background: rgb(255, 255, 255); padding: 9px 12px 11px 14px;"><span aria-hidden="true" data-stripe="true" style="position: absolute; left: 0px; top: 0px; bottom: 0px; width: 4px; background: rgb(49, 120, 252);"></span><div style="display: flex; align-items: center; gap: 6px;"><span style="display: flex; align-items: center; gap: 5px; min-width: 0px;"><span style="font-size: 18px; font-weight: 500; overflow: hidden; text-overflow: ellipsis; white-space: nowrap;" title="李四">李四</span><span style="flex: 0 0 auto; margin-left: 8px; font-size: 16px; font-weight: 500; color: rgb(51, 51, 51); white-space: nowrap;">男</span></span><span style="display: flex; align-items: center; gap: 4px; margin-left: auto; flex: 0 0 auto;"><div style="display: flex; align-items: center; gap: 2px;"><button aria-label="修改登记单" aria-describedby="test-id" type="button" class="ant-btn css-dev-only-do-not-override-1mcra3g ant-btn-text ant-btn-color-default ant-btn-variant-text ant-btn-sm ant-btn-icon-only"><span class="ant-btn-icon"><span role="img" aria-label="edit" style="color: rgb(49, 120, 252);" class="anticon anticon-edit"><svg viewBox="64 64 896 896" focusable="false" data-icon="edit" width="1em" height="1em" fill="currentColor" aria-hidden="true"><path d="M257.7 752c2 0 4-.2 6-.5L431.9 722c2-.4 3.9-1.3 5.3-2.8l423.9-423.9a9.96 9.96 0 000-14.1L694.9 114.9c-1.9-1.9-4.4-2.9-7.1-2.9s-5.2 1-7.1 2.9L256.8 538.8c-1.5 1.5-2.4 3.3-2.8 5.3l-29.5 168.2a33.5 33.5 0 009.4 29.8c6.6 6.4 14.9 9.9 23.8 9.9zm67.4-174.4L687.8 215l73.3 73.3-362.7 362.6-88.9 15.7 15.6-89zM880 836H144c-17.7 0-32 14.3-32 32v36c0 4.4 3.6 8 8 8h784c4.4 0 8-3.6 8-8v-36c0-17.7-14.3-32-32-32z"></path></svg></span></span></button><button aria-label="取消登记" aria-describedby="test-id" type="button" class="ant-btn css-dev-only-do-not-override-1mcra3g ant-btn-text ant-btn-color-default ant-btn-variant-text ant-btn-sm ant-btn-icon-only"><span class="ant-btn-icon"><span role="img" aria-label="close-circle" style="color: rgb(153, 153, 153);" class="anticon anticon-close-circle"><svg fill-rule="evenodd" viewBox="64 64 896 896" focusable="false" data-icon="close-circle" width="1em" height="1em" fill="currentColor" aria-hidden="true"><path d="M512 64c247.4 0 448 200.6 448 448S759.4 960 512 960 64 759.4 64 512 264.6 64 512 64zm0 76c-205.4 0-372 166.6-372 372s166.6 372 372 372 372-166.6 372-372-166.6-372-372-372zm128.01 198.83c.03 0 .05.01.09.06l45.02 45.01a.2.2 0 01.05.09.12.12 0 010 .07c0 .02-.01.04-.05.08L557.25 512l127.87 127.86a.27.27 0 01.05.06v.02a.12.12 0 010 .07c0 .03-.01.05-.05.09l-45.02 45.02a.2.2 0 01-.09.05.12.12 0 01-.07 0c-.02 0-.04-.01-.08-.05L512 557.25 384.14 685.12c-.04.04-.06.05-.08.05a.12.12 0 01-.07 0c-.03 0-.05-.01-.09-.05l-45.02-45.02a.2.2 0 01-.05-.09.12.12 0 010-.07c0-.02.01-.04.06-.08L466.75 512 338.88 384.14a.27.27 0 01-.05-.06l-.01-.02a.12.12 0 010-.07c0-.03.01-.05.05-.09l45.02-45.02a.2.2 0 01.09-.05.12.12 0 01.07 0c.02 0 .04.01.08.06L512 466.75l127.86-127.86c.04-.05.06-.06.08-.06a.12.12 0 01.07 0z"></path></svg></span></span></button></div></span></div><div style="height: 1px; background: rgb(240, 240, 240); margin-top: 7px;"></div><div style="margin-top: 7px; display: flex; align-items: flex-start; gap: 2px;"><div style="flex: 1 1 0%; min-width: 0px; font-size: 14px; color: rgb(102, 102, 102); line-height: 1.5; display: -webkit-box; -webkit-box-orient: vertical; -webkit-line-clamp: 1; overflow: hidden;">腹部彩超</div></div><div style="font-size: 16px; color: rgb(153, 153, 153); margin-top: 6px; display: flex; align-items: center; gap: 10px; font-family: monospace;"><span style="display: inline-flex; align-items: center; gap: 4px;"><svg viewBox="0 0 24 24" xmlns="http://www.w3.org/2000/svg" width="14" height="14" fill="currentColor" class="remixicon "><path d="M4 16V20H8V22H2V16H4ZM22 16V22H16V20H20V16H22ZM7.5 7C7.5 9.1416 8.99603 10.9338 11 11.3885L11 17H13L13.001 11.3883C15.0045 10.9332 16.5 9.14125 16.5 7H18.5C18.5 9.50729 17.0804 11.683 15.0011 12.7672L15 19H9L8.99992 12.7677C6.92007 11.6837 5.5 9.50769 5.5 7H7.5ZM12 5C13.3807 5 14.5 6.11929 14.5 7.5C14.5 8.88071 13.3807 10 12 10C10.6193 10 9.5 8.88071 9.5 7.5C9.5 6.11929 10.6193 5 12 5ZM8 2V4L4 3.999V8H2V2H8ZM22 2V8H20V4H16V2H22Z"></path></svg>P00000101</span><span style="display: inline-flex; align-items: center; gap: 4px;"><span role="img" aria-label="barcode" style="font-size: 14px;" class="anticon anticon-barcode"><svg viewBox="64 64 896 896" focusable="false" data-icon="barcode" width="1em" height="1em" fill="currentColor" aria-hidden="true"><path d="M120 160H72c-4.4 0-8 3.6-8 8v688c0 4.4 3.6 8 8 8h48c4.4 0 8-3.6 8-8V168c0-4.4-3.6-8-8-8zm833 0h-48c-4.4 0-8 3.6-8 8v688c0 4.4 3.6 8 8 8h48c4.4 0 8-3.6 8-8V168c0-4.4-3.6-8-8-8zM200 736h112c4.4 0 8-3.6 8-8V168c0-4.4-3.6-8-8-8H200c-4.4 0-8 3.6-8 8v560c0 4.4 3.6 8 8 8zm321 0h48c4.4 0 8-3.6 8-8V168c0-4.4-3.6-8-8-8h-48c-4.4 0-8 3.6-8 8v560c0 4.4 3.6 8 8 8zm126 0h178c4.4 0 8-3.6 8-8V168c0-4.4-3.6-8-8-8H647c-4.4 0-8 3.6-8 8v560c0 4.4 3.6 8 8 8zm-255 0h48c4.4 0 8-3.6 8-8V168c0-4.4-3.6-8-8-8h-48c-4.4 0-8 3.6-8 8v560c0 4.4 3.6 8 8 8zm-79 64H201c-4.4 0-8 3.6-8 8v48c0 4.4 3.6 8 8 8h112c4.4 0 8-3.6 8-8v-48c0-4.4-3.6-8-8-8zm257 0h-48c-4.4 0-8 3.6-8 8v48c0 4.4 3.6 8 8 8h48c4.4 0 8-3.6 8-8v-48c0-4.4-3.6-8-8-8zm256 0H648c-4.4 0-8 3.6-8 8v48c0 4.4 3.6 8 8 8h178c4.4 0 8-3.6 8-8v-48c0-4.4-3.6-8-8-8zm-385 0h-48c-4.4 0-8 3.6-8 8v48c0 4.4 3.6 8 8 8h48c4.4 0 8-3.6 8-8v-48c0-4.4-3.6-8-8-8z"></path></svg></span>US26000002</span><span style="margin-left: auto; flex: 0 0 auto; font-size: 16px; font-weight: 500; color: rgb(255, 77, 79); white-space: nowrap;">急</span></div><div style="font-size: 16px; color: rgb(51, 51, 51); margin-top: 7px; display: flex; align-items: center; gap: 6px;"><span role="img" aria-label="检查时间" style="display: inline-flex; align-items: center; flex: 0 0 auto; gap: 4px; color: rgb(153, 153, 153);"><span role="img" aria-label="clock-circle" style="font-size: 16px;" class="anticon anticon-clock-circle"><svg viewBox="64 64 896 896" focusable="false" data-icon="clock-circle" width="1em" height="1em" fill="currentColor" aria-hidden="true"><path d="M512 64C264.6 64 64 264.6 64 512s200.6 448 448 448 448-200.6 448-448S759.4 64 512 64zm0 820c-205.4 0-372-166.6-372-372s166.6-372 372-372 372 166.6 372 372-166.6 372-372 372z"></path><path d="M686.7 638.6L544.1 535.5V288c0-4.4-3.6-8-8-8H488c-4.4 0-8 3.6-8 8v275.4c0 2.6 1.2 5 3.3 6.5l165.4 120.6c3.6 2.6 8.6 1.8 11.2-1.7l28.6-39c2.6-3.7 1.8-8.7-1.8-11.2z"></path></svg></span></span><span style="font-family: monospace; flex: 0 0 auto;">2026-11-20 15:00</span><span style="margin-left: auto; display: flex; align-items: center; gap: 4px; flex: 0 0 auto;"><span data-status-hue="blue" style="display: inline-flex; align-items: center; padding: 6px 12px; line-height: 1; border-radius: 999px; white-space: nowrap; font-weight: 500; font-size: 16px; border: 1px solid rgb(49, 120, 252); background: rgb(212, 233, 255); color: rgb(51, 51, 51);">已登记</span></span></div></div>

      <div class="us-ocard" data-stripe="green" style="position: relative; overflow: hidden; flex-shrink: 0; border-width: 1px 1px 1px medium; border-style: solid solid solid none; border-color: rgb(240, 240, 240) rgb(240, 240, 240) rgb(240, 240, 240) currentcolor; border-image: none; border-radius: 8px; background: rgb(255, 255, 255); padding: 9px 12px 11px 14px;"><span aria-hidden="true" data-stripe="true" style="position: absolute; left: 0px; top: 0px; bottom: 0px; width: 4px; background: rgb(82, 196, 26);"></span><div style="display: flex; align-items: center; gap: 6px;"><span style="display: flex; align-items: center; gap: 5px; min-width: 0px;"><span style="font-size: 18px; font-weight: 500; overflow: hidden; text-overflow: ellipsis; white-space: nowrap;" title="王五">王五</span><span style="flex: 0 0 auto; margin-left: 8px; font-size: 16px; font-weight: 500; color: rgb(51, 51, 51); white-space: nowrap;">女</span></span><span style="display: flex; align-items: center; gap: 4px; margin-left: auto; flex: 0 0 auto;"><div style="display: flex; align-items: center; gap: 2px;"><span style="color: rgb(153, 153, 153);">—</span></div></span></div><div style="height: 1px; background: rgb(240, 240, 240); margin-top: 7px;"></div><div style="margin-top: 7px; display: flex; align-items: flex-start; gap: 2px;"><div style="flex: 1 1 0%; min-width: 0px; font-size: 14px; color: rgb(102, 102, 102); line-height: 1.5; display: -webkit-box; -webkit-box-orient: vertical; -webkit-line-clamp: 1; overflow: hidden;">腹部彩超</div></div><div style="font-size: 16px; color: rgb(153, 153, 153); margin-top: 6px; display: flex; align-items: center; gap: 10px; font-family: monospace;"><span style="display: inline-flex; align-items: center; gap: 4px;"><svg viewBox="0 0 24 24" xmlns="http://www.w3.org/2000/svg" width="14" height="14" fill="currentColor" class="remixicon "><path d="M4 16V20H8V22H2V16H4ZM22 16V22H16V20H20V16H22ZM7.5 7C7.5 9.1416 8.99603 10.9338 11 11.3885L11 17H13L13.001 11.3883C15.0045 10.9332 16.5 9.14125 16.5 7H18.5C18.5 9.50729 17.0804 11.683 15.0011 12.7672L15 19H9L8.99992 12.7677C6.92007 11.6837 5.5 9.50769 5.5 7H7.5ZM12 5C13.3807 5 14.5 6.11929 14.5 7.5C14.5 8.88071 13.3807 10 12 10C10.6193 10 9.5 8.88071 9.5 7.5C9.5 6.11929 10.6193 5 12 5ZM8 2V4L4 3.999V8H2V2H8ZM22 2V8H20V4H16V2H22Z"></path></svg>P00000102</span><span style="display: inline-flex; align-items: center; gap: 4px;"><span role="img" aria-label="barcode" style="font-size: 14px;" class="anticon anticon-barcode"><svg viewBox="64 64 896 896" focusable="false" data-icon="barcode" width="1em" height="1em" fill="currentColor" aria-hidden="true"><path d="M120 160H72c-4.4 0-8 3.6-8 8v688c0 4.4 3.6 8 8 8h48c4.4 0 8-3.6 8-8V168c0-4.4-3.6-8-8-8zm833 0h-48c-4.4 0-8 3.6-8 8v688c0 4.4 3.6 8 8 8h48c4.4 0 8-3.6 8-8V168c0-4.4-3.6-8-8-8zM200 736h112c4.4 0 8-3.6 8-8V168c0-4.4-3.6-8-8-8H200c-4.4 0-8 3.6-8 8v560c0 4.4 3.6 8 8 8zm321 0h48c4.4 0 8-3.6 8-8V168c0-4.4-3.6-8-8-8h-48c-4.4 0-8 3.6-8 8v560c0 4.4 3.6 8 8 8zm126 0h178c4.4 0 8-3.6 8-8V168c0-4.4-3.6-8-8-8H647c-4.4 0-8 3.6-8 8v560c0 4.4 3.6 8 8 8zm-255 0h48c4.4 0 8-3.6 8-8V168c0-4.4-3.6-8-8-8h-48c-4.4 0-8 3.6-8 8v560c0 4.4 3.6 8 8 8zm-79 64H201c-4.4 0-8 3.6-8 8v48c0 4.4 3.6 8 8 8h112c4.4 0 8-3.6 8-8v-48c0-4.4-3.6-8-8-8zm257 0h-48c-4.4 0-8 3.6-8 8v48c0 4.4 3.6 8 8 8h48c4.4 0 8-3.6 8-8v-48c0-4.4-3.6-8-8-8zm256 0H648c-4.4 0-8 3.6-8 8v48c0 4.4 3.6 8 8 8h178c4.4 0 8-3.6 8-8v-48c0-4.4-3.6-8-8-8zm-385 0h-48c-4.4 0-8 3.6-8 8v48c0 4.4 3.6 8 8 8h48c4.4 0 8-3.6 8-8v-48c0-4.4-3.6-8-8-8z"></path></svg></span>US26000003</span></div><div style="font-size: 16px; color: rgb(51, 51, 51); margin-top: 7px; display: flex; align-items: center; gap: 6px;"><span role="img" aria-label="检查时间" style="display: inline-flex; align-items: center; flex: 0 0 auto; gap: 4px; color: rgb(153, 153, 153);"><span role="img" aria-label="clock-circle" style="font-size: 16px;" class="anticon anticon-clock-circle"><svg viewBox="64 64 896 896" focusable="false" data-icon="clock-circle" width="1em" height="1em" fill="currentColor" aria-hidden="true"><path d="M512 64C264.6 64 64 264.6 64 512s200.6 448 448 448 448-200.6 448-448S759.4 64 512 64zm0 820c-205.4 0-372-166.6-372-372s166.6-372 372-372 372 166.6 372 372-166.6 372-372 372z"></path><path d="M686.7 638.6L544.1 535.5V288c0-4.4-3.6-8-8-8H488c-4.4 0-8 3.6-8 8v275.4c0 2.6 1.2 5 3.3 6.5l165.4 120.6c3.6 2.6 8.6 1.8 11.2-1.7l28.6-39c2.6-3.7 1.8-8.7-1.8-11.2z"></path></svg></span></span><span style="font-family: monospace; flex: 0 0 auto;">2026-11-20 08:47</span><span style="margin-left: auto; display: flex; align-items: center; gap: 4px; flex: 0 0 auto;"><span data-status-hue="green" style="display: inline-flex; align-items: center; padding: 6px 12px; line-height: 1; border-radius: 999px; white-space: nowrap; font-weight: 500; font-size: 16px; border: 1px solid rgb(82, 196, 26); background: rgb(217, 247, 190); color: rgb(51, 51, 51);">已完成</span></span></div></div>

      <div class="us-ocard" data-stripe="hatch" style="position: relative; overflow: hidden; flex-shrink: 0; border-width: 1px 1px 1px medium; border-style: solid solid solid none; border-color: rgb(240, 240, 240) rgb(240, 240, 240) rgb(240, 240, 240) currentcolor; border-image: none; border-radius: 8px; background: rgb(255, 255, 255); padding: 9px 12px 11px 14px; opacity: 0.55;"><span aria-hidden="true" data-stripe="true" style="position: absolute; left: 0px; top: 0px; bottom: 0px; width: 4px; background: repeating-linear-gradient(45deg, rgba(0, 0, 0, 0.25) 0 3px, transparent 3px 6px);"></span><div style="display: flex; align-items: center; gap: 6px;"><span style="display: flex; align-items: center; gap: 5px; min-width: 0px;"><span style="font-size: 18px; font-weight: 500; overflow: hidden; text-overflow: ellipsis; white-space: nowrap;" title="赵六">赵六</span><span style="flex: 0 0 auto; margin-left: 8px; font-size: 16px; font-weight: 500; color: rgb(51, 51, 51); white-space: nowrap;">女</span></span><span style="display: flex; align-items: center; gap: 4px; margin-left: auto; flex: 0 0 auto;"><div style="display: flex; align-items: center; gap: 2px;"><span style="color: rgb(153, 153, 153);">—</span></div></span></div><div style="height: 1px; background: rgb(240, 240, 240); margin-top: 7px;"></div><div style="margin-top: 7px; display: flex; align-items: flex-start; gap: 2px;"><div style="flex: 1 1 0%; min-width: 0px; font-size: 14px; color: rgb(102, 102, 102); line-height: 1.5; display: -webkit-box; -webkit-box-orient: vertical; -webkit-line-clamp: 1; overflow: hidden;">腹部彩超</div></div><div style="font-size: 16px; color: rgb(153, 153, 153); margin-top: 6px; display: flex; align-items: center; gap: 10px; font-family: monospace;"><span style="display: inline-flex; align-items: center; gap: 4px;"><svg viewBox="0 0 24 24" xmlns="http://www.w3.org/2000/svg" width="14" height="14" fill="currentColor" class="remixicon "><path d="M4 16V20H8V22H2V16H4ZM22 16V22H16V20H20V16H22ZM7.5 7C7.5 9.1416 8.99603 10.9338 11 11.3885L11 17H13L13.001 11.3883C15.0045 10.9332 16.5 9.14125 16.5 7H18.5C18.5 9.50729 17.0804 11.683 15.0011 12.7672L15 19H9L8.99992 12.7677C6.92007 11.6837 5.5 9.50769 5.5 7H7.5ZM12 5C13.3807 5 14.5 6.11929 14.5 7.5C14.5 8.88071 13.3807 10 12 10C10.6193 10 9.5 8.88071 9.5 7.5C9.5 6.11929 10.6193 5 12 5ZM8 2V4L4 3.999V8H2V2H8ZM22 2V8H20V4H16V2H22Z"></path></svg>P00000103</span><span style="display: inline-flex; align-items: center; gap: 4px;"><span role="img" aria-label="barcode" style="font-size: 14px;" class="anticon anticon-barcode"><svg viewBox="64 64 896 896" focusable="false" data-icon="barcode" width="1em" height="1em" fill="currentColor" aria-hidden="true"><path d="M120 160H72c-4.4 0-8 3.6-8 8v688c0 4.4 3.6 8 8 8h48c4.4 0 8-3.6 8-8V168c0-4.4-3.6-8-8-8zm833 0h-48c-4.4 0-8 3.6-8 8v688c0 4.4 3.6 8 8 8h48c4.4 0 8-3.6 8-8V168c0-4.4-3.6-8-8-8zM200 736h112c4.4 0 8-3.6 8-8V168c0-4.4-3.6-8-8-8H200c-4.4 0-8 3.6-8 8v560c0 4.4 3.6 8 8 8zm321 0h48c4.4 0 8-3.6 8-8V168c0-4.4-3.6-8-8-8h-48c-4.4 0-8 3.6-8 8v560c0 4.4 3.6 8 8 8zm126 0h178c4.4 0 8-3.6 8-8V168c0-4.4-3.6-8-8-8H647c-4.4 0-8 3.6-8 8v560c0 4.4 3.6 8 8 8zm-255 0h48c4.4 0 8-3.6 8-8V168c0-4.4-3.6-8-8-8h-48c-4.4 0-8 3.6-8 8v560c0 4.4 3.6 8 8 8zm-79 64H201c-4.4 0-8 3.6-8 8v48c0 4.4 3.6 8 8 8h112c4.4 0 8-3.6 8-8v-48c0-4.4-3.6-8-8-8zm257 0h-48c-4.4 0-8 3.6-8 8v48c0 4.4 3.6 8 8 8h48c4.4 0 8-3.6 8-8v-48c0-4.4-3.6-8-8-8zm256 0H648c-4.4 0-8 3.6-8 8v48c0 4.4 3.6 8 8 8h178c4.4 0 8-3.6 8-8v-48c0-4.4-3.6-8-8-8zm-385 0h-48c-4.4 0-8 3.6-8 8v48c0 4.4 3.6 8 8 8h48c4.4 0 8-3.6 8-8v-48c0-4.4-3.6-8-8-8z"></path></svg></span>US26000004</span></div><div style="font-size: 16px; color: rgb(51, 51, 51); margin-top: 7px; display: flex; align-items: center; gap: 6px;"><span role="img" aria-label="检查时间" style="display: inline-flex; align-items: center; flex: 0 0 auto; gap: 4px; color: rgb(153, 153, 153);"><span role="img" aria-label="clock-circle" style="font-size: 16px;" class="anticon anticon-clock-circle"><svg viewBox="64 64 896 896" focusable="false" data-icon="clock-circle" width="1em" height="1em" fill="currentColor" aria-hidden="true"><path d="M512 64C264.6 64 64 264.6 64 512s200.6 448 448 448 448-200.6 448-448S759.4 64 512 64zm0 820c-205.4 0-372-166.6-372-372s166.6-372 372-372 372 166.6 372 372-166.6 372-372 372z"></path><path d="M686.7 638.6L544.1 535.5V288c0-4.4-3.6-8-8-8H488c-4.4 0-8 3.6-8 8v275.4c0 2.6 1.2 5 3.3 6.5l165.4 120.6c3.6 2.6 8.6 1.8 11.2-1.7l28.6-39c2.6-3.7 1.8-8.7-1.8-11.2z"></path></svg></span></span><span style="font-family: monospace; flex: 0 0 auto;">2026-11-20 08:20</span><span style="margin-left: auto; display: flex; align-items: center; gap: 4px; flex: 0 0 auto;"><span data-status-hue="gray" style="display: inline-flex; align-items: center; padding: 6px 12px; line-height: 1; border-radius: 999px; white-space: nowrap; font-weight: 500; font-size: 16px; border: 1px solid rgb(153, 153, 153); background: rgba(0, 0, 0, 0.06); color: rgb(51, 51, 51);">已取消</span></span></div></div>"
    `)
  })

  it('pins the rail shell anchor set (the QueueRail gate)', async () => {
    renderPage()
    expect(await screen.findAllByText('张三')).toBeTruthy()
    expect((await screen.findAllByText('男')).length).toBeGreaterThanOrEqual(1)
    // the datenav band + the chips row + the quick search + the autorefresh
    // switch + the workbench toggle + the rail foot — the shell's stable
    // anatomy, pinned as the sorted aria/id signature (date text excluded)
    const anchored = [...document.querySelectorAll('[aria-label], [id]')]
      .map((el) => el.getAttribute('aria-label') ?? `#${el.getAttribute('id')}`)
      .filter((s) => s !== '' && s !== '#')
      .sort()
    expect(anchored).toMatchInlineSnapshot(`
      [
        "#idType",
        "Decrease Value",
        "Decrease Value",
        "Increase Value",
        "Increase Value",
        "barcode",
        "barcode",
        "barcode",
        "barcode",
        "calendar",
        "calendar",
        "calendar",
        "check",
        "check",
        "check",
        "check",
        "check",
        "check",
        "clock-circle",
        "clock-circle",
        "clock-circle",
        "clock-circle",
        "close-circle",
        "close-circle",
        "close-circle",
        "close-circle",
        "close-circle",
        "double-right",
        "down",
        "down",
        "down",
        "down",
        "down",
        "down",
        "edit",
        "edit",
        "left",
        "left",
        "plus",
        "reload",
        "right",
        "right",
        "search",
        "swap-right",
        "to",
        "up",
        "up",
        "上一日",
        "下一日",
        "临床诊断",
        "住院号",
        "体重",
        "修改登记单",
        "修改登记单",
        "出生日期",
        "刷新列表",
        "卡号",
        "取消登记",
        "取消登记",
        "姓名",
        "工作台切换",
        "已取消 1",
        "已完成 1",
        "已打印 0",
        "已登记 2",
        "年龄-天",
        "年龄-岁",
        "年龄-月",
        "床号",
        "快速查询",
        "急",
        "性别",
        "性别",
        "患者来源",
        "患者来源",
        "提交登记",
        "搜索检查项目",
        "搜索检查项目",
        "日期导航",
        "检查中 0",
        "检查室",
        "检查室",
        "检查时间",
        "检查时间",
        "检查时间",
        "检查时间",
        "添加项目",
        "状态筛选",
        "申请医生",
        "申请时间",
        "申请科室",
        "电话",
        "登记时间条件",
        "登记时间条件",
        "自动刷新",
        "解析字段",
        "解析查询",
        "解析键值",
        "证件号",
        "证件类型",
        "诊断中 0",
        "身高",
        "选择预约时段",
      ]
    `)
    // the six machine-status chips ride the 1031 dict sort order with live counts
    const chips = [...document.querySelectorAll('[role="button"][data-status-hue]')]
    expect(chips.map((el) => el.getAttribute('aria-label'))).toEqual([
      '已登记 2',
      '检查中 0',
      '诊断中 0',
      '已完成 1',
      '已打印 0',
      '已取消 1',
    ])
  })
})
