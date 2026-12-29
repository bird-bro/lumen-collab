import { ReportWorkbenchProvider } from '@/components/station/report/report-runtime'
import { usReportWorkbenchConfig } from './station'
import {
  TemplatePanel as SharedTemplatePanel,
  type TemplatePanelProps,
} from '@/components/station/report/TemplatePanel'

export type { TemplateScope } from '@/components/station/report/TemplatePanel'

export function TemplatePanel(props: TemplatePanelProps) {
  return (
    <ReportWorkbenchProvider value={usReportWorkbenchConfig}>
      <SharedTemplatePanel {...props} />
    </ReportWorkbenchProvider>
  )
}
