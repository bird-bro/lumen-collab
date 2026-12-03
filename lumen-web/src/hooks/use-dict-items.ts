import { useEffect, useState } from 'react'

import type { MessageInstance } from 'antd/es/message/interface'

import { ApiError } from '@/api/client'
import type { DictItem } from '@/api/types'
import { dictItemsById } from '@/utils/dict-items'

/**
 * Page dict vocabularies (dict-batch-map-web): ONE hook call replaces the
 * per-catalog useState+effect blocks. All requested keys exist from the first
 * render (empty until the session batch resolves); a batch failure degrades
 * every vocabulary to empty with ONE toast on the page's messageApi.
 */
export function useDictItems(
  ids: number[],
  messageApi?: MessageInstance,
): Record<number, DictItem[]> {
  const idsKey = ids.join(',')
  const [items, setItems] = useState<Record<number, DictItem[]>>(() =>
    Object.fromEntries(ids.map((id) => [id, []])),
  )

  useEffect(() => {
    let alive = true
    const requested = idsKey.split(',').filter(Boolean).map(Number)
    void Promise.all(requested.map((id) => dictItemsById(id)))
      .then((lists) => {
        if (alive) setItems(Object.fromEntries(requested.map((id, i) => [id, lists[i]])))
      })
      .catch((error: unknown) => {
        if (!alive) return
        setItems(Object.fromEntries(requested.map((id) => [id, []])))
        messageApi?.error(error instanceof ApiError ? error.msg : '数据字典加载失败')
      })
    return () => {
      alive = false
    }
  }, [idsKey, messageApi])

  return items
}
