import { readFileSync } from 'node:fs'
import { globSync } from 'node:fs'
import { resolve } from 'node:path'
import { describe, expect, it } from 'vitest'

const reportRoot = resolve(__dirname, '../components/station/report')
const sharedFiles = globSync(`${reportRoot}/**/*.{ts,tsx}`)

const stripComments = (source: string) => source
  .replace(/\/\*[\s\S]*?\*\//g, '')
  .replace(/\/\/.*$/gm, '')

describe('shared report shell boundary', () => {
  it('finds the shared report sources', () => {
    expect(sharedFiles.length).toBeGreaterThan(8)
  })

  it('keeps US report permission, endpoint, dictionary, and persistence literals out', () => {
    const forbidden = [
      'us:report:',
      '/api/v1/us',
      'US_REPORT_STATUS_DICT_ID',
      '1032',
      'us.report.editorFontSize',
      'us-capture.',
      '__usCaptureStream',
    ]
    for (const file of sharedFiles) {
      const source = stripComments(readFileSync(file, 'utf8'))
      for (const literal of forbidden) {
        expect(source, `${file}: ${literal}`).not.toContain(literal)
      }
    }
  })

  it('keeps department route literals out of shared sources', () => {
    const departmentRoute = /(?:['"`])\/us\//
    for (const file of sharedFiles) {
      expect(stripComments(readFileSync(file, 'utf8')), file).not.toMatch(departmentRoute)
    }
  })

  it('keeps rendered department prose captions out of shared sources', () => {
    const departmentCaption = /(?:影像学|超声|内镜)(?:所见|意见|诊断)/
    for (const file of sharedFiles) {
      expect(stripComments(readFileSync(file, 'utf8')), file).not.toMatch(departmentCaption)
    }
  })

  it('does not hard-code a department modality watermark', () => {
    for (const file of sharedFiles) {
      expect(stripComments(readFileSync(file, 'utf8')), file).not.toMatch(/>\s*(?:US|ENDO)\s*</)
    }
  })

  it('does not import department report clients directly', () => {
    for (const file of sharedFiles) {
      const source = readFileSync(file, 'utf8')
      expect(source, file).not.toMatch(/from ['"]@\/api\/us-(report|orders|capture|report-template)['"]/)
    }
  })
})
