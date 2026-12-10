import { useMemo } from 'react'
import { useQueryClient } from '@tanstack/react-query'
import { queryKeys } from '../../api/queryKeys'
import { listsApi } from '../../api/spaces'
import type { BucketList, ListDetail, ListFields } from '../../api/types'
import { emptyToNull } from '../../lib/format'
import { useAutoSavedDraft } from '../../sync/useAutoSavedDraft'

export function toListFields(list: BucketList): ListFields {
  return { title: list.title, description: list.description ?? '', icon: list.icon, color: list.color }
}

/** The list's own fields in edit mode, as a draft that saves itself (doc/sync.md). */
export function useListSettings(detail: ListDetail) {
  const queryClient = useQueryClient()
  const { spaceId, list } = detail
  const serverFields = useMemo(() => toListFields(list), [list])

  return useAutoSavedDraft<BucketList, ListFields>({
    serverFields,
    serverVersion: list.version,
    toFields: toListFields,
    canSave: (fields) => fields.title.trim() !== '',
    send: async (fields, baseVersion) => {
      const normalized = { ...fields, description: emptyToNull(fields.description ?? '') }
      const saved = await listsApi.update(spaceId, list.id, baseVersion, normalized)
      queryClient.setQueryData(queryKeys.list(spaceId, list.id), saved)
      void queryClient.invalidateQueries({ queryKey: queryKeys.space(spaceId) })
      return saved.list
    },
  })
}
