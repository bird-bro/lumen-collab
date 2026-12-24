import type { ReportTemplateNode } from '@/api/us-report-template'

/**
 * The workbench template tree's expansion rules (us-template-body-expand
 * 2026-12-21, design D1): a search keyword opens every folder surviving the
 * filter; otherwise the order's backend expand keys (hit folders + ancestors +
 * child folders) intersect with the tree; with no anchor hit only the TOP-LEVEL
 * folders open (user ruling 2026-12-21: 顶层各展开一层 — the second level shows
 * collapsed).
 */
export function deriveExpandedKeys(
  tree: ReportTemplateNode[],
  anchorKeys: readonly number[],
  keyword: string,
): number[] {
  const folderKeys: number[] = []
  const collectFolders = (nodes: ReportTemplateNode[]): void => {
    for (const node of nodes) {
      if (node.flag === 0) {
        folderKeys.push(node.id)
        collectFolders(node.children ?? [])
      }
    }
  }
  collectFolders(tree)

  if (keyword.trim()) return folderKeys

  const anchored = folderKeys.filter((id) => anchorKeys.includes(id))
  if (anchored.length > 0) return anchored

  return tree.filter((node) => node.flag === 0).map((node) => node.id)
}
