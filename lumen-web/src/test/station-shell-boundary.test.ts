import { readFileSync } from 'node:fs'
import { globSync } from 'node:fs'
import { resolve } from 'node:path'
import { describe, expect, it } from 'vitest'

const stationRoot = resolve(__dirname, '../components/station')
const sharedFiles = globSync(`${stationRoot}/**/*.{ts,tsx}`)

const stripComments = (source: string) => source
  .replace(/\/\*[\s\S]*?\*\//g, '')
  .replace(/\/\/.*$/gm, '')

const stringLiterals = (source: string) => Array.from(
  stripComments(source).matchAll(/(['"`])(?:(?!\1).)*\1/g),
).map((match) => match[0].slice(1, -1))

const numericLiterals = (source: string) => Array.from(
  stripComments(source).matchAll(/(?<![\w.])\d+(?![\w.])/g),
).map((match) => match[0])

describe('station shell boundary', () => {
  it('finds the shared station sources', () => {
    expect(sharedFiles.length).toBeGreaterThan(0)
  })

  it('does not import department transport directly', () => {
    for (const file of sharedFiles) {
      expect(readFileSync(file, 'utf8')).not.toMatch(/from ['"]@\/api\/us-orders['"]/)
    }
  })

  it('keeps US permission, endpoint, persistence, and dictionary literals out of shared sources', () => {
    const forbiddenStrings = [
      'us:order:',
      '/api/v1/us',
      'us-registration',
      'us-registration.columns.v3',
      'us-last-room',
      'us/worklist',
      'us-worklist.columns.v2',
    ]
    for (const file of sharedFiles) {
      const source = readFileSync(file, 'utf8')
      const literals = [...stringLiterals(source), ...numericLiterals(source)]
      for (const forbidden of forbiddenStrings) {
        expect(literals, `${file}: ${forbidden}`).not.toContain(forbidden)
      }
      for (const dictId of ['1031', '1032', '1004', '1006', '1023', '1002']) {
        expect(numericLiterals(source), `${file}: dict ${dictId}`).not.toContain(dictId)
      }
    }
  })

  it('keeps department extension fields out of shared sources', () => {
    const forbiddenTokens = ['pregnancy', 'gestational', 'hisApply', 'US_ORDER_STATUS', 'US_REPORT_STATUS']
    for (const file of sharedFiles) {
      const source = stripComments(readFileSync(file, 'utf8'))
      expect(source, file).not.toMatch(new RegExp(forbiddenTokens.join('|'), 'i'))
    }
  })
})
