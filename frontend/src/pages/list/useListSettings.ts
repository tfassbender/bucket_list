import { useMemo } from 'react'
import { useQueryClient } from '@tanstack/react-query'
import { queryKeys } from '../../api/queryKeys'
import { listsApi } from '../../api/spaces'
import type { BucketList, ListDetail, ListFields } from '../../api/types'
import { emptyToNull } from '../../lib/format'
import { useDraft } from '../../sync/useDraft'
import { useVersionedSave } from '../../sync/useVersionedSave'

export function toListFields(list: BucketList): ListFields {
  return { title: list.title, description: list.description ?? '', icon: list.icon, color: list.color }
}

/** The list's own fields in edit mode: a draft that is saved with the list version when editing ends. */
export function useListSettings(detail: ListDetail) {
  const queryClient = useQueryClient()
  const { spaceId, list } = detail
  const serverFields = useMemo(() => toListFields(list), [list])
  const draft = useDraft(serverFields, list.version)

  const versioned = useVersionedSave<BucketList, ListFields>({
    toFields: toListFields,
    send: async (fields, baseVersion) => {
      const normalized = { ...fields, description: emptyToNull(fields.description ?? '') }
      const saved = await listsApi.update(spaceId, list.id, baseVersion, normalized)
      queryClient.setQueryData(queryKeys.list(spaceId, list.id), saved)
      draft.reset(toListFields(saved.list), saved.list.version)
      return saved.list
    },
  })

  /** Returns true when there is nothing left to save (saved, or nothing changed). */
  async function saveIfDirty(): Promise<boolean> {
    if (!draft.dirty) return true
    return (await versioned.save(draft.base, draft.draft, draft.baseVersion)) !== null
  }

  function takeTheirs() {
    const conflict = versioned.conflict
    if (!conflict) return
    draft.reset(conflict.theirs, conflict.theirsVersion)
    versioned.dismissConflict()
    void queryClient.invalidateQueries({ queryKey: queryKeys.list(spaceId, list.id) })
  }

  return { ...draft, saveIfDirty, conflict: versioned.conflict, keepMine: versioned.keepMine, takeTheirs,
    dismissConflict: versioned.dismissConflict }
}
