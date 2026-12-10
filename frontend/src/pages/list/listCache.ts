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

/** Mirrors the server's "move item after X" (null = to the top) on the local order. */
export function moveItemAfter(items: Item[], itemId: string, afterItemId: string | null): Item[] {
  const moving = items.find((item) => item.id === itemId)
  if (!moving) return items
  const rest = items.filter((item) => item.id !== itemId)
  const index = afterItemId === null ? 0 : rest.findIndex((item) => item.id === afterItemId) + 1
  return [...rest.slice(0, index), moving, ...rest.slice(index)]
}

function countDone(items: Item[]): number {
  return items.filter((item) => item.done).length
}
