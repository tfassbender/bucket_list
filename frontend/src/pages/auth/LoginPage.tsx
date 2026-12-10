import { useState, type FormEvent } from 'react'
import { useTranslation } from 'react-i18next'
import { Link, Navigate, useNavigate, useSearchParams } from 'react-router'
import { authApi } from '../../api/auth'
import { isApiError } from '../../api/client'
import { useAuth } from '../../auth/AuthContext'
import { safeRedirect } from '../../auth/redirect'
import { ErrorMessage } from '../../components/ErrorMessage'
import ui from '../../components/ui.module.css'
import { AuthInfo, AuthLayout, TextField } from './AuthLayout'
import { useEmailEnabled } from './useAuthConfig'

export function LoginPage() {
  const { t } = useTranslation()
  const { token, signIn } = useAuth()
  const navigate = useNavigate()
  const [searchParams] = useSearchParams()
  const redirect = safeRedirect(searchParams.get('redirect'))
  const [email, setEmail] = useState('')
  const [password, setPassword] = useState('')
  const [error, setError] = useState<unknown>(null)
  const [busy, setBusy] = useState(false)

  if (token) return <Navigate to={redirect} replace />

  async function submit(event: FormEvent) {
    event.preventDefault()
    setBusy(true)
    setError(null)
    try {
      signIn(await authApi.login(email, password))
      navigate(redirect, { replace: true })
    } catch (caught) {
      setError(caught)
      setBusy(false)
    }
  }

  return (
    <AuthLayout title={t('auth.login.title')} onSubmit={submit} links={<LoginLinks redirect={redirect} />}>
      <TextField id="login-email" label={t('auth.email')} type="email" autoComplete="email"
        value={email} onChange={setEmail} testId="login-email" />
      <TextField id="login-password" label={t('auth.password')} type="password" autoComplete="current-password"
        value={password} onChange={setPassword} testId="login-password" />
      <ErrorMessage error={error} />
      {isApiError(error) && error.code === 'EMAIL_NOT_VERIFIED' && <ResendVerification email={email} />}
      <button type="submit" className={ui.primary} disabled={busy} data-testid="login-submit">
        {t('auth.login.submit')}
      </button>
    </AuthLayout>
  )
}

function LoginLinks({ redirect }: { redirect: string }) {
  const { t } = useTranslation()
  const emailEnabled = useEmailEnabled()
  const registerTarget = redirect === '/' ? '/register' : `/register?redirect=${encodeURIComponent(redirect)}`
  return (
    <>
      <span>
        {t('auth.login.noAccount')} <Link to={registerTarget} data-testid="link-register">{t('auth.register.link')}</Link>
      </span>
      {emailEnabled && <Link to="/forgot-password" data-testid="link-forgot-password">{t('auth.forgot.link')}</Link>}
    </>
  )
}

function ResendVerification({ email }: { email: string }) {
  const { t } = useTranslation()
  const [sent, setSent] = useState(false)
  if (sent) return <AuthInfo>{t('auth.verify.resent')}</AuthInfo>
  return (
    <button type="button" className={ui.linkButton}
      onClick={() => authApi.resendVerification(email).then(() => setSent(true), () => setSent(true))}>
      {t('auth.verify.resend')}
    </button>
  )
}
