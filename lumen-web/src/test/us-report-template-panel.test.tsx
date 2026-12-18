import { render, screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { ConfigProvider } from 'antd'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { TemplatePanel } from '@/pages/us/report/TemplatePanel'
import type { ReportTemplateNode } from '@/api/us-report-template'
import { themeConfig } from '@/theme'

vi.mock('@/api/us-report-template', () => ({
  listReportTemplates: vi.fn(),
  listPersonalReportTemplates: vi.fn(),
  applyReportTemplate: vi.fn(),
  applyPersonalReportTemplate: vi.fn(),
}))

import * as templateApi from '@/api/us-report-template'

const publicTree: ReportTemplateNode[] = [{
  id: 501,
  name: '公共心脏模板',
  flag: 1,
  upId: null,
  sectionCount: null,
  children: null,
}]
const personalTree: ReportTemplateNode[] = [{
  id: 905,
  name: '个人腹部模板',
  flag: 1,
  upId: null,
  sectionCount: 1,
  children: null,
}]

function renderPanel(props: Partial<Parameters<typeof TemplatePanel>[0]> = {}) {
  return render(
    <ConfigProvider theme={themeConfig}>
      <TemplatePanel
        onApply={vi.fn()}
        onAppend={vi.fn()}
        scope={props.scope ?? 'public'}
        onScopeChange={props.onScopeChange ?? vi.fn()}
        refreshKey={props.refreshKey ?? 0}
        {...props}
      />
    </ConfigProvider>,
  )
}

beforeEach(() => {
  vi.clearAllMocks()
  vi.mocked(templateApi.listReportTemplates).mockResolvedValue(publicTree)
  vi.mocked(templateApi.listPersonalReportTemplates).mockResolvedValue(personalTree)
  vi.mocked(templateApi.applyReportTemplate).mockResolvedValue({
    version: 1, sections: [], findingsText: '公共所见', impression: '公共意见',
  })
  vi.mocked(templateApi.applyPersonalReportTemplate).mockResolvedValue({
    version: 1, sections: [], findingsText: '个人所见', impression: '个人意见',
  })
})

afterEach(() => {
  vi.unstubAllGlobals()
})

describe('US report template panel scope', () => {
  it('defaults to 公共 and loads the public tree only', async () => {
    renderPanel()
    expect(screen.getByText('公共')).toBeInTheDocument()
    expect(screen.getByText('个人')).toBeInTheDocument()
    expect(await screen.findByText('公共心脏模板')).toBeInTheDocument()
    expect(templateApi.listReportTemplates).toHaveBeenCalledWith('US')
    expect(templateApi.listPersonalReportTemplates).not.toHaveBeenCalled()
  })

  it('switches to 个人 and applies through the personal content endpoint', async () => {
    const onScopeChange = vi.fn()
    renderPanel({ scope: 'personal', onScopeChange })
    const leaf = await screen.findByText('个人腹部模板')
    expect(templateApi.listPersonalReportTemplates).toHaveBeenCalledWith('US')
    expect(templateApi.listReportTemplates).not.toHaveBeenCalled()
    await userEvent.click(screen.getByRole('button', { name: '替换 个人腹部模板' }))
    await waitFor(() => expect(templateApi.applyPersonalReportTemplate).toHaveBeenCalledWith(905))
    expect(leaf).toBeInTheDocument()
  })

  it('reloads the active scope when the parent bumps refreshKey', async () => {
    const { rerender } = renderPanel({ scope: 'personal' })
    await screen.findByText('个人腹部模板')
    expect(templateApi.listPersonalReportTemplates).toHaveBeenCalledTimes(1)
    rerender(
      <ConfigProvider theme={themeConfig}>
        <TemplatePanel
          onApply={vi.fn()}
          onAppend={vi.fn()}
          scope="personal"
          onScopeChange={vi.fn()}
          refreshKey={1}
        />
      </ConfigProvider>,
    )
    await waitFor(() => expect(templateApi.listPersonalReportTemplates).toHaveBeenCalledTimes(2))
  })
})
