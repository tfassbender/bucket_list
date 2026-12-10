import { useMemo } from 'react'
import { useQueryClient } from '@tanstack/react-query'
import { queryKeys } from '../../api/queryKeys'
import { itemsApi } from '../../api/spaces'
import type { Item, ItemDetail, ItemFields } from '../../api/types'
import { emptyToNull } from '../../lib/format'
import { useDraft } from '../../sync/useDraft'
import { useVersionedSave } from '../../sync/useVersionedSave'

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

/** Draft + versioned save of an item (doc/sync.md); updates the cached item page after saving. */
export function useItemEditor(detail: ItemDetail) {
  const queryClient = useQueryClient()
  const { spaceId, listId, item } = detail
  const key = queryKeys.item(spaceId, listId, item.id)
  const serverDraft = useMemo(() => toItemDraft(item), [item])
  const draft = useDraft(serverDraft, item.version)

  const storeItem = (saved: Item) => {
    queryClient.setQueryData<ItemDetail>(key, (current) => (current ? { ...current, item: saved } : current))
  }

  const versioned = useVersionedSave<Item, ItemDraft>({
    toFields: toItemDraft,
    send: async (fields, baseVersion) => {
      const saved = await itemsApi.update(spaceId, listId, item.id, baseVersion, toItemFields(fields))
      storeItem(saved)
      draft.reset(toItemDraft(saved), saved.version)
      return saved
    },
  })

  async function saveIfDirty(): Promise<boolean> {
    if (!draft.dirty) return true
    return (await versioned.save(draft.base, draft.draft, draft.baseVersion)) !== null
  }

  async function setDone(done: boolean): Promise<void> {
    storeItem(await itemsApi.setDone(spaceId, listId, item.id, done))
  }

  function takeTheirs() {
    const conflict = versioned.conflict
    if (!conflict) return
    draft.reset(conflict.theirs, conflict.theirsVersion)
    versioned.dismissConflict()
    void queryClient.invalidateQueries({ queryKey: key })
  }

  return { ...draft, saveIfDirty, setDone, takeTheirs, conflict: versioned.conflict, keepMine: versioned.keepMine,
    dismissConflict: versioned.dismissConflict }
}
