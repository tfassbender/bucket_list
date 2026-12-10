import { useQuery } from '@tanstack/react-query'
import { authApi } from '../../api/auth'
import { queryKeys } from '../../api/queryKeys'

/** `emailDisabled` hides the email-only flows (dev/test mode). Unknown while loading: assume disabled. */
export function useEmailEnabled(): boolean {
  const { data } = useQuery({ queryKey: queryKeys.authConfig, queryFn: authApi.config, staleTime: Infinity })
  return data ? !data.emailDisabled : false
}
