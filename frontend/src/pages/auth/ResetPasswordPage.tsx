import { useState, type FormEvent } from 'react'
import { useTranslation } from 'react-i18next'
import { Link, useNavigate, useSearchParams } from 'react-router'
import { authApi } from '../../api/auth'
import { useAuth } from '../../auth/AuthContext'
import { ErrorMessage } from '../../components/ErrorMessage'
import ui from '../../components/ui.module.css'
import { AuthInfo, AuthLayout, TextField } from './AuthLayout'

export function ResetPasswordPage() {
  const { t } = useTranslation()
  const { signIn } = useAuth()
  const navigate = useNavigate()
  const [searchParams] = useSearchParams()
  const [password, setPassword] = useState('')
  const [error, setError] = useState<unknown>(null)

  async function submit(event: FormEvent) {
    event.preventDefault()
    setError(null)
    try {
      signIn(await authApi.resetPassword(searchParams.get('token') ?? '', password))
      navigate('/', { replace: true })
    } catch (caught) {
      setError(caught)
    }
  }

  return (
    <AuthLayout title={t('auth.reset.title')} onSubmit={submit} links={<Link to="/login">{t('auth.login.link')}</Link>}>
      <TextField id="reset-password" label={t('auth.newPassword')} type="password" autoComplete="new-password"
        value={password} onChange={setPassword} testId="reset-password" />
      <AuthInfo>{t('auth.passwordHint')}</AuthInfo>
      <ErrorMessage error={error} />
      <button type="submit" className={ui.primary} data-testid="reset-submit">{t('auth.reset.submit')}</button>
    </AuthLayout>
  )
}
