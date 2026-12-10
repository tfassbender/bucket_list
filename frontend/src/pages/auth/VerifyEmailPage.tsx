import { useEffect, useRef, useState } from 'react'
import { useTranslation } from 'react-i18next'
import { Link, useNavigate, useSearchParams } from 'react-router'
import { authApi } from '../../api/auth'
import { useAuth } from '../../auth/AuthContext'
import { ErrorMessage } from '../../components/ErrorMessage'
import { AuthInfo, AuthLayout } from './AuthLayout'

export function VerifyEmailPage() {
  const { t } = useTranslation()
  const { signIn } = useAuth()
  const navigate = useNavigate()
  const [searchParams] = useSearchParams()
  const [error, setError] = useState<unknown>(null)
  const started = useRef(false)

  useEffect(() => {
    // The token is single-use: StrictMode's double effect must not send it twice.
    if (started.current) return
    started.current = true
    authApi.verifyEmail(searchParams.get('token') ?? '').then((response) => {
      signIn(response)
      navigate('/', { replace: true })
    }, setError)
  }, [searchParams, signIn, navigate])

  return (
    <AuthLayout title={t('auth.verify.title')} links={<Link to="/login">{t('auth.login.link')}</Link>}>
      {error ? <ErrorMessage error={error} /> : <AuthInfo>{t('auth.verify.verifying')}</AuthInfo>}
    </AuthLayout>
  )
}
