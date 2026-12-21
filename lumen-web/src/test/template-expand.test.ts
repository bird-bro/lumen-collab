import { describe, expect, it } from 'vitest'
import { deriveExpandedKeys } from '@/pages/us/report/template-expand'
import type { ReportTemplateNode } from '@/api/us-report-template'

const tree: ReportTemplateNode[] = [
  {
    id: 31, name: '腹部', flag: 0, upId: null, sectionCount: null,
    children: [
      {
        id: 32, name: '肝胆', flag: 0, upId: 31, sectionCount: null,
        children: [{ id: 33, name: '肝胆常规', flag: 1, upId: 32, sectionCount: null, children: null }],
      },
      { id: 34, name: '泌尿', flag: 0, upId: 31, sectionCount: null, children: [] },
    ],
  },
  {
    id: 41, name: '心脏', flag: 0, upId: null, sectionCount: null,
    children: [{ id: 42, name: '心脏常规', flag: 1, upId: 41, sectionCount: null, children: null }],
  },
]

describe('deriveExpandedKeys', () => {
  it('expands the anchored folders (the backend hit chain)', () => {
    expect(deriveExpandedKeys(tree, [31, 32], '')).toEqual([31, 32])
  })

  it('drops anchor keys that no longer exist in the tree', () => {
    expect(deriveExpandedKeys(tree, [31, 999], '')).toEqual([31])
  })

  it('falls back to the top-level folders only when no anchor hits (one level)', () => {
    expect(deriveExpandedKeys(tree, [], '')).toEqual([31, 41])
  })

  it('expands every surviving folder while searching (the filtered tree arrives)', () => {
    const filtered: ReportTemplateNode[] = [
      {
        id: 31, name: '腹部', flag: 0, upId: null, sectionCount: null,
        children: [
          {
            id: 32, name: '肝胆', flag: 0, upId: 31, sectionCount: null,
            children: [{ id: 33, name: '肝胆常规', flag: 1, upId: 32, sectionCount: null, children: null }],
          },
        ],
      },
    ]
    expect(deriveExpandedKeys(filtered, [], '肝胆')).toEqual([31, 32])
  })

  it('answers empty for an empty tree', () => {
    expect(deriveExpandedKeys([], [31], '')).toEqual([])
  })
})
