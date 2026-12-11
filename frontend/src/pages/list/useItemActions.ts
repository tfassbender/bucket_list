import { useQueryClient } from '@tanstack/react-query'
import { itemsApi } from '../../api/spaces'
import { queryKeys } from '../../api/queryKeys'
import type { Item } from '../../api/types'
import { moveAfter } from '../../lib/order'
import { removeItem, replaceItem, updateCachedList } from './listCache'

/**
 * Item changes from the list page. Check-off and moves are applied optimistically (they are "intent"
 * operations that always succeed on the server, doc/sync.md); on an error the list is refetched.
 */
export function useItemActions(spaceId: string, listId: string) {
  const queryClient = useQueryClient()
  const update = (change: Parameters<typeof updateCachedList>[3]) => updateCachedList(queryClient, spaceId, listId, change)
  const refetch = () => queryClient.invalidateQueries({ queryKey: queryKeys.list(spaceId, listId) })

  async function add(title: string): Promise<Item> {
    const item = await itemsApi.create(spaceId, listId, { title })
    update((list) => ({ ...list, items: [...list.items, item] }))
    return item
  }

  async function setDone(item: Item, done: boolean): Promise<void> {
    update((list) => replaceItem(list, { ...item, done }))
    try {
      const saved = await itemsApi.setDone(spaceId, listId, item.id, done)
      update((list) => replaceItem(list, saved))
    } catch (error) {
      await refetch()
      throw error
    }
  }

  async function move(itemId: string, afterItemId: string | null): Promise<void> {
    update((list) => ({ ...list, items: moveAfter(list.items, itemId, afterItemId) }))
    try {
      await itemsApi.move(spaceId, listId, itemId, afterItemId)
    } catch (error) {
      await refetch()
      throw error
    }
  }

  async function remove(itemId: string): Promise<void> {
    await itemsApi.remove(spaceId, listId, itemId)
    update((list) => removeItem(list, itemId))
  }

  return { add, setDone, move, remove }
}
