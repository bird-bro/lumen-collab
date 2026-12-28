import { readFileSync } from 'node:fs'
import { globSync } from 'node:fs'
import { resolve } from 'node:path'
import { describe, expect, it } from 'vitest'

const sourceRoot = resolve(__dirname, '..')
const endoSources = [
  ...globSync(`${sourceRoot}/pages/endo/**/*.{ts,tsx}`),
  `${sourceRoot}/api/endo-orders.ts`,
]

describe('ENDO station boundary', () => {
  it('finds the ENDO station sources', () => {
    expect(endoSources.length).toBeGreaterThan(4)
  })

  it('keeps US permission, endpoint, and persistence literals out of ENDO sources', () => {
    const forbiddenLiterals = [
      'us:order:',
      '/api/v1/us',
      '/us/',
      'us-registration',
      'us-registration.columns',
      'us-last-room',
      'us/worklist',
      'us-worklist.columns',
    ]
    for (const file of endoSources) {
      const source = readFileSync(file, 'utf8')
      for (const literal of forbiddenLiterals) {
        expect(source, `${file}: ${literal}`).not.toContain(literal)
      }
    }
  })
})
