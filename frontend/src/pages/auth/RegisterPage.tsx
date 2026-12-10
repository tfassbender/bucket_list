import { useState, type FormEvent } from 'react'
import { useTranslation } from 'react-i18next'
import { Link, Navigate, useNavigate, useSearchParams } from 'react-router'
import { authApi } from '../../api/auth'
import { useAuth } from '../../auth/AuthContext'
import { safeRedirect } from '../../auth/redirect'
import { ErrorMessage } from '../../components/ErrorMessage'
import ui from '../../components/ui.module.css'
import { AuthInfo, AuthLayout, TextField } from './AuthLayout'

export function RegisterPage() {
  const { t, i18n } = useTranslation()
  const { token, signIn } = useAuth()
  const navigate = useNavigate()
  const [searchParams] = useSearchParams()
  const redirect = safeRedirect(searchParams.get('redirect'))
  const [email, setEmail] = useState('')
  const [displayName, setDisplayName] = useState('')
  const [password, setPassword] = useState('')
  const [error, setError] = useState<unknown>(null)
  const [busy, setBusy] = useState(false)
  const [pendingVerification, setPendingVerification] = useState(false)

  if (token) return <Navigate to={redirect} replace />

  async function submit(event: FormEvent) {
    event.preventDefault()
    setBusy(true)
    setError(null)
    try {
      const response = await authApi.register(email, displayName, password, i18n.language)
      if (!response.token) {
        setPendingVerification(true)
        return
      }
      signIn(response)
      navigate(redirect, { replace: true })
    } catch (caught) {
      setError(caught)
    } finally {
      setBusy(false)
    }
  }

  const links = <Link to="/login" data-testid="link-login">{t('auth.login.link')}</Link>
  if (pendingVerification) {
    return (
      <AuthLayout title={t('auth.register.checkEmailTitle')} links={links}>
        <AuthInfo>{t('auth.register.checkEmail', { email })}</AuthInfo>
      </AuthLayout>
    )
  }
  return (
    <AuthLayout title={t('auth.register.title')} onSubmit={submit} links={links}>
      <TextField id="register-email" label={t('auth.email')} type="email" autoComplete="email"
        value={email} onChange={setEmail} testId="register-email" />
      <TextField id="register-display-name" label={t('auth.displayName')} autoComplete="nickname"
        value={displayName} onChange={setDisplayName} testId="register-display-name" />
      <AuthInfo>{t('auth.displayNameHint')}</AuthInfo>
      <TextField id="register-password" label={t('auth.password')} type="password" autoComplete="new-password"
        value={password} onChange={setPassword} testId="register-password" />
      <AuthInfo>{t('auth.passwordHint')}</AuthInfo>
      <ErrorMessage error={error} />
      <button type="submit" className={ui.primary} disabled={busy} data-testid="register-submit">
        {t('auth.register.submit')}
      </button>
    </AuthLayout>
  )
}
