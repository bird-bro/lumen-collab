import { fireEvent, render, screen, waitFor } from '@testing-library/react'
import { ConfigProvider } from 'antd'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import BodyMapPage from '@/pages/setting/body-map'
import * as examBodyApi from '@/api/exam-body'
import * as settingBodyMapApi from '@/api/setting-bodymap'
import { resolveMenuRoute } from '@/routes/menu-paths'
import { appRoutes } from '@/router'
import type { MenuNode } from '@/api/types'
import type { BodyMapItem } from '@/api/setting-bodymap'
import { themeConfig } from '@/theme'
import { useAuthStore } from '@/stores/auth'

vi.mock('@/api/exam-body')
vi.mock('@/api/setting-bodymap')

const bodyTree = [
  {
    id: 7, modality: 'ENDO', upId: 0, name: '胃', code: null, deviceBodyPart: null,
    sort: 1, enable: 1, remark: null, children: [],
  },
]

const bodyMap = {
  id: 1,
  bodyId: 7,
  bodyName: '胃',
  imageUrl: '/profile/base.png',
  updateTime: '2026-12-24 15:02',
  tags: [
    { id: 2, bodyId: 7, tagName: '胃窦', tagColor: 'GREEN', coordX: 64.5, coordY: 62.1, sortNo: 2 },
  ],
} as BodyMapItem

function leaf(component: string): MenuNode {
  return {
    mid: 20, title: '部位示意图配置', upId: 19, icon: null, path: 'body-map',
    query: null, component, type: 'C', sort: 1, visible: true, redirect: null, app: null,
    breadcrumb: null, action: null, isCache: true, isFrame: true, perms: null, remark: null,
    children: null,
  }
}

beforeEach(() => {
  vi.clearAllMocks()
  vi.mocked(examBodyApi.listExamBodies).mockResolvedValue(bodyTree as never)
  vi.mocked(settingBodyMapApi.listBodyMaps).mockResolvedValue([bodyMap])
  vi.mocked(settingBodyMapApi.updateLesionTag).mockResolvedValue({ ...bodyMap.tags[0] })
  vi.mocked(settingBodyMapApi.createLesionTag).mockResolvedValue({ ...bodyMap.tags[0] })
  vi.mocked(settingBodyMapApi.deleteLesionTag).mockResolvedValue(true)
  vi.mocked(settingBodyMapApi.upsertBodyMap).mockResolvedValue(true)
  vi.mocked(settingBodyMapApi.removeBodyMap).mockResolvedValue(true)
  useAuthStore.getState().setSession({ token: 't', menus: [], perms: ['setting:bodymap:create', 'setting:bodymap:update', 'setting:bodymap:delete'] })
})

describe('body-map settings page', () => {
  it('registers the confirmed route and resolves its menu component', () => {
    expect(resolveMenuRoute(leaf('setting/body-map/index'))).toBe('/setting/body-maps')
    expect(JSON.stringify(appRoutes)).toContain('setting/body-maps')
  })

  it('shows the selected body map and configured tags', async () => {
    render(
      <ConfigProvider theme={themeConfig}>
        <BodyMapPage />
      </ConfigProvider>,
    )
    fireEvent.click(await screen.findByText('胃'))
    await waitFor(() => expect(screen.getByAltText('胃')).toBeInTheDocument())
    expect(screen.getByText('胃窦')).toBeInTheDocument()
    expect(screen.getByText('64.50, 62.10')).toBeInTheDocument()
    expect(screen.getByText('2026-12-24 15:02')).toBeInTheDocument()
  })

  it('offers exactly the no-red palette and maps click coordinates to percentages', async () => {
    render(
      <ConfigProvider theme={themeConfig}>
        <BodyMapPage />
      </ConfigProvider>,
    )
    fireEvent.click(await screen.findByText('胃'))
    fireEvent.click(await screen.findByText('编辑'))
    await screen.findByText('底图点位（点击底图取点）')
    expect(screen.queryByText('红')).not.toBeInTheDocument()
    const picker = screen.getByTestId('coordinate-picker') as HTMLElement
    vi.spyOn(picker, 'getBoundingClientRect').mockReturnValue({
      x: 0, y: 0, left: 0, top: 0, right: 200, bottom: 200, width: 200, height: 200, toJSON: () => ({}),
    } as DOMRect)
    fireEvent.click(picker, { clientX: 100, clientY: 50 })
    expect(screen.getByText('coord_x 50.00% · coord_y 25.00%（点击可重取）')).toBeInTheDocument()
  })

  it('saves an edited tag with the picked percentage coordinate', async () => {
    render(
      <ConfigProvider theme={themeConfig}>
        <BodyMapPage />
      </ConfigProvider>,
    )
    fireEvent.click(await screen.findByText('胃'))
    fireEvent.click(await screen.findByText('编辑'))
    await waitFor(() => expect(screen.getByTestId('coordinate-picker')).toBeInTheDocument())
    const picker = screen.getByTestId('coordinate-picker') as HTMLElement
    vi.spyOn(picker, 'getBoundingClientRect').mockReturnValue({
      x: 0, y: 0, left: 0, top: 0, right: 200, bottom: 200, width: 200, height: 200, toJSON: () => ({}),
    } as DOMRect)
    fireEvent.click(picker, { clientX: 100, clientY: 50 })
    fireEvent.click(document.querySelector('.ant-drawer-footer .ant-btn-primary') as HTMLElement)
    await waitFor(() => expect(settingBodyMapApi.updateLesionTag).toHaveBeenCalledWith(2, expect.objectContaining({
      bodyId: 7,
      tagName: '胃窦',
      tagColor: 'GREEN',
      coordX: 50,
      coordY: 25,
      sortNo: 2,
    })))
  })

  it('confirms map removal, calls the soft-delete endpoint, and shows the upload empty state', async () => {
    let mapLoad = 0
    vi.mocked(settingBodyMapApi.listBodyMaps).mockImplementation(async () => {
      mapLoad += 1
      return mapLoad === 1 ? [bodyMap] : [{ ...bodyMap, imageUrl: null }]
    })
    render(
      <ConfigProvider theme={themeConfig}>
        <BodyMapPage />
      </ConfigProvider>,
    )
    fireEvent.click(await screen.findByText('胃'))
    await waitFor(() => expect(screen.getByAltText('胃')).toBeInTheDocument())
    fireEvent.click(screen.getByRole('button', { name: '移除底图' }))
    fireEvent.click(document.querySelector('.ant-popconfirm .ant-btn-primary') as HTMLElement)
    await waitFor(() => expect(settingBodyMapApi.removeBodyMap).toHaveBeenCalledWith(7))
    await waitFor(() => expect(screen.getByText('暂无底图')).toBeInTheDocument())
    expect(screen.queryByAltText('胃')).not.toBeInTheDocument()
  })

  it('uploads and replaces a selected body base map', async () => {
    render(
      <ConfigProvider theme={themeConfig}>
        <BodyMapPage />
      </ConfigProvider>,
    )
    fireEvent.click(await screen.findByText('胃'))
    await waitFor(() => expect(screen.getByAltText('胃')).toBeInTheDocument())
    const input = document.querySelector('input[type="file"]') as HTMLInputElement
    expect(input).not.toBeNull()
    fireEvent.change(input, { target: { files: [new File(['base'], 'stomach.png', { type: 'image/png' })] } })
    await waitFor(() => expect(settingBodyMapApi.upsertBodyMap).toHaveBeenCalledWith(7, expect.any(File)))
  })
})
