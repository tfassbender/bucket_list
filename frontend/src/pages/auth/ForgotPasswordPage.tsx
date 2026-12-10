import { useState, type FormEvent } from 'react'
import { useTranslation } from 'react-i18next'
import { Link } from 'react-router'
import { authApi } from '../../api/auth'
import { ErrorMessage } from '../../components/ErrorMessage'
import ui from '../../components/ui.module.css'
import { AuthInfo, AuthLayout, TextField } from './AuthLayout'

export function ForgotPasswordPage() {
  const { t } = useTranslation()
  const [email, setEmail] = useState('')
  const [sent, setSent] = useState(false)
  const [error, setError] = useState<unknown>(null)

  async function submit(event: FormEvent) {
    event.preventDefault()
    setError(null)
    try {
      await authApi.forgotPassword(email)
      setSent(true)
    } catch (caught) {
      setError(caught)
    }
  }

  const links = <Link to="/login">{t('auth.login.link')}</Link>
  return (
    <AuthLayout title={t('auth.forgot.title')} onSubmit={submit} links={links}>
      {sent ? (
        <AuthInfo>{t('auth.forgot.sent')}</AuthInfo>
      ) : (
        <>
          <AuthInfo>{t('auth.forgot.intro')}</AuthInfo>
          <TextField id="forgot-email" label={t('auth.email')} type="email" autoComplete="email"
            value={email} onChange={setEmail} testId="forgot-email" />
          <ErrorMessage error={error} />
          <button type="submit" className={ui.primary} data-testid="forgot-submit">{t('auth.forgot.submit')}</button>
        </>
      )}
    </AuthLayout>
  )
}
