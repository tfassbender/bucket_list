import { useMemo } from 'react'
import { useQueryClient } from '@tanstack/react-query'
import { queryKeys } from '../../api/queryKeys'
import { itemsApi } from '../../api/spaces'
import type { Item, ItemDetail, ItemFields } from '../../api/types'
import { emptyToNull } from '../../lib/format'
import { useAutoSavedDraft } from '../../sync/useAutoSavedDraft'

/** The form keeps optional text fields as "" so inputs stay controlled; they are sent as null. */
export interface ItemDraft {
  title: string
  notes: string
  tags: string[]
  targetDate: string
  link: string
  location: string
}

export function toItemDraft(item: Item): ItemDraft {
  return {
    title: item.title,
    notes: item.notes ?? '',
    tags: item.tags,
    targetDate: item.targetDate ?? '',
    link: item.link ?? '',
    location: item.location ?? '',
  }
}

export function toItemFields(draft: ItemDraft): ItemFields {
  return {
    title: draft.title.trim(),
    notes: emptyToNull(draft.notes),
    tags: draft.tags,
    targetDate: emptyToNull(draft.targetDate),
    link: emptyToNull(draft.link),
    location: emptyToNull(draft.location),
  }
}

/** The item's fields as a draft that saves itself (doc/sync.md); keeps the cached item page up to date. */
export function useItemEditor(detail: ItemDetail) {
  const queryClient = useQueryClient()
  const { spaceId, listId, item } = detail
  const key = queryKeys.item(spaceId, listId, item.id)
  const serverFields = useMemo(() => toItemDraft(item), [item])

  const storeItem = (saved: Item) => {
    queryClient.setQueryData<ItemDetail>(key, (current) => (current ? { ...current, item: saved } : current))
    // The list page shows the item too; refetch it when it is opened next.
    void queryClient.invalidateQueries({ queryKey: queryKeys.list(spaceId, listId) })
  }

  const editor = useAutoSavedDraft<Item, ItemDraft>({
    serverFields,
    serverVersion: item.version,
    toFields: toItemDraft,
    canSave: (fields) => fields.title.trim() !== '',
    send: async (fields, baseVersion) => {
      const saved = await itemsApi.update(spaceId, listId, item.id, baseVersion, toItemFields(fields))
      storeItem(saved)
      return saved
    },
  })

  async function setDone(done: boolean): Promise<void> {
    storeItem(await itemsApi.setDone(spaceId, listId, item.id, done))
  }

  return { ...editor, setDone, storeItem }
}
