import { createContext, useContext } from 'react'
import type { ReportWorkbenchConfig } from './report-contracts'

const ReportWorkbenchContext = createContext<ReportWorkbenchConfig | null>(null)

export const ReportWorkbenchProvider = ReportWorkbenchContext.Provider

export function useReportWorkbench(): ReportWorkbenchConfig {
  const config = useContext(ReportWorkbenchContext)
  if (!config) throw new Error('ReportWorkbenchProvider is missing')
  return config
}

export function reportStorageKey(prefix: string, key: string): string {
  return `${prefix}-capture.${key}`
}
