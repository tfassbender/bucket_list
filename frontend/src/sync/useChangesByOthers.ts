import { useEffect, useRef, useState } from 'react'
import { hasChanges, mergeChanges, NO_CHANGES, type Changes } from './changes'

/**
 * Collects what others changed, by comparing the data from just before each refetch with its result.
 * Local (optimistic) updates happen outside of fetches, so the user's own changes never show up here.
 * Without cached data (first visit) there is nothing to compare, so nothing is reported.
 */
export function useChangesByOthers<T>(data: T | undefined, isFetching: boolean, diff: (before: T, after: T) => Changes) {
  const beforeFetch = useRef<T | undefined>(undefined)
  const wasFetching = useRef(false)
  const [changes, setChanges] = useState<Changes>(NO_CHANGES)

  useEffect(() => {
    if (isFetching && !wasFetching.current) {
      beforeFetch.current = data
    } else if (!isFetching && wasFetching.current) {
      const before = beforeFetch.current
      if (before !== undefined && data !== undefined && before !== data) {
        const found = diff(before, data)
        if (hasChanges(found)) setChanges((current) => mergeChanges(current, found))
      }
      beforeFetch.current = undefined
    }
    wasFetching.current = isFetching
    // diff is a plain function of its arguments, so a new function identity needs no re-run.
  }, [isFetching, data])

  return { changes, dismiss: () => setChanges(NO_CHANGES) }
}
