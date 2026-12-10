import { useEffect } from 'react'
import { useQueryClient } from '@tanstack/react-query'

/**
 * A page restored from the back/forward cache doesn't always fire `visibilitychange`, so React Query's
 * focus refetch misses it (doc/sync.md). Refetch everything in that case.
 */
export function useRefreshOnPageShow(): void {
  const queryClient = useQueryClient()
  useEffect(() => {
    const onPageShow = (event: PageTransitionEvent) => {
      if (event.persisted) void queryClient.invalidateQueries()
    }
    window.addEventListener('pageshow', onPageShow)
    return () => window.removeEventListener('pageshow', onPageShow)
  }, [queryClient])
}
