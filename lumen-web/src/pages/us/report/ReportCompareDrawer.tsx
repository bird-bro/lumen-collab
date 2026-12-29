import { ReportWorkbenchProvider } from '@/components/station/report/report-runtime'
import { usReportWorkbenchConfig } from './station'
import {
  ReportCompareDrawer as SharedReportCompareDrawer,
  type CompareCurrentColumn,
  type CompareWritePair,
  type CompareWriteSource,
} from '@/components/station/report/ReportCompareDrawer'

export function ReportCompareDrawer(props: Parameters<typeof SharedReportCompareDrawer>[0]) {
  return (
    <ReportWorkbenchProvider value={usReportWorkbenchConfig}>
      <SharedReportCompareDrawer {...props} />
    </ReportWorkbenchProvider>
  )
}

export type { CompareCurrentColumn, CompareWritePair, CompareWriteSource }
