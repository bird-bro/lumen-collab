import { useRef } from 'react'
import { fireEvent, render, screen } from '@testing-library/react'
import { ConfigProvider } from 'antd'
import { MemoryRouter, useNavigate, useParams } from 'react-router-dom'
import { useRoutes } from 'react-router-dom'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { appRoutes } from '@/router'
import { useAuthStore } from '@/stores/auth'
import { themeConfig } from '@/theme'

const { mountLog } = vi.hoisted(() => ({ mountLog: [] as string[] }))

vi.mock('@/pages/us/report', () => ({
  default: function ReportRouteMarker() {
    const { orderId } = useParams()
    const mountedOrderId = useRef<string | null>(null)
    if (mountedOrderId.current === null) {
      mountedOrderId.current = orderId ?? ''
      mountLog.push(orderId ?? '')
    }
    return <div data-testid="report-order">{orderId}</div>
  },
}))

/**
 * The diagnosis workbench owns order-scoped state (report instance/content,
 * images, locks). A route-param change must remount it instead of letting the
 * prior report linger while the new enter request is in flight or fails.
 */
describe('US report route', () => {
  beforeEach(() => {
    mountLog.length = 0
    useAuthStore.getState().setSession({ token: 'route-test', profile: null, menus: [], perms: [] })
  })

  it('remounts the page when the orderId route param changes', async () => {
    function RouteHarness() {
      const navigate = useNavigate()
      return (
        <>
          <button type="button" onClick={() => navigate('/us/report/44')}>switch-order</button>
          {useRoutes(appRoutes)}
        </>
      )
    }

    render(
      <ConfigProvider theme={themeConfig}>
        <MemoryRouter initialEntries={['/us/report/33']}>
          <RouteHarness />
        </MemoryRouter>
      </ConfigProvider>,
    )

    expect(await screen.findByTestId('report-order')).toHaveTextContent('33')
    fireEvent.click(screen.getByRole('button', { name: 'switch-order' }))
    expect(await screen.findByTestId('report-order')).toHaveTextContent('44')
    expect(mountLog).toEqual(['33', '44'])
  })
})
