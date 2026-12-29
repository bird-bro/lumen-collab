import { readFileSync } from 'node:fs'
import { globSync } from 'node:fs'
import { resolve } from 'node:path'
import { describe, expect, it } from 'vitest'

const sources = [
  ...globSync(`${resolve(__dirname, '../pages/endo/report')}/**/*.{ts,tsx}`),
  resolve(__dirname, '../api/endo-reports.ts'),
]

describe('ENDO report boundary', () => {
  it('finds the ENDO report sources', () => {
    expect(sources.length).toBeGreaterThan(2)
  })

  it('keeps US report tokens and transport out of ENDO report sources', () => {
    const forbidden = [
      'us:report:',
      '/api/v1/us',
      '/us/',
      'US_REPORT_STATUS_DICT_ID',
      '@/api/us-report',
      '@/api/us-orders',
      '@/api/us-capture',
    ]
    for (const file of sources) {
      const source = readFileSync(file, 'utf8')
      for (const literal of forbidden) {
        expect(source, `${file}: ${literal}`).not.toContain(literal)
      }
    }
  })
})
