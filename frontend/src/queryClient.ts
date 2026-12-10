import { QueryClient } from '@tanstack/react-query'
import { isApiError } from './api/client'

/**
 * Data is refetched when a page is opened, the tab becomes visible again or the network returns
 * (doc/sync.md, "Pulling changes"). Client errors (4xx) are final, so they are not retried.
 */
export function createQueryClient(): QueryClient {
  return new QueryClient({
    defaultOptions: {
      queries: {
        staleTime: 0,
        refetchOnMount: 'always',
        refetchOnWindowFocus: true,
        refetchOnReconnect: true,
        retry: (failureCount, error) => !(isApiError(error) && error.status >= 400 && error.status < 500) && failureCount < 2,
      },
    },
  })
}
