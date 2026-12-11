import type { QueryClient } from '@tanstack/react-query'
import { queryKeys } from '../../api/queryKeys'
import type { BucketList, Item, ListDetail } from '../../api/types'

/** Applies an optimistic or confirmed change to the cached list, keeping its counts in step. */
export function updateCachedList(
  queryClient: QueryClient, spaceId: string, listId: string, change: (list: BucketList) => BucketList,
): void {
  queryClient.setQueryData<ListDetail>(queryKeys.list(spaceId, listId), (detail) => {
    if (!detail) return detail
    const list = change(detail.list)
    return { ...detail, list: { ...list, itemCount: list.items.length, doneCount: countDone(list.items) } }
  })
}

export function replaceItem(list: BucketList, item: Item): BucketList {
  return { ...list, items: list.items.map((existing) => (existing.id === item.id ? item : existing)) }
}

export function removeItem(list: BucketList, itemId: string): BucketList {
  return { ...list, items: list.items.filter((item) => item.id !== itemId) }
}

function countDone(items: Item[]): number {
  return items.filter((item) => item.done).length
}
