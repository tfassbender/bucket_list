import type { ReactNode } from 'react'
import { Navigate, useLocation } from 'react-router'
import { ErrorMessage } from '../components/ErrorMessage'
import { Loading } from '../components/Loading'
import ui from '../components/ui.module.css'
import { useAuth } from './AuthContext'
import { loginPath } from './redirect'

/** Pages behind login; keeps the intended URL (e.g. an invite link) for after the login. */
export function RequireAuth({ children }: { children: ReactNode }) {
  const { token, me, meError } = useAuth()
  const location = useLocation()
  if (!token) return <Navigate to={loginPath(location.pathname + location.search)} replace />
  if (!me && meError) return <main className={ui.page}><ErrorMessage error={meError} /></main>
  if (!me) return <Loading />
  return children
}
