import { createContext, useCallback, useContext, useEffect, useMemo, useState, type ReactNode } from 'react'
import { useQuery, useQueryClient } from '@tanstack/react-query'
import { useLocation, useNavigate } from 'react-router'
import { authApi } from '../api/auth'
import { getToken, onUnauthorized, setToken } from '../api/client'
import { queryKeys } from '../api/queryKeys'
import type { AuthResponse, Me } from '../api/types'
import { applyLanguage, toSupportedLanguage } from '../i18n'
import { applyTheme, toTheme } from '../lib/theme'
import { loginPath } from './redirect'

interface AuthContextValue {
  token: string | null
  me: Me | undefined
  /** Loading the account failed for another reason than an invalid session (e.g. offline). */
  meError: unknown
  /** Stores the session of a successful register/login/verify/reset/change/logout-all response. */
  signIn: (response: AuthResponse) => void
  signOut: () => void
}

const AuthContext = createContext<AuthContextValue | null>(null)

export function AuthProvider({ children }: { children: ReactNode }) {
  const [token, setTokenState] = useState<string | null>(getToken)
  const queryClient = useQueryClient()
  const navigate = useNavigate()
  const location = useLocation()
  const meQuery = useQuery({ queryKey: queryKeys.me, queryFn: authApi.me, enabled: token !== null })
  useAccountLanguage(meQuery.data)
  useAccountTheme(meQuery.data)

  const forgetSession = useCallback(() => {
    setToken(null)
    setTokenState(null)
    queryClient.clear()
  }, [queryClient])

  useEffect(() => {
    onUnauthorized(() => {
      forgetSession()
      navigate(loginPath(location.pathname + location.search), { replace: true })
    })
    return () => onUnauthorized(null)
  }, [forgetSession, navigate, location.pathname, location.search])

  const signIn = useCallback((response: AuthResponse) => {
    if (!response.token) return
    setToken(response.token)
    setTokenState(response.token)
    queryClient.setQueryData(queryKeys.me, toMe(response))
  }, [queryClient])

  const signOut = useCallback(() => {
    forgetSession()
    navigate('/login', { replace: true })
  }, [forgetSession, navigate])

  const value = useMemo(
    () => ({ token, me: meQuery.data, meError: meQuery.error, signIn, signOut }),
    [token, meQuery.data, meQuery.error, signIn, signOut],
  )
  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>
}

function toMe(response: AuthResponse): Me {
  const { userId, email, displayName, emailVerified, language, theme } = response
  return { userId, email, displayName, emailVerified, language, theme }
}

/** The account's language wins over the browser language once the user is known. */
function useAccountLanguage(me: Me | undefined) {
  useEffect(() => {
    const language = toSupportedLanguage(me?.language)
    if (language) applyLanguage(language)
  }, [me?.language])
}

/** Like the language, the account's theme wins over the one remembered on this device. */
function useAccountTheme(me: Me | undefined) {
  useEffect(() => {
    const theme = toTheme(me?.theme)
    if (theme) applyTheme(theme)
  }, [me?.theme])
}

export function useAuth(): AuthContextValue {
  const context = useContext(AuthContext)
  if (!context) throw new Error('useAuth must be used inside AuthProvider')
  return context
}
